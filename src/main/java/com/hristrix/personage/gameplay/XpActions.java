package com.hristrix.personage.gameplay;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.ability.CombatPassives;
import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.quest.QuestCatalog;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapId;

public final class XpActions {
   private static final Map<UUID, XpActions.Area> AREAS = new HashMap<>();
   private static final Map<UUID, XpActions.Location> LOCATIONS = new HashMap<>();

   private XpActions() {
   }

   static boolean participant(ServerPlayer player, Profession role) {
      RpData.Hero hero = RpMod.hero(player);
      return hero != null && !player.isCreative() && !player.isSpectator() && (role == null || hero.has(role));
   }

   private static void signal(ServerPlayer player, QuestCatalog.Activity type, String detail, int count) {
      Experience.touch(player);
      QuestCatalog.signal(player, type, detail, count);
   }

   private static void job(ServerPlayer player, Profession role, QuestCatalog.Activity type, String detail, int count, int xp) {
      if (participant(player, role)) {
         Experience.earn(player, Experience.Source.JOB, Experience.reward(player, Experience.Source.JOB, type.name().toLowerCase(Locale.ROOT), detail, xp));
         signal(player, type, detail, count);
      } else if (participant(player, null)) {
         QuestCatalog.signalExtension(player, type, detail, count);
      }
   }

   /** Like {@link #participant}, but also true while the player works on an add-on quest that may need the activity. */
   private static boolean tracks(ServerPlayer player, Profession role) {
      return participant(player, role) || participant(player, null) && QuestCatalog.tracksExtension(player);
   }

   static void killed(ServerPlayer player, Entity target) {
      if (participant(player, null)) {
         QuestCatalog.signal(player, QuestCatalog.Activity.KILL, BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString(), 1);
      }
   }

   private static boolean once(ServerPlayer player, String key) {
      RpData data = RpMod.data(player);
      boolean fresh = Experience.day(data, player.getUUID()).marks.add(key);
      if (fresh) {
         data.mark("xp credited activity");
      }

      return fresh;
   }

