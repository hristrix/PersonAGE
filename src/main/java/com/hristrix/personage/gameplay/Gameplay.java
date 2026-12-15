package com.hristrix.personage.gameplay;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.ability.CombatPassives;
import com.hristrix.personage.ability.Horns;
import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.command.RpCommands;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.integration.RpService;
import com.hristrix.personage.network.RpNetwork;
import com.hristrix.personage.text.RpText;
import com.hristrix.personage.api.RpApi.Decision;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AfterDamage;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AfterDeath;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AllowDamage;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AfterRespawn;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.EndTick;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.After;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.Before;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Shearable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

public final class Gameplay {
   private static final Set<String> FARM_ITEMS = Set.of(
      "wheat_seeds",
      "beetroot_seeds",
      "carrot",
      "potato",
      "nether_wart",
      "pumpkin_seeds",
      "melon_seeds",
      "torchflower_seeds",
      "pitcher_pod",
      "sweet_berries",
      "cocoa_beans",
      "bone_meal"
   );
   private static final Set<String> NATURAL = Set.of(
      "stone",
      "deepslate",
      "tuff",
      "granite",
      "diorite",
      "andesite",
      "calcite",
      "dripstone_block",
      "smooth_basalt",
      "obsidian",
      "gravel",
      "sand",
      "red_sand",
      "clay"
   );
   private static final EquipmentSlot[] WORN = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final Set<UUID> RETIRED = new HashSet<>();
   private static final Map<String, Gameplay.PendingBuild> BUILDS = new HashMap<>();
   private static final Map<UUID, Long> LAST_DENIAL = new HashMap<>();

   private Gameplay() {
   }

   public static boolean isDungeon(ServerLevel world, BlockPos pos) {
      return RpMod.zone(world, pos) != null;
   }

