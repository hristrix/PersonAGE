package com.hristrix.personage.ability;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.Automation;
import com.hristrix.personage.gameplay.Equipment;
import com.hristrix.personage.gameplay.Gameplay;
import com.hristrix.personage.network.RpNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.Holder.Reference;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.component.SuspiciousStewEffects.Entry;
import net.minecraft.world.item.enchantment.Enchantable;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentTarget;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments.Mutable;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class StatPassives {
   private static final EquipmentSlot[] ARMOR = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final Map<UUID, StatPassives.Movement> MOVEMENT = new HashMap<>();
   private static final Map<UUID, Integer> ROOTED = new HashMap<>();
   private static final Map<UUID, Map<Holder<MobEffect>, MobEffectInstance>> CONDITIONAL_EFFECTS = new HashMap<>();
   private static final Map<UUID, Integer> MINED = new HashMap<>();
   private static final ThreadLocal<ServerPlayer> ORE_MINER = new ThreadLocal<>();

   private StatPassives() {
   }

   static void modifier(LivingEntity entity, Holder<Attribute> field, String id, double value) {
      setModifier(entity, field, id, value, Operation.ADD_VALUE, false);
   }

   private static void setModifier(LivingEntity entity, Holder<Attribute> field, String id, double value, Operation operation, boolean persistent) {
      AttributeInstance attr = entity.getAttribute(field);
      if (attr != null) {
         Identifier key = Identifier.fromNamespaceAndPath("personage", id);
         AttributeModifier previous = attr.getModifier(key);
         if (previous == null || previous.amount() != value || previous.operation() != operation) {
            attr.removeModifier(key);
            if (value != 0.0) {
               AttributeModifier mod = new AttributeModifier(key, value, operation);
               if (persistent) {
                  attr.addPermanentModifier(mod);
               } else {
                  attr.addTransientModifier(mod);
               }
            }
         }
      }
   }

   public static void updateArmor(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      double value = 0.0;
      if (hero != null && !player.isSpectator()) {
         double smith = (
               SkillTrees.step(SkillTrees.rank(hero, Profession.SMITH, 0), 11, 5) + SkillTrees.step(SkillTrees.rank(hero, Profession.SMITH, 2), 16, 5)
            )
            * 0.5;
         value = 2 * SkillTrees.step(SkillTrees.rank(hero, Profession.NOBLE, 1), 31, 4);
         if (smith > 0.0) {
            int pieces = 0;

            for (EquipmentSlot slot : ARMOR) {
               Equipment.Rule rule = Gameplay.equipmentRule(player, player.getItemBySlot(slot), Equipment.Action.ARMOR, false);
               if (rule != null && rule.stat() == Profession.Stat.VIT && Gameplay.allow(player, rule, false)) {
                  pieces++;
               }
            }

            value += smith * pieces / 4.0;
         }
      }

      modifier(player, Attributes.ARMOR_TOUGHNESS, "tree_toughness", value);
      modifier(player, Attributes.MAX_HEALTH, "tree_health", SkillTrees.step(SkillTrees.rank(hero, Profession.SMITH, 2), 31, 4));
      modifier(
         player,
         Attributes.KNOCKBACK_RESISTANCE,
         "tree_knockback",
         0.02 * SkillTrees.step(SkillTrees.rank(hero, Profession.WARRIOR, 0), 11, 5)
            + 0.05 * SkillTrees.step(SkillTrees.rank(hero, Profession.SMITH, 2), 26, 5)
      );
      setModifier(
         player,
         Attributes.FALL_DAMAGE_MULTIPLIER,
         "cart_path_fall",
         mapHeld(player) && !CombatPassives.tagged(player) ? -0.05 * SkillTrees.step(SkillTrees.rank(hero, Profession.CARTOGRAPHER, 1), 31, 4) : 0.0,
         Operation.ADD_MULTIPLIED_TOTAL,
         false
      );
      modifier(player, Attributes.SNEAKING_SPEED, "tree_swift", SkillTrees.step(SkillTrees.rank(hero, Profession.WARRIOR, 2), 31, 4) * 0.1);
      modifier(
         player,
         Attributes.WATER_MOVEMENT_EFFICIENCY,
         "tree_depth",
         Math.min(3, SkillTrees.step(SkillTrees.rank(hero, Profession.CARTOGRAPHER, 2), 31, 4)) / 3.0
      );
   }

   public static float fallProtection(ServerPlayer player, float protection) {
      int passive = SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.WARRIOR, 1), 31, 4);
      if (passive == 0) {
         return protection;
      } else {
         Reference<Enchantment> enchantment = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FEATHER_FALLING);
         int boots = EnchantmentHelper.getItemEnchantmentLevel(enchantment, player.getItemBySlot(EquipmentSlot.FEET));
         return protection + 3 * Math.max(0, passive - boots);
      }
   }

   static boolean mapHeld(Player p) {
      return p.getMainHandItem().is(Items.FILLED_MAP) || p.getOffhandItem().is(Items.FILLED_MAP);
   }

   static void root(LivingEntity target) {
      if (target.isAlive()) {
         ROOTED.put(target.getUUID(), ((ServerLevel)target.level()).getServer().getTickCount() + 20);
         setModifier(target, Attributes.MOVEMENT_SPEED, "hammer_root", -1.0, Operation.ADD_MULTIPLIED_TOTAL, false);
      }
   }

   public static boolean rooted(LivingEntity target) {
      return target.level() instanceof ServerLevel world && ROOTED.getOrDefault(target.getUUID(), 0) > world.getServer().getTickCount();
   }

   public static void updateRoot(LivingEntity entity) {
      if (ROOTED.containsKey(entity.getUUID()) && !rooted(entity)) {
         ROOTED.remove(entity.getUUID());
         modifier(entity, Attributes.MOVEMENT_SPEED, "hammer_root", 0.0);
      }
   }

   public static void updateEffects(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && !player.isSpectator() && player.isAlive()) {
         UUID id = player.getUUID();
         boolean sprint = player.isSprinting();
         boolean sneak = player.isShiftKeyDown();
         Horse horse = player.getVehicle() instanceof Horse current ? current : null;
         StatPassives.Movement old = MOVEMENT.getOrDefault(id, new StatPassives.Movement(false, false, 0, 0, null, null, 0.0));
         boolean combat = CombatPassives.tagged(player);
         boolean map = mapHeld(player);
         int cart = SkillTrees.rank(hero, Profession.CARTOGRAPHER, 1);
         int early = SkillTrees.rank(hero, Profession.CARTOGRAPHER, 0);
         int cavalry = SkillTrees.rank(hero, Profession.NOBLE, 2);
         Vec3 position = player.position();
         double traveled = horse != null && horse == old.horse && map && old.position != null
            ? Math.sqrt(position.subtract(old.position).horizontalDistanceSqr())
            : 0.0;
         double distance = traveled > 0.1 && traveled < 35.0 ? Math.min(60.0, old.distance + traveled) : 0.0;
         if (old.horse != null && old.horse != horse) {
            clearRider(old.horse);
            if (!old.horse.isAlive() && cavalry >= 30 && CombatPassives.ready(player, "horse_loss", 60)) {
               CombatPassives.effect(player, MobEffects.SPEED, 60, 1);
            }
         }

         if (horse != null) {
            applyRider(horse, player);
            setModifier(
               horse,
               Attributes.MOVEMENT_SPEED,
               "cart_mount",
               0.01 * SkillTrees.step(early, 6, 5) * (int)(distance / 20.0),
               Operation.ADD_MULTIPLIED_TOTAL,
               false
            );
            int leap = SkillTrees.step(early, 11, 5);
            modifier(horse, Attributes.JUMP_STRENGTH, "cart_jump", !combat && map && leap > 0 && horse.getY() >= 120 - 10 * leap ? 0.1 : 0.0);
            if (cavalry >= 26) {
               maintain(horse, MobEffects.WEAVING, 0, 30);
            }

            int healing = SkillTrees.step(cavalry, 31, 4);
            if (healing > 0 && horse.getHealth() < horse.getMaxHealth() && CombatPassives.ready(player, "cavalry_regen", 6 - healing)) {
               horse.heal(1.0F);
            }
         }

         if (horse != null && cavalry >= 28) {
            maintain(player, MobEffects.WEAVING, 0, 30);
         }

         int melee = SkillTrees.step(SkillTrees.rank(hero, Profession.WARRIOR, 1), 26, 5);
         int ranged = SkillTrees.step(SkillTrees.rank(hero, Profession.WARRIOR, 2), 26, 5);
         if (hero.warriorInvisibility && sprint && !old.sprint && melee > 0 && CombatPassives.ready(player, "warrior_invis_sprint", 60)) {
            CombatPassives.support(player, MobEffects.INVISIBILITY, 20 * melee, 10 * melee, 0);
         }

         if (hero.warriorInvisibility && sneak && !old.sneak && ranged > 0 && CombatPassives.ready(player, "warrior_invis_sneak", 60)) {
            CombatPassives.support(player, MobEffects.INVISIBILITY, 20 * ranged, 10 * ranged, 0);
         }

         int moving = !sprint && !sneak ? 0 : old.moving + 1;
         int warriorSpeed = SkillTrees.step(SkillTrees.rank(hero, Profession.WARRIOR, 0), 6, 5);
         if (moving >= 3 && warriorSpeed > 0 && CombatPassives.ready(player, "warrior_move", 60)) {
            CombatPassives.effect(player, MobEffects.SPEED, 20 * warriorSpeed, 0);
         }

         int night = SkillTrees.step(cart, 26, 5);
         maintainWhile(player, MobEffects.NIGHT_VISION, 0, 240, night > 0 && map && player.getY() >= 78 - 3 * night);
         int waterTicks = player.isUnderWater() ? old.swim + 1 : 0;
         boolean depthFour = SkillTrees.rank(hero, Profession.CARTOGRAPHER, 2) >= 34;
         if (waterTicks == 0 && old.swim >= 2 && depthFour && CombatPassives.ready(player, "cart_swim", 20)) {
            CombatPassives.effect(player, MobEffects.SPEED, 60, 1);
         }

         setModifier(
            player,
            Attributes.MOVEMENT_SPEED,
            "cart_map",
            !combat && map ? (Math.min(5, early) + SkillTrees.step(cart, 21, 5)) * 0.02 : 0.0,
            Operation.ADD_MULTIPLIED_TOTAL,
            false
         );
         int noble = SkillTrees.rank(hero, Profession.NOBLE, 1);
         if (noble >= 26 && CombatPassives.consul(player)) {
            for (ServerPlayer ally : RpMod.server(player).getPlayerList().getPlayers()) {
               if (ally.level() == player.level() && ally.distanceToSqr(player) <= 256.0 && CombatPassives.ally(player, ally)) {
                  maintain(ally, MobEffects.HASTE, 0, 30);
               }
            }
         }

         int luck = SkillTrees.step(SkillTrees.rank(hero, Profession.MERCHANT, 0), 11, 5);
         if (luck > 0) {
            maintain(player, MobEffects.LUCK, (luck - 1) / 2, 30);
         }

         if (SkillTrees.rank(hero, Profession.MERCHANT, 1) == 35) {
            maintain(player, MobEffects.HERO_OF_THE_VILLAGE, 0, 30);
         }

         heldEffects(player);
         MOVEMENT.put(id, new StatPassives.Movement(sprint, sneak, moving, waterTicks, horse, position, distance));
      }
   }

   public static void heldEffects(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      ItemStack hand = player.getMainHandItem();
      boolean playing = player.isAlive() && !player.isSpectator();
      maintainWhile(player, MobEffects.HASTE, 1, 30, playing && Equipment.isHammer(hand) && SkillTrees.rank(hero, Profession.MINER, 1) == 35);
      int hoe = SkillTrees.rank(hero, Profession.FARMER, 2);
      maintainWhile(player, MobEffects.STRENGTH, hoe == 35 ? 1 : 0, 30, playing && hoe >= 16 && Equipment.path(hand).endsWith("_hoe"));
   }

   private static void maintainWhile(ServerPlayer target, Holder<MobEffect> type, int amplifier, int ticks, boolean active) {
      UUID id = target.getUUID();
      Map<Holder<MobEffect>, MobEffectInstance> effects = CONDITIONAL_EFFECTS.get(id);
      MobEffectInstance current = target.getEffect(type);
      MobEffectInstance previous = effects == null ? null : effects.get(type);
      boolean ours = previous != null && previous == current && current.getDuration() <= ticks && !current.isInfiniteDuration();
      if (ours && (!active || current.getAmplifier() != amplifier)) {
         target.removeEffect(type);
         current = target.getEffect(type);
      }

      if (!active) {
         if (effects != null) {
            effects.remove(type);
            if (effects.isEmpty()) {
               CONDITIONAL_EFFECTS.remove(id);
            }
         }
      } else {
         if ((current == null || current.getAmplifier() < amplifier || ours && current.getDuration() <= ticks - 10)
            && CombatPassives.effect(target, type, ticks, amplifier)
            && (current == null || ours)) {
            CONDITIONAL_EFFECTS.computeIfAbsent(id, key -> new HashMap<>()).put(type, target.getEffect(type));
         }
      }
   }

   private static void maintain(LivingEntity target, Holder<MobEffect> type, int amplifier, int ticks) {
      MobEffectInstance active = target.getEffect(type);
      if (active == null || active.getAmplifier() <= amplifier && active.getDuration() < ticks && !active.isInfiniteDuration()) {
         CombatPassives.effect(target, type, ticks, amplifier);
      }
   }

   private static void clearRider(Horse horse) {
      modifier(horse, Attributes.ARMOR, "rider_armor", 0.0);
      modifier(horse, Attributes.JUMP_STRENGTH, "cart_jump", 0.0);
      modifier(horse, Attributes.MOVEMENT_SPEED, "cart_mount", 0.0);
   }

   static void applyHorseArmor(AbstractHorse horse, ServerPlayer rider) {
      modifier(horse, Attributes.ARMOR, "rider_armor", SkillTrees.step(SkillTrees.rank(RpMod.hero(rider), Profession.NOBLE, 0), 6, 5));
   }

   private static void applyRider(Horse horse, ServerPlayer rider) {
      if (horse.getOwnerReference() != null && rider.getUUID().equals(horse.getOwnerReference().getUUID())) {
         float before = horse.getMaxHealth();
         setModifier(
            horse,
            Attributes.MAX_HEALTH,
            "rider_health",
            SkillTrees.step(SkillTrees.rank(RpMod.hero(rider), Profession.NOBLE, 0), 1, 5),
            Operation.ADD_VALUE,
            true
         );
         if (horse.getMaxHealth() > before) {
            horse.heal(horse.getMaxHealth() - before);
         }

         if (horse.getHealth() > horse.getMaxHealth()) {
            horse.setHealth(horse.getMaxHealth());
         }
      }

      applyHorseArmor(horse, rider);
   }

   public static void breed(ServerPlayer p, LivingEntity child) {
      if (child instanceof Horse && SkillTrees.rank(RpMod.hero(p), Profession.FARMER, 1) == 35) {
         for (Holder<Attribute> field : List.of(Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
            setModifier(child, field, "farmer_bred", 0.2, Operation.ADD_MULTIPLIED_TOTAL, true);
         }

         child.setHealth(child.getMaxHealth());
      }
   }

   public static void disconnect(UUID player) {
      CONDITIONAL_EFFECTS.remove(player);
      StatPassives.Movement previous = MOVEMENT.remove(player);
      if (previous != null && previous.horse != null) {
         clearRider(previous.horse);
      }
   }

   public static ItemStack miningLootTool(ServerLevel world, BlockState state, ServerPlayer player, ItemStack tool) {
      if (!player.isCreative() && !player.isSpectator() && !tool.isEmpty() && Equipment.isTool(tool)) {
         RpData.Hero hero = RpMod.hero(player);
         if (hero != null && (!state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state))) {
            int fortune = SkillTrees.step(SkillTrees.rank(hero, Profession.MINER, 1), 31, 4);
            if (fortune == 0) {
               return tool;
            } else {
               Registry<Enchantment> enchants = world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
               Reference<Enchantment> silk = enchants.getOrThrow(Enchantments.SILK_TOUCH);
               Reference<Enchantment> fortuneKey = enchants.getOrThrow(Enchantments.FORTUNE);
               ItemEnchantments current = EnchantmentHelper.getEnchantmentsForCrafting(tool);
               if (current.getLevel(silk) <= 0 && current.getLevel(fortuneKey) < fortune) {
                  ItemStack lootTool = tool.copy();
                  Mutable updated = new Mutable(current);
                  updated.set(fortuneKey, fortune);
                  EnchantmentHelper.setEnchantments(lootTool, updated.toImmutable());
                  return lootTool;
               } else {
                  return tool;
               }
            }
         } else {
            return tool;
         }
      } else {
         return tool;
      }
   }

   public static float miningSpeed(Player p, BlockState state, float speed) {
      ItemStack tool = p.getMainHandItem();
      if (tool.getDestroySpeed(state) <= 1.0F) {
         return speed;
      } else {
         String id = Equipment.path(tool);
         RpData.Hero hero = p instanceof ServerPlayer server ? RpMod.hero(server) : null;
         int common = p instanceof ServerPlayer ? SkillTrees.rank(hero, Profession.MINER, 0) : RpNetwork.clientRank(Profession.MINER, 0);
         int branch = p instanceof ServerPlayer ? SkillTrees.rank(hero, Profession.MINER, 1) : RpNetwork.clientRank(Profession.MINER, 1);
         int rank = !id.startsWith("wood") && !id.startsWith("stone")
            ? (!id.startsWith("copper") && !id.startsWith("gold") && !id.startsWith("iron") ? 0 : SkillTrees.step(branch, 16, 5))
            : SkillTrees.step(common, 1, 5);
         rank = Math.max(rank, SkillTrees.step(branch, 26, 5));
         if (rank == 0) {
            return speed;
         } else {
            Reference<Enchantment> entry = p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
            int existing = EnchantmentHelper.getItemEnchantmentLevel(entry, tool);
            return rank <= existing ? speed : speed + (rank * rank + 1 - (existing == 0 ? 0 : existing * existing + 1));
         }
      }
   }

   public static void naturalMining(ServerPlayer p) {
      int mine = SkillTrees.rank(RpMod.hero(p), Profession.MINER, 1);
      int haste = SkillTrees.step(mine, 21, 5);
      if (haste != 0) {
         int blocks = MINED.merge(p.getUUID(), 1, Integer::sum);
         if (blocks >= 12) {
            MINED.remove(p.getUUID());
            if (CombatPassives.ready(p, "miner_haste", 20)) {
               CombatPassives.effect(p, MobEffects.HASTE, (2 + haste) * 20, mine == 35 ? 1 : 0);
            }
         }
      }
   }

   public static void trade(ServerPlayer p, MerchantOffer offer, int paidEmeralds) {
      int tradeRank = SkillTrees.rank(RpMod.hero(p), Profession.MERCHANT, 1);
      int bulk = SkillTrees.step(tradeRank, 16, 5);
      if (paidEmeralds >= 8
         && !offer.getResult().is(Items.EMERALD)
         && bulk != 0
         && !p.isCreative()
         && !p.isSpectator()
         && p.getRandom().nextInt(100) < 5 + 5 * bulk) {
         p.handleExtraItemsCreatedOnUse(new ItemStack(Items.EMERALD));
         p.sendOverlayMessage(Component.translatable("personage.trade.bonus_emerald"));
      }
   }

   public static boolean saveTradeUse(ServerPlayer player) {
      int rank = SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.MERCHANT, 1), 31, 4);
      return rank > 0 && player.getRandom().nextInt(100) < 5 + rank * 5;
   }

   public static int merchantReputation(Villager villager, Player player, int reputation) {
      if (player instanceof ServerPlayer server) {
         int rank = SkillTrees.step(SkillTrees.rank(RpMod.hero(server), Profession.MERCHANT, 0), 6, 5);
         if (rank == 0) {
            return reputation;
         } else {
            int penalty = villager.getGossips().getReputation(player.getUUID(), type -> type == GossipType.MINOR_NEGATIVE);
            return reputation - Math.round(penalty * rank * 0.2F);
         }
      } else {
         return reputation;
      }
   }

   public static void merchantTwins(ServerLevel world, Villager parent, Villager other, Villager child) {
      RpData data = RpMod.data(world.getServer());
      if (data != null) {
         UUID city = data.villagerCities.get(parent.getUUID());
         if (city != null && city.equals(data.villagerCities.get(other.getUUID()))) {
            int chance = world.players()
               .stream()
               .filter(p -> p.distanceToSqr(parent) <= 256.0 && !p.isSpectator())
               .map(RpMod::hero)
               .filter(hero -> hero != null && city.equals(hero.village))
               .mapToInt(hero -> 2 * SkillTrees.step(SkillTrees.rank(hero, Profession.MERCHANT, 1), 21, 5))
               .max()
               .orElse(0);
            if (chance != 0 && world.getRandom().nextInt(100) < chance) {
               Villager sibling = parent.getBreedOffspring(world, other);
               if (sibling != null) {
                  sibling.setAge(child.getAge());
                  sibling.snapTo(child.getX(), child.getY(), child.getZ(), child.getYRot(), child.getXRot());
                  world.addFreshEntityWithPassengers(sibling);
               }
            }
         }
      }
   }

   public static void raidOmen(ServerPlayer player, ItemStack bottle) {
      if (bottle.is(Items.OMINOUS_BOTTLE)) {
         int rank = SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.MERCHANT, 1), 26, 5);
         MobEffectInstance omen = player.getEffect(MobEffects.BAD_OMEN);
         if (rank != 0 && omen != null && omen.getAmplifier() < 4) {
            int amplifier = Math.min(4, omen.getAmplifier() + (rank + 1) / 2);
            player.removeEffect(MobEffects.BAD_OMEN);
            CombatPassives.effect(player, MobEffects.BAD_OMEN, omen.getDuration(), amplifier);
         }
      }
   }

   public static List<ItemStack> emeraldLoot(ServerPlayer player, ServerLevel world, BlockPos pos, BlockState block, List<ItemStack> original) {
      if (!player.isCreative()
         && (block.is(Blocks.EMERALD_ORE) || block.is(Blocks.DEEPSLATE_EMERALD_ORE))
         && naturalToolUse(player, pos, block)
         && !original.stream().noneMatch(drop -> drop.is(Items.EMERALD))
         && player.getRandom().nextInt(100) < 10 * SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.MERCHANT, 0), 1, 5)) {
         ArrayList<ItemStack> drops = new ArrayList<>(original);
         drops.add(new ItemStack(Items.EMERALD));
         return drops;
      } else {
         return original;
      }
   }

   public static void potionStacks(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && !player.isSpectator()) {
         int alchemy = 1 + SkillTrees.step(SkillTrees.rank(hero, Profession.ALCHEMIST, 2), 31, 4);
         int enchanting = 1 + SkillTrees.step(SkillTrees.rank(hero, Profession.ENCHANTER, 2), 31, 4);
         int stew = Math.max(1, SkillTrees.step(SkillTrees.rank(hero, Profession.FARMER, 0), 11, 5));
         Inventory inventory = player.getInventory();
         ArrayList<ItemStack> overflow = new ArrayList<>();

         for (int slot = 0; slot < 36; slot++) {
            normalizePotions(inventory.getItem(slot), alchemy, enchanting, stew, overflow);
         }

         normalizePotions(player.getOffhandItem(), alchemy, enchanting, stew, overflow);
         normalizePotions(player.containerMenu.getCarried(), alchemy, enchanting, stew, overflow);

         for (ItemStack stack : overflow) {
            player.handleExtraItemsCreatedOnUse(stack);
         }

         if (!overflow.isEmpty()) {
            inventory.setChanged();
         }
      }
   }

   public static boolean potionPolarity(ItemStack stack, boolean positive) {
      PotionContents contents = (PotionContents)stack.get(DataComponents.POTION_CONTENTS);
      if (contents == null) {
         return false;
      } else {
         boolean found = false;

         for (MobEffectInstance effect : contents.getAllEffects()) {
            MobEffectCategory category = ((MobEffect)effect.getEffect().value()).getCategory();
            if (category != (positive ? MobEffectCategory.BENEFICIAL : MobEffectCategory.HARMFUL)) {
               return false;
            }

            found = true;
         }

         return found;
      }
   }

   private static void normalizePotions(ItemStack stack, int alchemy, int enchanting, int stew, List<ItemStack> overflow) {
      if (stack.is(Items.SUSPICIOUS_STEW)) {
         normalizeStack(stack, stew, overflow);
      } else if (stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION)) {
         int max = 1;
         if (stack.is(Items.SPLASH_POTION)) {
            max = potionPolarity(stack, true) ? alchemy : (potionPolarity(stack, false) ? enchanting : 1);
         }

         normalizeStack(stack, max, overflow);
      }
   }

   private static void normalizeStack(ItemStack stack, int max, List<ItemStack> overflow) {
      if (!Objects.equals(stack.get(DataComponents.MAX_STACK_SIZE), max)) {
         stack.set(DataComponents.MAX_STACK_SIZE, max);
      }

      while (stack.getCount() > max) {
         overflow.add(stack.split(Math.min(max, stack.getCount() - max)));
      }
   }

   public static int looting(ServerPlayer p) {
      return SkillTrees.step(SkillTrees.rank(RpMod.hero(p), Profession.FARMER, 1), 31, 4);
   }

   public static boolean naturalToolUse(ServerPlayer player, BlockPos pos, BlockState block) {
      ServerLevel world = player.level();
      Set<Long> tracked = RpMod.data(player).placedOre.get(world.dimension().identifier().toString());
      String id = BuiltInRegistries.BLOCK.getKey(block.getBlock()).getPath();
      return Gameplay.natural(id) && (tracked == null || !tracked.contains(pos.asLong()));
   }

   public static boolean saveWear(ServerPlayer p, ItemStack tool) {
      RpData.Hero hero = RpMod.hero(p);
      int chance = 2 * SkillTrees.step(SkillTrees.rank(hero, Profession.MINER, 0), 6, 5)
         + 3 * SkillTrees.step(SkillTrees.rank(hero, Profession.MINER, 1), 21, 5);
      return chance > 0 && p.getRandom().nextInt(100) < chance;
   }

   public static List<ItemStack> cropLoot(ServerPlayer p, BlockState block, List<ItemStack> original) {
      if (block.getBlock() instanceof CropBlock crop && crop.isMaxAge(block)) {
         RpData.Hero hero = RpMod.hero(p);
         int harvest = 2 * SkillTrees.step(SkillTrees.rank(hero, Profession.FARMER, 0), 1, 5);
         if (harvest == 0) {
            return original;
         } else {
            ArrayList<ItemStack> drops = new ArrayList<>(original);

            for (ItemStack item : original) {
               boolean seed = Equipment.path(item).endsWith("_seeds");
               if (!seed && p.getRandom().nextInt(100) < harvest) {
                  drops.add(item.copyWithCount(1));
               }
            }

            return drops;
         }
      } else {
         return original;
      }
   }

   public static void farmBreed(ServerPlayer p, Animal parent, AgeableMob baby) {
      ServerLevel world = p.level();
      RpData.Hero hero = RpMod.hero(p);
      int level = SkillTrees.rank(hero, Profession.FARMER, 1);
      int faster = SkillTrees.step(level, 26, 5);
      int age = -24000 * (100 - 5 * faster) / 100;
      if (faster > 0) {
         baby.setAge(age);
      }

      int extra = 4 * SkillTrees.step(level, 16, 5);
      if (extra != 0
         && (parent.getType() == net.minecraft.world.entity.EntityTypes.CHICKEN || parent.getType() == net.minecraft.world.entity.EntityTypes.PIG || parent.getType() == net.minecraft.world.entity.EntityTypes.SHEEP)
         && p.getRandom().nextInt(100) < extra) {
         AgeableMob sibling = parent.getBreedOffspring(world, baby);
         if (sibling != null) {
            sibling.setAge(age);
            sibling.snapTo(parent.getX(), parent.getY(), parent.getZ(), 0.0F, 0.0F);
            world.addFreshEntity(sibling);
         }
      }
   }

   public static void wool(ServerPlayer p, Sheep sheep) {
      int chance = SkillTrees.step(SkillTrees.rank(RpMod.hero(p), Profession.FARMER, 1), 21, 5) * 20;
      if (chance != 0 && p.getRandom().nextInt(100) < chance) {
         Item item = (Item)BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(sheep.getColor().getSerializedName() + "_wool"));
         sheep.spawnAtLocation(p.level(), new ItemStack(item));
      }
   }

   public static int bowCharge(ServerPlayer player, int ticks) {
      return player.getVehicle() instanceof Horse && SkillTrees.rank(RpMod.hero(player), Profession.NOBLE, 2) == 35
         ? (int)Math.round(ticks * (CombatPassives.tagged(player) ? 1.25 : 1.5))
         : ticks;
   }

   public static float clientBowCharge(Player player, float ticks) {
      return player.isLocalPlayer() && player.getVehicle() instanceof Horse && RpNetwork.clientRank(Profession.NOBLE, 2) == 35
         ? ticks * (RpNetwork.clientTimer("pvp") > System.currentTimeMillis() ? 1.25F : 1.5F)
         : ticks;
   }

   public static boolean saveBlankMap(ServerPlayer player) {
      int savings = 5 * SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.CARTOGRAPHER, 1), 16, 5);
      return !player.isCreative() && savings > 0 && player.getRandom().nextInt(100) < savings;
   }

   public static boolean infiniteArrow(ServerPlayer player, ItemStack weapon, ItemStack ammo) {
      return weapon.is(Items.BOW) && ammo.is(Items.ARROW) && SkillTrees.rank(RpMod.hero(player), Profession.WARRIOR, 2) == 35;
   }

   public static int repairDamage(ServerPlayer p, ItemStack before, ItemStack result) {
      RpData.Hero hero = RpMod.hero(p);
      int smith = SkillTrees.rank(hero, Profession.SMITH, 1);
      double bonus = smith == 35 ? 0.5 : 0.02 * SkillTrees.step(SkillTrees.rank(hero, Profession.SMITH, 0), 1, 5) + 0.03 * SkillTrees.step(smith, 21, 5);
      return Math.max(0, result.getDamageValue() - (int)Math.round((before.getDamageValue() - result.getDamageValue()) * bonus));
   }

   public static int repairCost(ServerPlayer p, int cost, int previousWork) {
      RpData.Hero hero = RpMod.hero(p);
      int smith = SkillTrees.rank(hero, Profession.SMITH, 1);
      int reduction = 5 * SkillTrees.step(smith, 16, 5);
      return Math.max(1, Math.max(1, cost - Math.min(previousWork, SkillTrees.step(smith, 31, 4))) * (100 - reduction) / 100);
   }

   public static int combineCost(ServerPlayer p, int cost, int previousWork) {
      return Math.max(1, cost - Math.min(previousWork, SkillTrees.step(SkillTrees.rank(RpMod.hero(p), Profession.ENCHANTER, 1), 21, 5)));
   }

   public static void stew(ServerPlayer p, SuspiciousStewEffects stew) {
      RpData.Hero hero = RpMod.hero(p);
      int upgrade = SkillTrees.step(SkillTrees.rank(hero, Profession.FARMER, 2), 26, 5);
      double bonus = upgrade * 0.6 * (CombatPassives.tagged(p) ? 0.5 : 1.0);
      if (bonus != 0.0) {
         for (Entry e : stew.effects()) {
            if (((MobEffect)e.effect().value()).isBeneficial() && !((MobEffect)e.effect().value()).isInstantaneous()) {
               CombatPassives.effect(p, e.effect(), (int)(e.duration() * (1.0 + bonus)), 0);
            }
         }
      }
   }

   public static int brewingTicks(ServerLevel world, BlockPos pos, int initial) {
      ServerPlayer p = Automation.operator(world, pos);
      int rank = SkillTrees.rank(p == null ? null : RpMod.hero(p), Profession.ALCHEMIST, 1);
      int reduction = 5 * SkillTrees.step(rank, 23, 8);
      return initial * (100 - reduction) / 100;
   }

   public static boolean enchantPreview(ServerPlayer player) {
      return SkillTrees.rank(RpMod.hero(player), Profession.ENCHANTER, 1) == 35;
   }

   public static void lapis(ServerPlayer player, int original) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && !player.isCreative()) {
         int chance = 30 * SkillTrees.step(SkillTrees.rank(hero, Profession.ENCHANTER, 0), 1, 5);
         int savings = chance / 100 + (player.getRandom().nextInt(100) < chance % 100 ? 1 : 0);
         savings = Math.min(original, savings);
         if (savings > 0) {
            player.handleExtraItemsCreatedOnUse(new ItemStack(Items.LAPIS_LAZULI, savings));
         }
      }
   }

   public static int alchemistFireProtection(ServerPlayer player) {
      return 2 * ((SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.ALCHEMIST, 0), 11, 5) + 1) / 2);
   }

   public static int witReduction(ServerPlayer player) {
      return SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.ENCHANTER, 1), 31, 4);
   }

   public static void beginMiningXp(ServerPlayer player, BlockPos pos) {
      ServerLevel world = player.level();
      BlockState state = world.getBlockState(pos);
      if (BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().endsWith("_ore") && naturalToolUse(player, pos, state)) {
         ORE_MINER.set(player);
      }
   }

   public static void endMiningXp() {
      ORE_MINER.remove();
   }

   public static int oreXp(int amount) {
      ServerPlayer player = ORE_MINER.get();
      return player == null ? amount : scaleXp(player, amount, 5 * SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.MINER, 0), 11, 5));
   }

   public static int extraVanillaXp(ServerPlayer player, int amount) {
      int percent = 3 * SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.ENCHANTER, 0), 11, 5);
      return scaleXp(player, amount, percent);
   }

   public static int scaleXp(ServerPlayer player, int amount, int percent) {
      if (amount > 0 && percent != 0) {
         int total = amount * percent;
         return amount + total / 100 + (player.getRandom().nextInt(100) < total % 100 ? 1 : 0);
      } else {
         return amount;
      }
   }

   public static boolean saveBoneMeal(ServerPlayer player) {
      return player.getRandom().nextInt(100) < 3 * SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.FARMER, 0), 6, 5);
   }

   public static ItemStack combatEnchant(ServerPlayer player, ItemStack original, ResourceKey<Enchantment> key, int level) {
      if (level == 0) {
         return original;
      } else {
         Reference<Enchantment> enchantment = player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
         return EnchantmentHelper.getItemEnchantmentLevel(enchantment, original) >= level ? original : enchant(original, enchantment, level);
      }
   }

   private static ItemStack enchant(ItemStack original, Holder<Enchantment> key, int level) {
      ItemStack result = original.copy();
      Mutable components = new Mutable(EnchantmentHelper.getEnchantmentsForCrafting(result));
      components.set(key, level);
      EnchantmentHelper.setEnchantments(result, components.toImmutable());
      return result;
   }

   public static int cavalryKnockback(ServerPlayer player, boolean bow) {
      if (!(player.getVehicle() instanceof Horse)) {
         return 0;
      } else {
         int rank = SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.NOBLE, 2), 16, 5);
         return bow ? (rank < 3 ? 0 : (rank == 5 ? 2 : 1)) : Math.min(rank, 2);
      }
   }

   public static boolean warriorMultishot(ServerPlayer player) {
      return SkillTrees.rank(RpMod.hero(player), Profession.WARRIOR, 2) == 35;
   }

   public static int smithThorns(ServerPlayer player) {
      return SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.SMITH, 2), 21, 5);
   }

   public static void applySmithThorns(ServerLevel world, ServerPlayer player, DamageSource damage) {
      int base = smithThorns(player);
      if (base != 0) {
         Reference<Enchantment> thorns = world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.THORNS);
         EquipmentSlot selected = EquipmentSlot.CHEST;
         int highest = 0;

         for (EquipmentSlot slot : ARMOR) {
            int level = EnchantmentHelper.getItemEnchantmentLevel(thorns, player.getItemBySlot(slot));
            if (level > highest) {
               highest = level;
               selected = slot;
            }
         }

         ((Enchantment)thorns.value())
            .doPostAttack(
               world, base + highest, new EnchantedItemInUse(player.getItemBySlot(selected), selected, player), EnchantmentTarget.VICTIM, player, damage
            );
      }
   }

   public static ItemStack crafted(ServerPlayer player, ItemStack original) {
      RpData.Hero hero = RpMod.hero(player);
      if (!original.isEmpty() && hero != null) {
         int extra = original.is(Items.GLASS_BOTTLE) ? (SkillTrees.step(SkillTrees.rank(hero, Profession.ALCHEMIST, 0), 6, 5) + 1) / 2 : 0;
         int bonus = 0;
         if (Equipment.isTool(original)
            || original.has(DataComponents.TOOL)
            || original.is(Items.SHEARS)
            || original.is(Items.FISHING_ROD)
            || original.is(Items.FLINT_AND_STEEL)) {
            bonus = 3 * SkillTrees.step(SkillTrees.rank(hero, Profession.SMITH, 0), 6, 5);
         } else if (Equipment.rule(original, Equipment.Action.ARMOR, false) != null && original.isDamageableItem()) {
            bonus = 2 * SkillTrees.step(SkillTrees.rank(hero, Profession.SMITH, 1), 26, 5);
         }

         if (extra == 0 && bonus == 0) {
            return original;
         } else {
            ItemStack result = original.copyWithCount(original.getCount() + extra);
            if (bonus > 0 && result.isDamageableItem()) {
               result.set(DataComponents.MAX_DAMAGE, result.getMaxDamage() * (100 + bonus) / 100);
            }

            return result;
         }
      } else {
         return original;
      }
   }

   public static ItemStack enchantable(ServerPlayer player, ItemStack stack) {
      RpData.Hero hero = RpMod.hero(player);
      int rank = SkillTrees.rank(hero, Profession.ENCHANTER, 1);
      int bonus = rank >= 26 ? 5 + SkillTrees.step(rank, 26, 5) : SkillTrees.step(SkillTrees.rank(hero, Profession.ENCHANTER, 0), 6, 5);
      DataComponentType<Enchantable> key = DataComponents.ENCHANTABLE;
      Enchantable current = (Enchantable)stack.get(key);
      if (bonus != 0 && current != null) {
         ItemStack copy = stack.copy();
         copy.set(key, new Enchantable(current.value() + bonus));
         return copy;
      } else {
         return stack;
      }
   }

   public static int enchantCost(ServerPlayer player, int original) {
      int rank = SkillTrees.rank(RpMod.hero(player), Profession.ENCHANTER, 1);
      return (int)Math.ceil(original * (5 - SkillTrees.step(rank, 16, 5)) / 5.0);
   }

   private record Movement(boolean sprint, boolean sneak, int moving, int swim, Horse horse, Vec3 position, double distance) {
   }
}