   static void mined(ServerPlayer player, BlockState state, String id, boolean natural) {
      Experience.touch(player);
      if (participant(player, null)) {
         ItemStack held = player.getMainHandItem();
         boolean ore = id.endsWith("_ore") || id.equals("ancient_debris");
         boolean soft = Set.of("sand", "red_sand", "gravel", "clay").contains(id);
         boolean logs = state.is(BlockTags.LOGS);
         if (logs) {
            signal(player, QuestCatalog.Activity.WOOD, "", 1);
         }

         if (natural && (soft || held.isCorrectToolForDrops(state))) {
            Experience.earn(player, Experience.Source.MINING, Experience.reward(player, Experience.Source.MINING, "block", id, ore ? 35 : 5));
            signal(
               player,
               ore ? QuestCatalog.Activity.ORE : QuestCatalog.Activity.STONE,
               ore ? id.replaceFirst("^deepslate_", "").replace("_ore", "") : (soft ? "soft" : "hard"),
               1
            );
         }

         if (state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state)) {
            job(player, Profession.FARMER, QuestCatalog.Activity.CROP, id, 1, 24);
         }

         if ((natural || logs) && Equipment.moreTools(held) && !player.isShiftKeyDown() && participant(player, Profession.MINER)) {
            String tool = Equipment.path(held);
            AREAS.compute(player.getUUID(), (idKey, current) -> new XpActions.Area(player, tool, current == null ? 1 : current.count + 1));
         }
      }
   }

   static void flushAreas(MinecraftServer server) {
      Iterator<XpActions.Area> iterator = AREAS.values().iterator();

      while (iterator.hasNext()) {
         XpActions.Area area = iterator.next();
         if (RpMod.server(area.player) == server) {
            iterator.remove();
            if (area.count >= 2) {
               job(area.player, Profession.MINER, QuestCatalog.Activity.AREA, area.tool, 1, 22 + Math.min(area.count, 9) * 4);
               int speed = Math.min(5, SkillTrees.step(SkillTrees.rank(RpMod.hero(area.player), Profession.MINER, 0), 6, 5));
               if (speed > 0 && CombatPassives.ready(area.player, "miner_area_speed", 20)) {
                  CombatPassives.effect(area.player, MobEffects.SPEED, speed * 20, 0);
               }
            }
         }
      }
   }

   static void crafted(ServerPlayer player, ItemStack result) {
      if (!result.isEmpty() && participant(player, null)) {
         String id = Equipment.path(result);
         if (Equipment.equipmentRecipe(result) && Equipment.smithing(result) > 0) {
            String detail = id.matches(".*_(helmet|chestplate|leggings|boots)$")
               ? "armor"
               : (!id.endsWith("_sword") && !result.is(Items.CROSSBOW) && !result.is(Items.MACE) ? "tool" : "weapon");
            job(player, Profession.SMITH, QuestCatalog.Activity.FORGE, detail, 1, 34 + Equipment.smithing(result) * 2);
         } else {
            if (result.is(Items.GOLDEN_APPLE) || result.is(Items.TIPPED_ARROW)) {
               job(player, Profession.ALCHEMIST, QuestCatalog.Activity.FORGE, result.is(Items.GOLDEN_APPLE) ? "apple" : "arrows", 1, 60);
            } else if (id.endsWith("_banner") && once(player, "banner:craft:" + fingerprint(result))) {
               job(player, Profession.CARTOGRAPHER, QuestCatalog.Activity.BANNER, "craft", 1, 140);
            } else {
               String detail = craftDetail(id);
               if (!detail.isEmpty()) {
                  signal(player, QuestCatalog.Activity.CRAFT, detail, 1);
               }
            }
         }
      }
   }

   static String craftDetail(String id) {
      return switch (id) {
         case "arrow" -> "arrow";
         case "book", "paper" -> "book";
         case "bread", "pumpkin_pie", "cookie", "mushroom_stew", "beetroot_soup", "rabbit_stew" -> "food";
         case "glass_bottle" -> "glass";
         case "glass_pane" -> "glass_pane";
         case "stick" -> "shield_parts";
         default -> id.endsWith("_planks")
            ? "planks"
            : (
               id.endsWith("_glass_pane")
                  ? "glass_pane"
                  : (
                     !id.equals("bricks")
                           && !id.endsWith("_stairs")
                           && !id.endsWith("_slab")
                           && !id.endsWith("_bricks")
                           && !id.endsWith("_wall")
                           && !id.endsWith("_fence")
                        ? ""
                        : "building"
                  )
            );
      };
   }

   public static XpActions.Work observeInput(ServerPlayer player, AbstractContainerMenu menu, int slot) {
      if (participant(player, null) && slot >= 0 && slot < menu.slots.size() && !menu.getSlot(slot).getItem().isEmpty()) {
         String operation = null;
         int inputs = 2;
         if (menu instanceof AnvilMenu && slot == 2) {
            operation = "anvil";
         } else if (menu instanceof GrindstoneMenu && slot == 2) {
            operation = "grindstone";
         } else if (menu instanceof SmithingMenu && slot == 3) {
            operation = "upgrade";
            inputs = 3;
         } else if (menu instanceof StonecutterMenu && slot == 1) {
            operation = "stonecut";
            inputs = 1;
         } else if (menu instanceof LoomMenu && slot == 3) {
            operation = "loom";
            inputs = 3;
         } else if (menu instanceof CartographyTableMenu && slot == 2) {
            operation = "cartography";
         }

         if (operation == null) {
            return null;
         } else {
            ArrayList<ItemStack> before = new ArrayList<>();

            for (int i = 0; i < inputs; i++) {
               before.add(menu.getSlot(i).getItem().copy());
            }

            ItemStack result = menu.getSlot(slot).getItem().copy();
            return new XpActions.Work(operation, result, before, Equipment.enchantments(before.getFirst()), Equipment.enchantments(result));
         }
      } else {
         return null;
      }
   }

   public static void observeOutput(ServerPlayer player, AbstractContainerMenu menu, XpActions.Work work) {
      if (work != null) {
         boolean consumed = false;

         for (int i = 0; i < work.inputs.size(); i++) {
            if (!ItemStack.matches(work.inputs.get(i), menu.getSlot(i).getItem())) {
               consumed = true;
               break;
            }
         }

         if (consumed) {
            ItemStack before = work.inputs.getFirst();
            String var5 = work.operation;
            switch (var5) {
               case "anvil":
                  if (work.after.entrySet().stream().anyMatch(entry -> entry.getValue() > work.before.getOrDefault(entry.getKey(), 0))) {
                     enchant(player, "anvil", work.result);
                  }

                  if (work.result.isDamageableItem()
                     && work.result.getDamageValue() < before.getDamageValue()
                     && once(player, "repair:" + fingerprint(work.result))) {
                     job(player, Profession.SMITH, QuestCatalog.Activity.STATION, "repair", 1, 165);
                  }
                  break;
               case "grindstone":
                  if (!work.before.equals(work.after) || !Equipment.enchantments(work.inputs.get(1)).isEmpty()) {
                     int xp = 2 * SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.ENCHANTER, 0), 11, 5);
                     if (xp > 0 && player.getRandom().nextInt(100) < xp) {
                        player.giveExperiencePoints(1);
                     }

                     if (once(player, "stripped:" + fingerprint(before) + "/" + fingerprint(work.inputs.get(1)))) {
                        job(player, Profession.ENCHANTER, QuestCatalog.Activity.ENCHANT, "grindstone", 1, 90);
                     }
                  }

                  if (work.result.isDamageableItem()
                     && work.result.getDamageValue() < before.getDamageValue()
                     && once(player, "grind-repair:" + fingerprint(work.result))) {
                     job(player, Profession.SMITH, QuestCatalog.Activity.STATION, "repair", 1, 125);
                  }
                  break;
               case "upgrade":
                  job(player, Profession.SMITH, QuestCatalog.Activity.STATION, "upgrade", 1, 150);
                  break;
               case "stonecut":
                  int cuts = before.getCount() - menu.getSlot(0).getItem().getCount();

                  for (int ix = 0; ix < cuts; ix++) {
                     job(player, Profession.MINER, QuestCatalog.Activity.STATION, "stonecut", 1, 22);
                  }

                  if (craftDetail(Equipment.path(work.result)).equals("building") && cuts > 0) {
                     signal(player, QuestCatalog.Activity.CRAFT, "building", cuts);
                  }
                  break;
               case "loom":
                  if (once(player, "banner:pattern:" + fingerprint(work.result))) {
                     job(player, Profession.CARTOGRAPHER, QuestCatalog.Activity.BANNER, "pattern", 1, 160);
                  }
                  break;
               case "cartography":
                  ItemStack input = work.inputs.get(1);
                  String detail = input.is(Items.GLASS_PANE) ? "lock" : (input.is(Items.PAPER) ? "scale" : "copy");
                  if (once(player, "cartography:" + detail + ":" + fingerprint(before))) {
                     job(player, Profession.CARTOGRAPHER, QuestCatalog.Activity.MAP, detail, 1, 160);
                  }
            }
         }
      }
   }

   public static void enchant(ServerPlayer player, String action, ItemStack result) {
      if (tracks(player, Profession.ENCHANTER) && !Equipment.enchantments(result).isEmpty()) {
         if (once(player, "enchant:" + fingerprint(result))) {
            job(player, Profession.ENCHANTER, QuestCatalog.Activity.ENCHANT, action, 1, 180);
         }
      }
   }

   public static void freshMap(ServerPlayer player) {
      if (tracks(player, Profession.CARTOGRAPHER)) {
         ChunkPos pos = player.chunkPosition();
         String cell = player.level().dimension().identifier() + "/" + (pos.x() >> 3) + "/" + (pos.z() >> 3);
         if (once(player, "map:new:" + cell)) {
            job(player, Profession.CARTOGRAPHER, QuestCatalog.Activity.MAP, "new", 1, 200);
         }
      }
   }

   static void brewed(ServerPlayer player, ItemStack stack) {
      job(player, Profession.ALCHEMIST, QuestCatalog.Activity.BREW, Equipment.potionThreshold(stack) <= 4 ? "base" : "effect", 1, 48);
   }

   public static void farm(ServerPlayer player, String action, String key) {
      if (tracks(player, Profession.FARMER) && (key.isEmpty() || once(player, "farm:" + action + ":" + key))) {
         job(player, Profession.FARMER, QuestCatalog.Activity.FARM, action, 1, action.equals("plant") ? 8 : 55);
      }
   }

   static void trade(ServerPlayer player, MerchantOffer offer, boolean wandering) {
      if (tracks(player, Profession.MERCHANT)) {
         String input = Equipment.path(offer.getBaseCostA());
         String output = Equipment.path(offer.getResult());
         if (output.equals("emerald") && Set.of("wheat", "carrot", "potato", "beetroot", "pumpkin", "melon", "white_wool", "brown_wool").contains(input)) {
            job(player, Profession.MERCHANT, QuestCatalog.Activity.TRADE, "sell", 1, 115);
         } else if (input.equals("emerald")
            && Set.of(
                  "bread",
                  "cookie",
                  "apple",
                  "lantern",
                  "packed_ice",
                  "podzol",
                  "nautilus_shell",
                  "moss_block",
                  "dandelion",
                  "poppy",
                  "blue_ice",
                  "sand",
                  "red_sand"
               )
               .contains(output)) {
            job(player, Profession.MERCHANT, QuestCatalog.Activity.TRADE, wandering ? "wandering" : "buy", 1, 125);
         } else {
            Experience.touch(player);
         }
      }
   }

   static void combat(ServerPlayer player, Entity target, boolean ranged) {
      Experience.touch(player);
      if (tracks(player, Profession.WARRIOR) && once(player, "warrior:" + target.getUUID())) {
         job(player, Profession.WARRIOR, QuestCatalog.Activity.COMBAT, ranged ? "ranged" : "melee", 1, 55);
      }
   }

   public static void target(ServerPlayer player, BlockPos position, Entity projectile) {
      if (tracks(player, Profession.WARRIOR) && once(player, "target:" + projectile.getUUID())) {
         job(player, Profession.WARRIOR, QuestCatalog.Activity.TARGET, "", 1, 24);
      }
   }

   public static void horn(ServerPlayer player, String horn) {
      job(player, Profession.BARD, QuestCatalog.Activity.HORN, horn, 1, 160);
   }

   public static void book(ServerPlayer player, ItemStack stack) {
      RpData.Hero hero = RpMod.hero(player);
      WrittenBookContent book = (WrittenBookContent)stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
      if (hero != null && hero.primary == Profession.NOBLE && book != null && participant(player, Profession.NOBLE)) {
         String content = book.pages()
            .stream()
            .map(page -> ((Component)page.raw()).getString())
            .collect(Collectors.joining(" "))
            .strip()
            .replaceAll("\\s+", " ")
            .toLowerCase(Locale.ROOT);
         if (content.length() >= 40 && once(player, "document:" + UUID.nameUUIDFromBytes(content.getBytes(StandardCharsets.UTF_8)))) {
            job(player, Profession.NOBLE, QuestCatalog.Activity.DOCUMENT, "", 1, 250);
         }
      }
   }

   public static void civic(ServerPlayer player, String key) {
      if (participant(player, Profession.NOBLE) && once(player, "civic:" + key)) {
         job(player, Profession.NOBLE, QuestCatalog.Activity.CIVIC, "", 1, 300);
      }
   }

   static void built(ServerPlayer player, boolean designated) {
      if (designated) {
         job(player, Profession.MINER, QuestCatalog.Activity.BUILD, "", 1, 7);
      } else {
         signal(player, QuestCatalog.Activity.BUILD, "", 1);
      }
   }

   static void landmark(ServerPlayer player) {
      signal(player, QuestCatalog.Activity.SURVEY, "", 1);
   }

   static void survey(ServerPlayer player, boolean periodic) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && participant(player, null) && player.isAlive()) {
         boolean noble = hero.primary == Profession.NOBLE;
         if (noble || periodic) {
            XpActions.Location next = new XpActions.Location(hero.id, player.level().dimension().identifier().toString(), player.chunkPosition());
            XpActions.Location old = LOCATIONS.put(player.getUUID(), next);
            if (!next.equals(old)) {
               long packedChunk = next.chunk.pack();
               boolean firstNobleVisit = noble && hero.nobleVisitedChunks.computeIfAbsent(next.dimension, ignored -> new HashSet<>()).add(packedChunk);
               if (firstNobleVisit) {
                  RpMod.data(player).mark("noble chunk visit");
               }

               if (old != null && old.hero.equals(next.hero) && old.dimension.equals(next.dimension)) {
                  int distance = Math.max(Math.abs(old.chunk.x() - next.chunk.x()), Math.abs(old.chunk.z() - next.chunk.z()));
                  if (distance <= (noble ? 1 : 2)) {
                     boolean ride = firstNobleVisit && player.getVehicle() instanceof Horse;
                     boolean dailySurvey = once(player, "survey:" + next.dimension + "/" + packedChunk);
                     if (dailySurvey) {
                        signal(player, QuestCatalog.Activity.SURVEY, "", 1);
                     }

                     if (ride) {
                        Experience.earn(player, Experience.Source.JOB, Experience.reward(player, Experience.Source.JOB, "noble_ride", "chunk", 10));
                     } else if (dailySurvey && hero.has(Profession.CARTOGRAPHER)) {
                        Experience.earn(player, Experience.Source.JOB, Experience.reward(player, Experience.Source.JOB, "survey", "chunk", 18));
                     }
                  }
               }
            }
         }
      }
   }

   public static void disconnect(UUID player) {
      LOCATIONS.remove(player);
      AREAS.remove(player);
   }

   private static String fingerprint(ItemStack item) {
      TreeMap<String, Integer> enchants = new TreeMap<>(Equipment.enchantments(item));
      BannerPatternLayers patterns = (BannerPatternLayers)item.get(DataComponents.BANNER_PATTERNS);
      MapId mapId = (MapId)item.get(DataComponents.MAP_ID);
      return Equipment.id(item) + enchants + (patterns == null ? "" : patterns.toString()) + (mapId == null ? "" : mapId.id());
   }

   private record Area(ServerPlayer player, String tool, int count) {
   }

   private record Location(UUID hero, String dimension, ChunkPos chunk) {
   }

   public record Work(String operation, ItemStack result, List<ItemStack> inputs, Map<String, Integer> before, Map<String, Integer> after) {
   }
}