   public static void register() {
      ServerEntityEvents.ENTITY_LOAD.register(CombatPassives::loaded);
      ServerEntityEvents.ENTITY_UNLOAD.register(CombatPassives::unloaded);
      ServerLivingEntityEvents.ALLOW_DAMAGE
         .register((AllowDamage)(entity, source, amount) -> !(entity instanceof ServerPlayer player && RpMod.hero(player) == null));
      PlayerBlockBreakEvents.BEFORE
         .register(
            (Before)(world, player, pos, state, entity) -> {
               if (player instanceof ServerPlayer serverPlayer) {
                  if (RpMod.hero(serverPlayer) == null) {
                     return false;
                  } else {
                     ItemStack tool = player.getMainHandItem();
                     if ((tool.isCorrectToolForDrops(state) || tool.getDestroySpeed(state) > 1.0F)
                        && !allow(serverPlayer, equipmentRule(serverPlayer, tool, Equipment.Action.MINE, !player.isShiftKeyDown()), true)) {
                        return false;
                     } else if (state.getBlock() instanceof CropBlock && !require(serverPlayer, Profession.FARMER, null, 0, true)) {
                        return false;
                     } else {
                        return state.getBlock() instanceof AbstractBannerBlock ? require(serverPlayer, Profession.CARTOGRAPHER, null, 0, true) : true;
                     }
                  }
               } else {
                  return true;
               }
            }
         );
      PlayerBlockBreakEvents.AFTER.register((After)(world, player, pos, state, entity) -> {
         if (player instanceof ServerPlayer serverPlayer && world instanceof ServerLevel serverWorld) {
            blockBroken(serverPlayer, serverWorld, pos, state);
         }
      });
      AttackEntityCallback.EVENT.register((AttackEntityCallback)(player, world, hand, entity, hit) -> {
         if (player instanceof ServerPlayer serverPlayer) {
            if (RpMod.hero(serverPlayer) == null) {
               return InteractionResult.FAIL;
            } else {
               boolean trader = entity instanceof Villager || entity instanceof WanderingTrader;
               if (trader && !require(serverPlayer, Profession.MERCHANT, null, 0, true)) {
                  return InteractionResult.FAIL;
               } else {
                  ItemStack stack = player.getItemInHand(hand);
                  if (trader && !Equipment.isHammer(stack) && !Equipment.path(stack).endsWith("_hoe")) {
                     return InteractionResult.PASS;
                  } else {
                     Equipment.Rule rule = equipmentRule(serverPlayer, stack, Equipment.Action.MELEE, false);
                     if (rule == null && Equipment.isTool(stack) && Equipment.rule(stack, Equipment.Action.MELEE, false) == null) {
                        deny(serverPlayer, Component.translatable("personage.deny.tool_cannot_attack"));
                        return InteractionResult.FAIL;
                     } else if (!allow(serverPlayer, rule, true)) {
                        return InteractionResult.FAIL;
                     } else {
                        CombatPassives.strike(serverPlayer, entity);
                        return InteractionResult.PASS;
                     }
                  }
               }
            }
         } else {
            return InteractionResult.PASS;
         }
      });
      UseEntityCallback.EVENT
         .register(
            (UseEntityCallback)(player, world, hand, entity, hit) -> {
               if (!offhandAvailable(player, hand, true)) {
                  return InteractionResult.FAIL;
               } else if (player instanceof ServerPlayer serverPlayer) {
                  if (RpMod.hero(serverPlayer) == null) {
                     return InteractionResult.FAIL;
                  } else if (!(entity instanceof Villager) && !(entity instanceof WanderingTrader)) {
                     ItemStack stack = player.getItemInHand(hand);
                     if (!(entity instanceof Animal animal)) {
                        return (InteractionResult)(allow(serverPlayer, equipmentRule(serverPlayer, stack, Equipment.Action.USE, false), true)
                           ? InteractionResult.PASS
                           : refuseInteraction(serverPlayer));
                     } else {
                        boolean untamed = animal instanceof AbstractHorse horse && !horse.isTamed()
                           || animal instanceof TamableAnimal tameable && !tameable.isTame();
                        boolean farming = !untamed && animal.isFood(stack)
                           || stack.is(Items.SHEARS) && animal instanceof Shearable
                           || stack.is(Items.BUCKET) && animal instanceof Cow;
                        return (InteractionResult)(farming && !require(serverPlayer, Profession.FARMER, null, 0, true)
                           ? refuseInteraction(serverPlayer)
                           : InteractionResult.PASS);
                     }
                  } else {
                     return (InteractionResult)(market(serverPlayer, (Merchant)entity, true) ? InteractionResult.PASS : InteractionResult.FAIL);
                  }
               } else {
                  return InteractionResult.PASS;
               }
            }
         );
      UseBlockCallback.EVENT
         .register(
            (UseBlockCallback)(player, world, hand, hit) -> {
               if (!offhandAvailable(player, hand, true)) {
                  return InteractionResult.FAIL;
               } else if (player instanceof ServerPlayer serverPlayer) {
                  if (RpMod.hero(serverPlayer) == null) {
                     return InteractionResult.FAIL;
                  } else {
                     ItemStack stack = player.getItemInHand(hand);
                     BlockState clicked = world.getBlockState(hit.getBlockPos());
                     String item = Equipment.path(stack);
                     if ((item.endsWith("_banner") || clicked.getBlock() instanceof AbstractBannerBlock && item.equals("filled_map"))
                        && !require(serverPlayer, Profession.CARTOGRAPHER, null, 0, true)) {
                        return InteractionResult.FAIL;
                     } else if (clicked.is(Blocks.BREWING_STAND) && !player.isShiftKeyDown() && !require(serverPlayer, Profession.ALCHEMIST, null, 0, true)) {
                        return InteractionResult.FAIL;
                     } else if (isMachine(clicked.getBlock()) && !player.isShiftKeyDown() && !require(serverPlayer, Profession.MINER, null, 0, true)) {
                        return InteractionResult.FAIL;
                     } else {
                        return (InteractionResult)(!player.isShiftKeyDown()
                              && (isMachine(clicked.getBlock()) || clicked.is(Blocks.BREWING_STAND))
                              && !Automation.claim(serverPlayer, hit.getBlockPos())
                           ? InteractionResult.FAIL
                           : InteractionResult.PASS);
                     }
                  }
               } else {
                  return InteractionResult.PASS;
               }
            }
         );
      UseItemCallback.EVENT.register((UseItemCallback)(player, world, hand) -> {
         if (!offhandAvailable(player, hand, true)) {
            return InteractionResult.FAIL;
         } else if (player instanceof ServerPlayer serverPlayer) {
            if (RpMod.hero(serverPlayer) == null) {
               return InteractionResult.FAIL;
            } else {
               ItemStack stack = player.getItemInHand(hand);
               if (stack.is(Items.GOAT_HORN)) {
                  if (!serverPlayer.getCooldowns().isOnCooldown(stack)) {
                     InteractionResult special = CombatPassives.specialHorn(serverPlayer, stack);
                     if (special != InteractionResult.PASS) {
                        return special;
                     }
                  }

                  return Horns.activate(serverPlayer, stack);
               } else if (stack.is(Items.WRITABLE_BOOK) && !noble(serverPlayer, 6, true)) {
                  return InteractionResult.FAIL;
               } else if (stack.is(Items.MAP) && !require(serverPlayer, Profession.CARTOGRAPHER, null, 0, true)) {
                  return InteractionResult.FAIL;
               } else {
                  return (InteractionResult)(allowUse(serverPlayer, stack, true) ? InteractionResult.PASS : refuseInteraction(serverPlayer));
               }
            }
         } else {
            return InteractionResult.PASS;
         }
      });
      ServerLivingEntityEvents.AFTER_DAMAGE
         .register(
            (AfterDamage)(entity, source, base, taken, blocked) -> {
               CombatPassives.afterDamage(entity, source, taken, blocked);
               if (!(taken <= 0.0F)) {
                  if (entity instanceof ServerPlayer hurt) {
                     Horns.interrupt(hurt);
                  }

                  if (source.getEntity() instanceof ServerPlayer player && entity instanceof Monster target) {
                     if (RpMod.hero(player) != null && player.level() == target.level() && !CombatPassives.summoned(target)) {
                        XpActions.combat(player, target, source.getDirectEntity() instanceof Projectile);
                     }

                     Gameplay.Encounter encounter = encounter(player);
                     if (encounter != null
                        && encounter.targets.contains(target.getUUID())
                        && !encounter.complete
                        && RpMod.hero(player) != null
                        && !player.isCreative()) {
                        encounter.contribution.merge(RpMod.hero(player).id, taken, Float::sum);
                     }

                     if (encounter != null) {
                        RpMod.data(player).mark("combat contribution");
                     }
                  }

                  if (entity instanceof ServerPlayer player && source.getEntity() instanceof Monster attacker) {
                     Gameplay.Encounter encounterx = encounter(player);
                     if (encounterx != null && encounterx.targets.contains(attacker.getUUID()) && !encounterx.complete) {
                        encounterx.receivedDamage.merge(player.getUUID(), taken, Float::sum);
                     }
                  }
               }
            }
         );
      ServerLivingEntityEvents.AFTER_DEATH.register((AfterDeath)(entity, source) -> {
         CombatPassives.summonKilled(entity);
         if (source.getEntity() instanceof ServerPlayer killer && killer != entity && !CombatPassives.summoned(entity)) {
            XpActions.killed(killer, entity);
         }

         if (entity instanceof ServerPlayer player) {
            RpData.Zone zone = RpMod.zone(player);
            if (zone != null && zone.hardcore() && RpMod.hero(player) != null) {
               RpMod.data(player).retire(player.getUUID());
               RETIRED.add(player.getUUID());
               RpMod.save(RpMod.server(player));
               player.sendSystemMessage(Component.translatable("personage.hardcore.death"));
               RpMod.refresh(RpMod.server(player));
            }
         } else if (!CombatPassives.summoned(entity) && entity instanceof Monster target && target.level() instanceof ServerLevel world) {
            RpData.Zone place = RpMod.zone(world, entity.blockPosition());
            Gameplay.Encounter match = place == null ? null : RpMod.data(world.getServer()).encounters.get(place.name());
            if (match != null && match.targets.contains(target.getUUID())) {
               match.dead.add(target.getUUID());
               if (match.dead.containsAll(match.targets)) {
                  match.complete = true;
               }

               RpMod.data(world.getServer()).mark("encounter");
               RpMod.save(world.getServer());
            }
         }
      });
      ServerPlayerEvents.AFTER_RESPAWN.register((AfterRespawn)(old, player, alive) -> {
         if (RETIRED.remove(player.getUUID())) {
            player.getInventory().clearContent();
            player.getEnderChestInventory().clearContent();
         }

         RpMod.sync(player, RpText.EMPTY);
      });
      ServerTickEvents.END_SERVER_TICK.register((EndTick)server -> {
         Horns.tick(server);
         CombatPassives.tick(server);

         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            clearLockedOffhand(player);
            if (!player.isCreative()) {
               validateArmor(player);
            }

            StatPassives.updateArmor(player);
            StatPassives.heldEffects(player);
            XpActions.survey(player, server.getTickCount() % 20 == 0);
            if (server.getTickCount() % 20 == 0) {
               StatPassives.updateEffects(player);
               StatPassives.potionStacks(player);
               Experience.tick(player);
               checkLandmarks(player);
            }
         }

         XpActions.flushAreas(server);
         if (server.getTickCount() % 20 == 0) {
            payBuilds(server);
         }
      });
   }

   public static boolean market(ServerPlayer player, Merchant merchant, boolean message) {
      if (!require(player, Profession.MERCHANT, null, 0, message)) {
         return false;
      } else if (merchant instanceof Villager villager) {
         RpData data = RpMod.data(player);
         UUID city = data.villagerCities.get(villager.getUUID());
         RpData.Village owner = city == null ? null : data.villages.get(city);
         return owner != null && !owner.disbanded && !city.equals(RpMod.hero(player).village)
            ? message && deny(player, Component.translatable("personage.deny.villager_city_only", owner.name))
            : true;
      } else {
         return true;
      }
   }

   public static void traded(ServerPlayer player, MerchantOffer offer, int emeralds, Merchant merchant) {
      if (offer != null && market(player, merchant, false)) {
         RpData.Hero hero = RpMod.hero(player);
         RpData data = RpMod.data(player);
         if (merchant instanceof Villager villager && hero.village != null && !player.isCreative()) {
            UUID previous = data.villagerCities.put(villager.getUUID(), hero.village);
            if (!hero.village.equals(previous)) {
               data.mark("village merchant ownership");
               RpMod.save(RpMod.server(player));
            }
         }

         XpActions.trade(player, offer, merchant instanceof WanderingTrader);
         StatPassives.trade(player, offer, emeralds);
      }
   }

   private static boolean isMachine(Block block) {
      return block == Blocks.CRAFTER || block == Blocks.DISPENSER || block == Blocks.DROPPER || block == Blocks.HOPPER;
   }

   public static boolean canUseOnBlock(ServerPlayer player, ItemStack stack, BlockState clicked) {
      String item = Equipment.path(stack);
      if ((FARM_ITEMS.contains(item) || stack.is(Items.SHEARS) && (clicked.is(Blocks.BEEHIVE) || clicked.is(Blocks.BEE_NEST)))
         && !require(player, Profession.FARMER, null, 0, true)) {
         return false;
      } else {
         return (item.endsWith("_hoe") || item.endsWith("_axe") || item.endsWith("_shovel") || Equipment.moreTools(stack))
               && !allow(player, equipmentRule(player, stack, Equipment.Action.MINE, !player.isShiftKeyDown()), true)
            ? false
            : allow(player, equipmentRule(player, stack, Equipment.Action.USE, false), true);
      }
   }

   public static InteractionResult refuseInteraction(ServerPlayer player) {
      Inventory inventory = player.getInventory();
      player.connection.send(inventory.createInventoryUpdatePacket(inventory.getSelectedSlot()));
      player.connection.send(inventory.createInventoryUpdatePacket(40));
      return InteractionResult.FAIL;
   }

   static boolean allowUse(ServerPlayer player, ItemStack stack, boolean message) {
      if (cooldownAvailable(player, pathCooldown(stack), message)
         && allow(player, equipmentRule(player, stack, Equipment.Action.USE, false), message)
         && allow(player, equipmentRule(player, stack, Equipment.Action.ARMOR, false), message)
         && allow(player, equipmentRule(player, stack, Equipment.Action.FISH, false), message)) {
         if (stack.is(Items.BOW) || stack.is(Items.CROSSBOW)) {
            ChargedProjectiles charged = (ChargedProjectiles)stack.get(DataComponents.CHARGED_PROJECTILES);

            for (ItemStack projectile : charged != null && !charged.items().stream().map(net.minecraft.world.item.ItemStackTemplate::create).toList().isEmpty() ? charged.items().stream().map(net.minecraft.world.item.ItemStackTemplate::create).toList() : List.of(player.getProjectile(stack))) {
               Equipment.Action a = projectile.is(Items.FIREWORK_ROCKET) ? Equipment.Action.ROCKET : Equipment.Action.RANGED;
               Equipment.Rule rule = equipmentRule(player, stack, a, false);
               if (rule != null) {
                  if (projectile.is(Items.TIPPED_ARROW) && !require(player, null, Profession.Stat.WIT, Equipment.potionThreshold(projectile), message)) {
                     return false;
                  }

                  if (!require(player, rule.role(), rule.stat(), rule.threshold(), message)) {
                     return false;
                  }
               }
            }
         }

         if (stack.is(Items.TRIDENT)) {
            Equipment.Action action = Equipment.enchantments(stack).containsKey("minecraft:riptide") ? Equipment.Action.RIPTIDE : Equipment.Action.RANGED;
            return allow(player, equipmentRule(player, stack, action, false), message);
         } else {
            return true;
         }
      } else {
         return false;
      }
   }

   public static boolean canEquip(Player player, ItemStack stack) {
      return canEquip(player, stack, true);
   }

   public static boolean canEquip(Player player, ItemStack stack, boolean message) {
      if (player instanceof ServerPlayer server) {
         return allow(server, equipmentRule(server, stack, Equipment.Action.ARMOR, false), message);
      } else {
         Equipment.Rule rule = Equipment.rule(stack, Equipment.Action.ARMOR, false);
         return rule == null ? true : RpNetwork.clientAllowsEquipment(rule);
      }
   }

   public static boolean offhandLocked(Player player) {
      for (int i = 0; i < 9; i++) {
         if (Equipment.twoHanded(player.getInventory().getItem(i))) {
            return true;
         }
      }

      return false;
   }

   public static void clearLockedOffhand(ServerPlayer player) {
      ItemStack held = player.getOffhandItem();
      if (!held.isEmpty() && offhandLocked(player)) {
         if (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.OFF_HAND) {
            player.stopUsingItem();
         }

         player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
         Inventory inventory = player.getInventory();
         inventory.add(held);
         if (!held.isEmpty()) {
            player.drop(held, false, net.minecraft.util.Prediction.SERVER_ONLY);
            player.sendOverlayMessage(Component.translatable("personage.offhand.dropped"));
         } else {
            player.sendOverlayMessage(Component.translatable("personage.offhand.stored"));
         }

         inventory.setChanged();
         player.connection.send(inventory.createInventoryUpdatePacket(40));
      }
   }

   public static boolean offhandAvailable(Player player, InteractionHand hand, boolean message) {
      if (hand == InteractionHand.OFF_HAND && offhandLocked(player)) {
         return message && player instanceof ServerPlayer server ? deny(server, Component.translatable("personage.offhand.locked")) : false;
      } else {
         return true;
      }
   }

   public static boolean canRelease(ServerPlayer player, ItemStack stack) {
      return RpMod.hero(player) != null && offhandAvailable(player, player.getUsedItemHand(), true) && allowUse(player, stack, true);
   }

   private static String pathCooldown(ItemStack stack) {
      if (stack.is(Items.GOLDEN_APPLE)) {
         return "apple";
      } else {
         return !stack.is(Items.ENCHANTED_GOLDEN_APPLE) && !stack.is(Items.TOTEM_OF_UNDYING) ? "" : "emergency";
      }
   }

   private static boolean cooldownAvailable(ServerPlayer player, String kind, boolean message) {
      if (kind.isEmpty()) {
         return true;
      } else {
         RpData data = RpMod.data(player);
         if (data == null) {
            return false;
         } else {
            RpData.Account account = data.account(player.getUUID());
            long until = kind.equals("apple") ? account.appleUntil : account.emergencyUntil;
            long remaining = until - System.currentTimeMillis();
            if (remaining <= 0L) {
               return true;
            } else {
               return !message ? false : deny(player, Component.translatable("personage.deny.ready_in", (remaining + 999L) / 1000L));
            }
         }
      }
   }

   public static void startConsumableCooldown(ServerPlayer player, ItemStack consumed) {
      String kind = pathCooldown(consumed);
      if (!kind.isEmpty()) {
         RpData data = RpMod.data(player);
         RpData.Account account = data.account(player.getUUID());
         long now = System.currentTimeMillis();
         if (kind.equals("apple")) {
            account.appleUntil = now + 25000L;
         } else {
            account.emergencyUntil = now + 90000L;
         }

         data.mark("defensive cooldown");
         RpMod.sync(player, RpText.EMPTY);
      }
   }

   public static boolean canUseTotem(ServerPlayer player) {
      RpData.Zone zone = RpMod.zone(player);
      if (zone != null && !zone.totems()) {
         return deny(player, Component.translatable("personage.deny.totems_disabled"));
      } else if (!player.getMainHandItem().is(Items.TOTEM_OF_UNDYING) && !offhandAvailable(player, InteractionHand.OFF_HAND, true)) {
         return false;
      } else {
         ItemStack totem = player.getMainHandItem().is(Items.TOTEM_OF_UNDYING) ? player.getMainHandItem() : player.getOffhandItem();
         return RpMod.hero(player) != null
            && allow(player, equipmentRule(player, totem, Equipment.Action.TOTEM, false), true)
            && cooldownAvailable(player, "emergency", true);
      }
   }

   public static boolean noble(ServerPlayer player, int threshold, boolean message) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && hero.primary == Profession.NOBLE) {
         return true;
      } else {
         if (message) {
            deny(player, Component.translatable("personage.deny.primary_noble"));
         }

         return false;
      }
   }

   public static Equipment.Rule equipmentRule(ServerPlayer player, ItemStack stack, Equipment.Action action, boolean area) {
      RpData.Hero hero = RpMod.hero(player);
      Equipment.Rule base = Equipment.forProfession(stack, action, area, hero != null && hero.has(Profession.MINER));
      RpData data = RpMod.data(player);
      return data != null && data.api != null ? data.api.equipment(player, stack, action, area, base) : base;
   }

   public static boolean allow(ServerPlayer player, Equipment.Rule rule, boolean message) {
      if (rule == null) {
         return true;
      } else {
         return !require(player, rule.role(), rule.stat(), rule.stat() == null ? 0 : rule.threshold(), message)
            ? false
            : rule.stat() != null
               || RpMod.hero(player).level() >= rule.threshold()
               || message && deny(player, rule.exceedsCap() ? Component.translatable("personage.item.too_powerful") : Component.translatable("personage.deny.level", rule.threshold()));
      }
   }

   public static boolean require(ServerPlayer player, Profession role, Profession.Stat stat, int threshold, boolean message) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero == null) {
         return !message ? false : deny(player, Component.translatable("personage.character.create_first"));
      } else {
         RpService api = RpMod.data(player).api;
         if (api != null) {
            Decision decision = api.permission(player, role, stat, threshold);
            if (decision == Decision.ALLOW) {
               return true;
            }

            if (decision == Decision.DENY) {
               return !message ? false : deny(player, Component.translatable("personage.deny.policy"));
            }
         }

         if (role != null && !hero.has(role)) {
            return !message ? false : deny(player, Component.translatable("personage.deny.class", role.text().component()));
         } else {
            if (stat == Profession.Stat.WIT && threshold > 0) {
               threshold = Math.max(1, threshold - StatPassives.witReduction(player));
            }

            if (stat != null && hero.stat(stat) < threshold) {
               return !message ? false : deny(player, Component.translatable("personage.deny.stat", threshold, stat.shortText().component(), hero.stat(stat)));
            } else {
               return true;
            }
         }
      }
   }

   private static boolean deny(ServerPlayer player, Component message) {
      long now = System.currentTimeMillis();
      if (now - LAST_DENIAL.getOrDefault(player.getUUID(), 0L) >= 500L) {
         LAST_DENIAL.put(player.getUUID(), now);
         player.sendOverlayMessage(message);
      }

      return false;
   }

   private static void validateArmor(ServerPlayer player) {
      for (EquipmentSlot slot : WORN) {
         ItemStack item = player.getItemBySlot(slot);
         if (!item.isEmpty()) {
            Equipment.Rule rule = equipmentRule(player, item, Equipment.Action.ARMOR, false);
            if (rule != null && !allow(player, rule, false)) {
               player.setItemSlot(slot, ItemStack.EMPTY);
               if (!player.getInventory().add(item) && !item.isEmpty()) {
                  player.drop(item, false, net.minecraft.util.Prediction.SERVER_ONLY);
               }

               allow(player, rule, true);
            }
         }
      }
   }

   public static void changedMiningBlock(ServerLevel world, BlockPos pos, BlockState state) {
      String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
      if (natural(id) || state.is(BlockTags.LOGS)) {
         RpData data = RpMod.data(world.getServer());
         if (data != null) {
            if (data.placedOre.computeIfAbsent(world.dimension().identifier().toString(), ignore -> new HashSet<>()).add(pos.asLong())) {
               data.mark("non-natural block");
            }
         }
      }
   }

   public static boolean natural(String path) {
      return path.endsWith("_ore") || path.equals("ancient_debris") || NATURAL.contains(path);
   }

   public static boolean clearMiningPlacement(ServerLevel world, BlockPos pos) {
      RpData data = RpMod.data(world.getServer());
      if (data == null) {
         return false;
      } else {
         Set<Long> placed = data.placedOre.get(world.dimension().identifier().toString());
         if (placed != null && placed.remove(pos.asLong())) {
            data.mark("removed placed block");
            return true;
         } else {
            return false;
         }
      }
   }

   private static void blockBroken(ServerPlayer player, ServerLevel world, BlockPos pos, BlockState state) {
      String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
      if (!clearMiningPlacement(world, pos)) {
         XpActions.mined(player, state, path, natural(path));
         if (natural(path)) {
            StatPassives.naturalMining(player);
         }
      }
   }

   public static int startEncounter(ServerPlayer player) {
      RpData.Zone zone = RpMod.zone(player);
      if (zone == null) {
         return RpCommands.fail(player, Component.translatable("personage.encounter.stand_in_zone"));
      } else {
         Map<String, Gameplay.Encounter> map = RpMod.data(player).encounters;
         if (map.containsKey(zone.name()) && !map.get(zone.name()).complete) {
            return RpCommands.fail(player, Component.translatable("personage.encounter.active"));
         } else {
            Gameplay.Encounter encounter = new Gameplay.Encounter();
            AABB box = new AABB(zone.x1(), zone.y1(), zone.z1(), zone.x2() + 1, zone.y2() + 1, zone.z2() + 1);

            for (Monster hostile : player.level().getEntitiesOfClass(Monster.class, box, mob -> mob.isAlive())) {
               encounter.targets.add(hostile.getUUID());
            }

            if (encounter.targets.isEmpty()) {
               return RpCommands.fail(player, Component.translatable("personage.encounter.no_mobs"));
            } else {
               map.put(zone.name(), encounter);
               return RpCommands.changed(player, Component.translatable("personage.encounter.started", encounter.targets.size()));
            }
         }
      }
   }

   public static int finishEncounter(ServerPlayer player) {
      Gameplay.Encounter encounter = encounter(player);
      return encounter != null && encounter.dead.containsAll(encounter.targets)
         ? RpCommands.changed(player, Component.translatable("personage.encounter.won"))
         : RpCommands.fail(player, Component.translatable("personage.encounter.not_cleared"));
   }

   private static Gameplay.Encounter encounter(ServerPlayer player) {
      RpData.Zone zone = RpMod.zone(player);
      return zone == null ? null : RpMod.data(player).encounters.get(zone.name());
   }

   private static String buildKey(ServerLevel world, BlockPos pos) {
      return world.dimension().identifier() + "/" + pos.asLong();
   }

   public static void onPlacement(ServerPlayer player, BlockPos pos) {
      ServerLevel world = player.level();
      changedMiningBlock(world, pos, world.getBlockState(pos));
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && !player.isCreative() && !player.isSpectator()) {
         RpData data = RpMod.data(player);
         String dimension = world.dimension().identifier().toString();
         if (!data.builtPositions.getOrDefault(dimension, Set.of()).contains(pos.asLong())) {
            BlockState state = world.getBlockState(pos);
            Experience.touch(player);
            if (state.isSolidRender() && !state.hasBlockEntity()) {
               BUILDS.put(buildKey(world, pos), new Gameplay.PendingBuild(player.getUUID(), hero.id, world, pos.immutable(), state, System.currentTimeMillis()));
            }
         }
      }
   }

   public static void invalidatePlacement(ServerLevel world, BlockPos pos) {
      BUILDS.remove(buildKey(world, pos));
   }

   private static void payBuilds(MinecraftServer server) {
      long now = System.currentTimeMillis();
      Iterator<Gameplay.PendingBuild> iterator = BUILDS.values().iterator();

      while (iterator.hasNext()) {
         Gameplay.PendingBuild pending = iterator.next();
         if (pending.world.getServer() == server && now - pending.since >= 60000L) {
            ServerPlayer player = server.getPlayerList().getPlayer(pending.account);
            if (player != null || now - pending.since >= 180000L) {
               iterator.remove();
               RpData.Hero hero = player == null ? null : RpMod.hero(player);
               if (player != null
                  && !player.isCreative()
                  && !player.isSpectator()
                  && hero != null
                  && hero.id.equals(pending.hero)
                  && pending.world.getChunkAt(pending.pos).getBlockState(pending.pos).equals(pending.state)) {
                  RpData data = RpMod.data(player);
                  Set<Long> positions = data.builtPositions.computeIfAbsent(pending.world.dimension().identifier().toString(), ignore -> new HashSet<>());
                  if (positions.add(pending.pos.asLong())) {
                     data.mark("construction");
                     boolean site = data.buildSites
                        .values()
                        .stream()
                        .anyMatch(zone -> zone.contains(pending.world.dimension().identifier().toString(), pending.pos));
                     XpActions.built(player, site);
                  }
               }
            }
         }
      }
   }

   private static void checkLandmarks(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && !player.isCreative() && !player.isSpectator()) {
         RpData data = RpMod.data(player);
         String dimension = player.level().dimension().identifier().toString();

         for (RpData.Zone landmark : data.landmarks.values()) {
            if (landmark.contains(dimension, player.blockPosition())
               && data.discoveries.computeIfAbsent(hero.id, ignore -> new HashSet<>()).add(landmark.name())) {
               XpActions.landmark(player);
               data.mark("discovery");
               player.sendSystemMessage(Component.translatable("personage.landmark.discovered", landmark.name()));
            }
         }
      }
   }

   public static boolean sameExpedition(ServerPlayer bard, ServerPlayer target) {
      Gameplay.Encounter shared = encounter(bard);
      return shared != null && !shared.complete && shared == encounter(target);
   }

   public static void recordHeal(ServerPlayer bard, ServerPlayer target, float healed) {
      Gameplay.Encounter encounter = encounter(bard);
      if (encounter != null && encounter == encounter(target) && !encounter.complete) {
         float cap = encounter.receivedDamage.getOrDefault(target.getUUID(), 0.0F);
         float credited = Math.min(cap, healed);
         if (credited > 0.0F) {
            encounter.receivedDamage.put(target.getUUID(), cap - credited);
            encounter.contribution.merge(RpMod.hero(bard).id, credited, Float::sum);
         }
      }
   }

   public static final class Encounter {
      final Set<UUID> targets = new HashSet<>();
      final Set<UUID> dead = new HashSet<>();
      final Set<UUID> credited = new HashSet<>();
      final Map<UUID, Float> contribution = new HashMap<>();
      final Map<UUID, Float> receivedDamage = new HashMap<>();
      boolean complete;
   }

   private record PendingBuild(UUID account, UUID hero, ServerLevel world, BlockPos pos, BlockState state, long since) {
   }
}
