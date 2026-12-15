package com.hristrix.personage.ability;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.Equipment;
import com.hristrix.personage.gameplay.Gameplay;
import com.hristrix.personage.text.RpText;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;

public final class CombatPassives {
   private static final String RAVAGER = "personage_ravager";
   private static final String SUMMONED = "personage_summoned";
   private static final String INFESTED_OWNER = "personage_fish_owner:";
   private static final Map<MinecraftServer, CombatPassives.State> WORLDS = new WeakHashMap<>();

   private CombatPassives() {
   }

   private static CombatPassives.State state(ServerPlayer player) {
      return WORLDS.computeIfAbsent(RpMod.server(player), ignored -> new CombatPassives.State());
   }

   static boolean tagged(ServerPlayer player) {
      return state(player).tags.getOrDefault(player.getUUID(), 0L) > System.currentTimeMillis();
   }

   static boolean ally(ServerPlayer a, ServerPlayer b) {
      if (a == b) {
         return true;
      } else {
         RpData.Hero first = RpMod.hero(a);
         RpData.Hero second = RpMod.hero(b);
         return first != null && second != null && first.village != null && first.village.equals(second.village) || Gameplay.sameExpedition(a, b);
      }
   }

   static boolean hostile(ServerPlayer a, ServerPlayer b) {
      return a != b && !a.isSpectator() && !b.isSpectator() && a.canHarmPlayer(b) && !ally(a, b);
   }

   public static ServerPlayer playerBehind(Entity source) {
      if (source instanceof ServerPlayer player) {
         return player;
      } else if (source instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer player) {
         return player;
      } else if (source instanceof OwnableEntity tame && tame.getOwner() instanceof ServerPlayer player) {
         return player;
      } else {
         ServerPlayer fishOwner = infestedOwner(source);
         if (fishOwner != null) {
            return fishOwner;
         } else if (source != null && source.entityTags().contains("personage_summoned") && source.level() instanceof ServerLevel world) {
            RpData data = RpMod.data(world.getServer());
            UUID owner = data == null ? null : data.merchantSummons.get(source.getUUID());
            return owner == null ? null : world.getServer().getPlayerList().getPlayer(owner);
         } else {
            return null;
         }
      }
   }

   private static ServerPlayer defender(Entity target) {
      if (target instanceof ServerPlayer player) {
         return player;
      } else {
         return target instanceof AbstractHorse && target.getFirstPassenger() instanceof ServerPlayer rider ? rider : null;
      }
   }

   private static ServerPlayer attacker(DamageSource source) {
      ServerPlayer player = playerBehind(source.getEntity());
      return player == null ? playerBehind(source.getDirectEntity()) : player;
   }

   private static boolean pvp(DamageSource source, LivingEntity target) {
      ServerPlayer a = attacker(source);
      ServerPlayer b = defender(target);
      return a != null && b != null && hostile(a, b);
   }

   public static void strike(ServerPlayer player, Entity target) {
      state(player).strikes.put(player.getUUID(), new CombatPassives.Strike(target, RpMod.server(player).getTickCount(), player.getAttackStrengthScale(0.5F)));
   }

   private static boolean charged(ServerPlayer p, Entity target) {
      CombatPassives.Strike strike = state(p).strikes.get(p.getUUID());
      return strike != null && strike.target == target && strike.tick == RpMod.server(p).getTickCount() && strike.progress >= 0.9F;
   }

   private static boolean critical(ServerPlayer player, LivingEntity target) {
      return charged(player, target)
         && player.fallDistance > 0.0
         && !player.onGround()
         && !player.onClimbable()
         && !player.isInWater()
         && !player.hasEffect(MobEffects.BLINDNESS)
         && !player.isPassenger()
         && !player.isSprinting();
   }

   private static float chargedToolDamage(ServerPlayer player, LivingEntity target, float damage) {
      MobEffectInstance strength = player.getEffect(MobEffects.STRENGTH);
      if (strength == null) {
         return damage;
      } else {
         CombatPassives.Strike strike = state(player).strikes.get(player.getUUID());
         boolean critical = critical(player, target);
         float vanillaScale = 0.2F + strike.progress * strike.progress * 0.8F;
         return Math.max(0.0F, damage - (strength.getAmplifier() + 1) * 3 * vanillaScale * (critical ? 1.5F : 1.0F));
      }
   }

   public static float damage(LivingEntity target, DamageSource source, float amount) {
      if (amount <= 0.0F) {
         return amount;
      } else {
         ServerPlayer a = attacker(source);
         ServerPlayer b = defender(target);
         if (source.getEntity() instanceof Silverfish fish && !infestedCanAttack(fish, target)) {
            return 0.0F;
         } else if ((target instanceof Villager || target instanceof WanderingTrader)
            && a != null
            && !a.isCreative()
            && !Gameplay.require(a, Profession.MERCHANT, null, 0, false)) {
            return 0.0F;
         } else if (!(
            source.getEntity() instanceof Mob mob
               && summoned(mob)
               && (a == null || !a.isAlive() || a.level() != mob.level() || !canSummonTarget(mob, target) || b != null && !hostile(a, b))
         )) {
            boolean pvp = pvp(source, target);
            float scale = pvp ? 0.5F : 1.0F;
            if (pvp && source.getEntity() != null && summoned(source.getEntity())) {
               amount *= 0.5F;
            }

            boolean combatTarget = b == null || pvp;
            if (a != null && combatTarget && (source.getEntity() == a || source.getEntity() == null)) {
               RpData.Hero hero = RpMod.hero(a);
               boolean direct = source.is(DamageTypes.PLAYER_ATTACK);
               if (direct && charged(a, target)) {
                  ItemStack held = a.getMainHandItem();
                  int hammer = SkillTrees.rank(hero, Profession.MINER, 2);
                  int melee = SkillTrees.rank(hero, Profession.WARRIOR, 1);
                  float weaponDamage = chargedToolDamage(a, target, amount);
                  if (Equipment.isHammer(held)) {
                     int late = SkillTrees.step(hammer, 31, 4);
                     float bonus = SkillTrees.step(hammer, 16, 5) * 0.05F * scale;
                     if (late > 0) {
                        bonus += (pvp ? new float[]{0.16F, 0.21F, 0.26F, 0.3125F} : new float[]{0.35F, 0.45F, 0.55F, 0.6875F})[late - 1];
                     }

                     amount += weaponDamage * bonus;
                  } else if (!Equipment.path(held).endsWith("_hoe")) {
                     amount *= 1.0F + SkillTrees.step(melee, 16, 5) * 0.02F * scale;
                  }

                  int execute = SkillTrees.step(melee, 21, 5);
                  if (execute > 0
                     && target.getHealth() <= (pvp ? new float[]{0.5F, 0.5F, 1.0F, 1.0F, 2.0F} : new float[]{1.0F, 1.0F, 2.0F, 3.0F, 4.0F})[execute - 1]
                     && target.getAbsorptionAmount() <= 0.0F) {
                     amount = Math.max(amount, target.getHealth() * 10.0F);
                  }

                  amount *= 1.0F + SkillTrees.step(SkillTrees.rank(hero, Profession.WARRIOR, 0), 1, 5) * 0.01F * scale;
                  if (a.getVehicle() instanceof AbstractHorse) {
                     amount *= 1.0F + SkillTrees.step(SkillTrees.rank(hero, Profession.NOBLE, 2), 16, 5) * 0.02F * scale;
                  }
               }

               if (source.getDirectEntity() instanceof Projectile projectile) {
                  if (a.getY() - target.getY() >= 3.0) {
                     amount *= 1.0F + SkillTrees.step(SkillTrees.rank(hero, Profession.CARTOGRAPHER, 2), 16, 5) * (pvp ? 0.01F : 0.03F);
                  }

                  if (projectile.distanceToSqr(a) >= 144.0) {
                     amount *= 1.0F
                        + (
                              SkillTrees.step(SkillTrees.rank(hero, Profession.WARRIOR, 2), 16, 5) * 0.02F
                                 + SkillTrees.step(SkillTrees.rank(hero, Profession.WARRIOR, 0), 1, 5) * 0.01F
                           )
                           * scale;
                  }
               }
            }

            if (b != null && target instanceof AbstractHorse horse) {
               StatPassives.applyHorseArmor(horse, b);
            }

            if (b != null && (pvp || a == null && source.getEntity() instanceof Mob)) {
               RpData.Hero herox = RpMod.hero(b);
               if (target instanceof AbstractHorse) {
                  int defense = SkillTrees.rank(herox, Profession.NOBLE, 1);
                  float reduction = defense == 35 ? (pvp ? 0.75F : 0.9F) : SkillTrees.step(SkillTrees.rank(herox, Profession.NOBLE, 2), 21, 5) * 0.04F * scale;
                  amount *= 1.0F - reduction;
               } else {
                  amount *= 1.0F - SkillTrees.step(SkillTrees.rank(herox, Profession.NOBLE, 1), 21, 5) * 0.03F;
               }
            }

            return amount;
         } else {
            return 0.0F;
         }
      }
   }

   private static boolean fourth(Map<UUID, Integer> strikes, ServerPlayer player) {
      return strikes.merge(player.getUUID(), 1, (previous, added) -> (previous + added) % 4) == 0;
   }

   private static ServerPlayer infestedOwner(Entity entity) {
      if (entity instanceof Silverfish && entity.level() instanceof ServerLevel world) {
         for (String tag : entity.entityTags()) {
            if (tag.startsWith("personage_fish_owner:")) {
               try {
                  return world.getServer().getPlayerList().getPlayer(UUID.fromString(tag.substring("personage_fish_owner:".length())));
               } catch (IllegalArgumentException var5) {
                  return null;
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public static boolean infestedCanAttack(Mob fish, LivingEntity target) {
      if (fish instanceof Silverfish && !fish.entityTags().stream().noneMatch(tag -> tag.startsWith("personage_fish_owner:"))) {
         ServerPlayer owner = infestedOwner(fish);
         if (owner == null) {
            return false;
         } else if (target instanceof ServerPlayer player) {
            return hostile(owner, player);
         } else {
            ServerPlayer targetOwner = playerBehind(target);
            return targetOwner == null || hostile(owner, targetOwner);
         }
      } else {
         return true;
      }
   }

   public static void associateSilverfish(Entity fish, LivingEntity host) {
      ServerPlayer owner = playerBehind(host);
      if (owner != null && SkillTrees.rank(RpMod.hero(owner), Profession.MERCHANT, 2) >= 26 && state(owner).infestedUntil.containsKey(host.getUUID())) {
         fish.addTag("personage_fish_owner:" + owner.getUUID());
         if (fish instanceof Mob mob) {
            CombatPassives.LastHit enemy = state(owner).lastOpponent.get(owner.getUUID());
            if (enemy != null
               && enemy.until > System.currentTimeMillis()
               && enemy.target.isAlive()
               && enemy.target.level() == fish.level()
               && infestedCanAttack(mob, enemy.target)) {
               mob.setTarget(enemy.target);
            }
         }
      }
   }

   private static void infest(ServerPlayer owner, LivingEntity target, int rank) {
      if (!target.hasEffect(MobEffects.INFESTED)) {
         long now = System.currentTimeMillis();
         Map<UUID, Long> timers = state(owner).infestedUntil;
         if (timers.getOrDefault(target.getUUID(), 0L) <= now) {
            if (effect(target, MobEffects.INFESTED, 60 * SkillTrees.step(rank, 26, 5), 0)) {
               timers.put(target.getUUID(), now + 120000L);
            }
         }
      }
   }

   static boolean consul(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero == null) {
         return false;
      } else {
         RpData.Village city = RpMod.data(player).village(hero);
         return city != null && hero.id.equals(city.mayor);
      }
   }

   public static void afterDamage(LivingEntity target, DamageSource source, float hits, boolean blocked) {
      ServerPlayer a = attacker(source);
      ServerPlayer b = defender(target);
      boolean pvp = pvp(source, target);
      if (pvp && (hits > 0.0F || blocked)) {
         tag(a, b);
         tag(b, a);
      }

      if (a != null && (pvp || b == null) && source.getEntity() == a && hits > 0.0F) {
         if (SkillTrees.rank(RpMod.hero(a), Profession.MERCHANT, 2) >= 31) {
            assignThreat(a, target);
         }

         RpData.Hero hero = RpMod.hero(a);
         ItemStack held = a.getMainHandItem();
         if (source.is(DamageTypes.PLAYER_ATTACK) && charged(a, target)) {
            int hammer = SkillTrees.rank(hero, Profession.MINER, 2);
            if (Equipment.isHammer(held) && hammer >= 26 && target.isAlive()) {
               hammerHeal(a, hammer, pvp, hits);
            }

            if (Equipment.isHammer(held)) {
               int haste = SkillTrees.step(hammer, 21, 5);
               if (haste > 0 && ready(a, "hammer_haste", 25)) {
                  effect(a, MobEffects.HASTE, 20 * haste, 0);
               }

               if (hammer == 35 && critical(a, target) && fourth(state(a).hammerCrits, a)) {
                  StatPassives.root(target);
               }
            }

            if (SkillTrees.rank(hero, Profession.WARRIOR, 1) == 35 && critical(a, target) && fourth(state(a).warriorCrits, a)) {
               effect(target, MobEffects.HUNGER, 40, 99);
            }

            if (Equipment.path(held).endsWith("_hoe")) {
               int level = SkillTrees.rank(hero, Profession.FARMER, 2);
               int slow = SkillTrees.step(level, 21, 5);
               if (slow > 0 && ready(a, "hoe_slow", 15)) {
                  effect(target, MobEffects.SLOWNESS, 30 + slow * 10, 0);
                  int speed = SkillTrees.step(level, 31, 4);
                  if (speed > 0 && ready(a, "hoe_speed", 15)) {
                     effect(a, MobEffects.SPEED, (pvp ? 10 : 20) * speed, 0);
                  }
               }
            }
         } else if (source.getDirectEntity() instanceof Projectile) {
            int cart = SkillTrees.step(SkillTrees.rank(hero, Profession.CARTOGRAPHER, 2), 26, 5);
            if (cart > 0 && target.distanceToSqr(a) >= 324.0 && ready(a, "cart_glow_" + target.getUUID(), 5)) {
               effect(target, MobEffects.GLOWING, cart * (pvp ? 10 : 20), 0);
            }

            int ranged = SkillTrees.step(SkillTrees.rank(hero, Profession.WARRIOR, 2), 21, 5);
            if (ranged > 0 && target.distanceToSqr(a) < 25.0 && ready(a, "ranged_speed", 30)) {
               effect(a, MobEffects.SPEED, ranged * 20, 0);
            }
         }
      }

      if (hits > 0.0F && target.isAlive() && target instanceof Mob mob && summoned(mob)) {
         ServerPlayer owner = playerBehind(mob);
         int rank = SkillTrees.rank(owner == null ? null : RpMod.hero(owner), Profession.MERCHANT, 2);
         if (rank >= 26 && (mob instanceof Vex || mob.entityTags().contains("personage_ravager"))) {
            infest(owner, mob, rank);
         }
      }

      if (b != null && b == target && b.isAlive() && (!(hits <= 0.0F) || blocked)) {
         LivingEntity enemy = (LivingEntity)(a != null && pvp ? a : (source.getEntity() instanceof Mob mobx && attacker(source) == null ? mobx : null));
         RpData.Hero hero = RpMod.hero(b);
         int merchant = SkillTrees.rank(hero, Profession.MERCHANT, 2);
         float threshold = b.getMaxHealth() * 0.6F;
         boolean below35 = b.getHealth() < b.getMaxHealth() * 0.35F;
         int noble = SkillTrees.rank(hero, Profession.NOBLE, 1);
         if (hits > 0.0F && below35 && noble >= 16 && ready(b, "consul_emergency", 75)) {
            int hp = SkillTrees.step(noble, 16, 5);
            if (effect(b, MobEffects.ABSORPTION, 1200, 1)) {
               b.setAbsorptionAmount(Math.max((float)hp, b.getAbsorptionAmount() - 8.0F + hp));
            }

            if (noble == 35) {
               effect(b, MobEffects.RESISTANCE, 120, 1);
            }
         }

         if (hits > 0.0F && b.getHealth() < b.getMaxHealth() * 0.25F && SkillTrees.rank(hero, Profession.SMITH, 2) == 35 && ready(b, "smith_resistance", 180)) {
            effect(b, MobEffects.RESISTANCE, 100, 4);
         }

         if (hits > 0.0F && merchant >= 26) {
            infest(b, b, merchant);
         }

         if (enemy != null) {
            state(b).lastOpponent.put(b.getUUID(), new CombatPassives.LastHit(enemy, System.currentTimeMillis() + RpConfig.get().combatTagMillis()));
            if (merchant >= 31) {
               assignThreat(b, enemy);
            }

            boolean below60 = b.getHealth() < threshold && b.getHealth() + hits >= threshold;
            if (below60 && merchant >= 16 && ready(b, "merchant_speed", 30)) {
               effect(b, MobEffects.SPEED, SkillTrees.step(merchant, 16, 5) * 20, 0);
            }
         }
      }
   }

   private static void hammerHeal(ServerPlayer attacker, int hammer, boolean pvp, float hits) {
      float healing = hits * SkillTrees.step(hammer, 26, 5) * (pvp ? 0.02F : 0.05F);
      attacker.heal(pvp ? Math.min(2.0F, healing) : healing);
   }

   public static void lethalHammerHit(LivingEntity target, DamageSource source, float previousHealth) {
      if (source.getEntity() instanceof ServerPlayer player
         && source.is(DamageTypes.PLAYER_ATTACK)
         && charged(player, target)
         && Equipment.isHammer(player.getMainHandItem())) {
         ServerPlayer opponent = defender(target);
         boolean pvp = opponent != null && hostile(player, opponent);
         if (opponent == null || pvp) {
            hammerHeal(player, SkillTrees.rank(RpMod.hero(player), Profession.MINER, 2), pvp, previousHealth);
         }
      }
   }

   private static void tag(ServerPlayer player, ServerPlayer opponent) {
      CombatPassives.State state = state(player);
      long now = System.currentTimeMillis();
      state.tags.put(player.getUUID(), now + RpConfig.get().combatTagMillis());
      state.lastOpponent.put(player.getUUID(), new CombatPassives.LastHit(opponent, now + RpConfig.get().combatTagMillis()));
      Map<Holder<MobEffect>, CombatPassives.Support> buffs = state.support.remove(player.getUUID());
      if (buffs != null) {
         buffs.forEach((type, buff) -> {
            if (player.getEffect(type) == buff.applied) {
               player.removeEffect(type);
               int remaining = buff.shorterDuration - (int)((now - buff.started) / 50L);
               if (remaining > 0) {
                  effect(player, (Holder<MobEffect>)type, remaining, buff.applied.getAmplifier());
               }
            }
         });
      }
   }

   public static void harmfulPotion(ServerPlayer player, LivingEntity target) {
      if (target instanceof ServerPlayer recipient && hostile(player, recipient)) {
         tag(player, recipient);
         tag(recipient, player);
      }
   }

   public static void loaded(Entity entity, ServerLevel world) {
      if (entity instanceof Mob mob && summoned(mob)) {
         RpData data = RpMod.data(world.getServer());
         if (data != null) {
            UUID owner = data.merchantSummons.get(mob.getUUID());
            if (owner == null) {
               mob.discard();
            } else {
               mob.setPersistenceRequired();
               if (mob instanceof Vex vex) {
                  armVex(vex);
               }

               if (mob.entityTags().contains("personage_ravager") && data.ravagerSummons.add(mob.getUUID())) {
                  data.mark("ravager slot migration");
               }

               WORLDS.computeIfAbsent(world.getServer(), ignored -> new CombatPassives.State())
                  .summons
                  .putIfAbsent(mob.getUUID(), new CombatPassives.Summon(owner, mob, null));
            }
         }
      }
   }

   public static void unloaded(Entity entity, ServerLevel world) {
      RpData data = RpMod.data(world.getServer());
      RemovalReason reason = entity.getRemovalReason();
      if (reason != null && reason.shouldDestroy() && data != null && data.cartographerHorses.containsKey(entity.getUUID())) {
         removeSummon(world, entity.getUUID());
      }

      if (summoned(entity)) {
         CombatPassives.State state = WORLDS.get(world.getServer());
         if (state != null) {
            state.summons.remove(entity.getUUID());
         }

         if (reason != null && reason.shouldDestroy()) {
            removeSummon(world, entity.getUUID());
         }
      }
   }

   public static void summonKilled(LivingEntity entity) {
      if (entity.level() instanceof ServerLevel world) {
         removeSummon(world, entity.getUUID());
      }
   }

   private static void removeSummon(ServerLevel world, UUID mob) {
      RpData data = RpMod.data(world.getServer());
      if (data != null && data.cartographerHorses.remove(mob) != null) {
         data.mark("removed cartographer horse");
      }

      if (data != null && data.merchantSummons.remove(mob) != null) {
         data.ravagerSummons.remove(mob);
         data.oozingSummons.remove(mob);
         data.mark("removed merchant summon");
      }
   }

   public static boolean canSummonTarget(Mob mob, LivingEntity target) {
      if (target != null && !infestedCanAttack(mob, target)) {
         return false;
      } else if (target != null && summoned(mob)) {
         if (mob.level() instanceof ServerLevel world) {
            CombatPassives.State state = WORLDS.get(world.getServer());
            CombatPassives.Summon summon = state == null ? null : state.summons.get(mob.getUUID());
            if (summon != null && summon.target == target && target.isAlive() && target.level() == world) {
               ServerPlayer owner = world.getServer().getPlayerList().getPlayer(summon.owner);
               if (owner == null || !owner.isAlive() || owner.level() != world) {
                  return false;
               } else if (mob instanceof Vex && !inPatrolArea(owner.chunkPosition(), target.chunkPosition())) {
                  return false;
               } else {
                  ServerPlayer opponent = defender(target);
                  return opponent == null || hostile(owner, opponent);
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return true;
      }
   }

   private static boolean inPatrolArea(ChunkPos center, ChunkPos other) {
      return Math.abs(center.x() - other.x()) <= 1 && Math.abs(center.z() - other.z()) <= 1;
   }

   private static void armVex(Vex vex) {
      if (!vex.getMainHandItem().is(Items.IRON_SWORD)) {
         vex.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
      }

      vex.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
   }

   private static void patrol(Vex vex, ServerPlayer owner, int tick, boolean attacking) {
      ChunkPos center = owner.chunkPosition();
      BlockPos bounds = owner.blockPosition();
      if (!bounds.equals(vex.getBoundOrigin())) {
         vex.setBoundOrigin(bounds);
      }

      if (!inPatrolArea(center, vex.chunkPosition())) {
         vex.snapTo(owner.getX(), owner.getY() + 2.0, owner.getZ());
         vex.setDeltaMovement(0.0, 0.0, 0.0);
      }

      if (!attacking && (tick + vex.getId()) % 5 == 0) {
         double angle = tick * 0.065 + vex.getId() * 2.4;
         vex.getMoveControl()
            .setWantedPosition(owner.getX() + Math.cos(angle) * 8.0, owner.getY() + 3.0 + Math.sin(angle * 2.0), owner.getZ() + Math.sin(angle) * 8.0, 0.55);
      }
   }

   private static void assignThreat(ServerPlayer owner, LivingEntity enemy) {
      state(owner)
         .summons
         .replaceAll(
            (id, summon) -> (CombatPassives.Summon)(!summon.owner.equals(owner.getUUID())
                  || summon.mob.level() != enemy.level()
                  || summon.target != null && canSummonTarget(summon.mob, summon.target)
               ? summon
               : new CombatPassives.Summon(summon.owner, summon.mob, enemy))
         );
   }

   static void trackSupport(ServerPlayer player, Holder<MobEffect> effect, int pvpDuration) {
      MobEffectInstance active = player.getEffect(effect);
      if (active != null) {
         state(player)
            .support
            .computeIfAbsent(player.getUUID(), ignored -> new HashMap<>())
            .put(effect, new CombatPassives.Support(active, pvpDuration, System.currentTimeMillis()));
      }
   }

   static boolean support(ServerPlayer target, Holder<MobEffect> type, int full, int pvp, int amplifier) {
      if (tagged(target)) {
         return effect(target, type, pvp, amplifier);
      } else if (!effect(target, type, full, amplifier)) {
         return false;
      } else {
         MobEffectInstance active = target.getEffect(type);
         state(target)
            .support
            .computeIfAbsent(target.getUUID(), ignored -> new HashMap<>())
            .put(type, new CombatPassives.Support(active, pvp, System.currentTimeMillis()));
         return true;
      }
   }

   public static boolean effect(LivingEntity target, Holder<MobEffect> type, int ticks, int amplifier) {
      return target.addEffect(new MobEffectInstance(type, Math.max(1, ticks), amplifier));
   }

   public static boolean ready(ServerPlayer player, String key, int seconds) {
      RpData data = RpMod.data(player);
      Map<String, Long> timers = data.account(player.getUUID()).skillCooldowns;
      long now = System.currentTimeMillis();
      if (timers.getOrDefault(key, 0L) > now) {
         return false;
      } else {
         timers.put(key, now + seconds * 1000L);
         if (key.equals("vex") || key.equals("ravager") || key.equals("consul_emergency")) {
            data.mark("combat skill cooldown");
         }

         return true;
      }
   }

   public static Map<String, Long> timers(ServerPlayer player) {
      RpData data = RpMod.data(player);
      if (data == null) {
         return Map.of();
      } else {
         RpData.Account account = data.account(player.getUUID());
         Map<String, Long> timers = account.skillCooldowns;
         return Map.of(
            "vex",
            timers.getOrDefault("vex", 0L),
            "ravager",
            timers.getOrDefault("ravager", 0L),
            "pvp",
            state(player).tags.getOrDefault(player.getUUID(), 0L),
            "emergency",
            account.emergencyUntil,
            "apple",
            account.appleUntil
         );
      }
   }

   public static boolean forbidRide(Entity vehicle) {
      return vehicle.entityTags().contains("personage_ravager");
   }

   public static boolean summoned(Entity entity) {
      return entity.entityTags().contains("personage_summoned");
   }

   public static InteractionResult specialHorn(ServerPlayer player, ItemStack stack) {
      Horns.Horn horn = Horns.identify(player, stack);
      RpData.Hero hero = RpMod.hero(player);
      if (horn == Horns.Horn.CALL && !hero.has(Profession.BARD) && SkillTrees.rank(hero, Profession.CARTOGRAPHER, 1) == 35) {
         RpData data = RpMod.data(player);
         if (data.cartographerHorses.containsValue(hero.id)) {
            player.sendOverlayMessage(Component.translatable("personage.summon.horse_alive"));
            return InteractionResult.FAIL;
         } else {
            ServerLevel world = player.level();
            Horse horse = new Horse(net.minecraft.world.entity.EntityTypes.HORSE, world);
            horse.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0.0F);
            horse.setTamed(true);
            horse.setOwner(player);
            horse.setPersistenceRequired();
            horse.getAttribute(Attributes.MAX_HEALTH).setBaseValue(16.0);
            horse.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.23719165085388996);
            horse.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(0.72);
            horse.setHealth(16.0F);
            if (!world.addFreshEntity(horse)) {
               return InteractionResult.FAIL;
            } else {
               data.cartographerHorses.put(horse.getUUID(), hero.id);
               data.mark("cartographer horse");
               RpMod.save(RpMod.server(player));
               return InteractionResult.PASS;
            }
         }
      } else {
         String instrument = Horns.hornId(stack, player.level().registryAccess());
         boolean ravager = instrument.equals("merchant_ravager");
         if (!ravager && !instrument.equals("merchant_vex")) {
            return InteractionResult.PASS;
         } else if (!Gameplay.require(player, Profession.MERCHANT, null, 0, true)) {
            return InteractionResult.FAIL;
         } else {
            int mastery = SkillTrees.rank(hero, Profession.MERCHANT, 2);
            int count = ravager ? (mastery == 35 ? 1 : 0) : SkillTrees.step(mastery, 31, 4);
            String ability = ravager ? "ravager" : "vex";
            if (count == 0) {
               player.sendOverlayMessage(Component.translatable("personage.summon.needs_talent",
                  Component.translatable(ravager ? "entity.minecraft.ravager" : "entity.minecraft.vex")));
               return InteractionResult.FAIL;
            } else if (!Gameplay.require(player, Profession.MERCHANT, Profession.Stat.WIT, ravager ? 35 : 25, true)) {
               return InteractionResult.FAIL;
            } else if (hasSummon(player, ravager)) {
               player.sendOverlayMessage(Component.translatable("personage.summon.already_active"));
               return InteractionResult.FAIL;
            } else if (!ready(player, ability, ravager ? 180 : 90)) {
               long until = timers(player).getOrDefault(ability, 0L);
               player.sendSystemMessage(
                  Component.translatable("personage.summon.ready_in", Math.max(1L, (until - System.currentTimeMillis() + 999L) / 1000L)), true
               );
               return InteractionResult.FAIL;
            } else {
               CombatPassives.LastHit threat = state(player).lastOpponent.get(player.getUUID());
               LivingEntity enemy = threat != null
                     && threat.until > System.currentTimeMillis()
                     && threat.target.isAlive()
                     && threat.target.level() == player.level()
                  ? threat.target
                  : null;
               spawn(player, enemy, count, ravager);
               RpMod.sync(player, RpText.EMPTY);
               return InteractionResult.PASS;
            }
         }
      }
   }

   private static boolean hasSummon(ServerPlayer player, boolean ravager) {
      RpData data = RpMod.data(player);
      return data.merchantSummons
         .entrySet()
         .stream()
         .anyMatch(entry -> entry.getValue().equals(player.getUUID()) && data.ravagerSummons.contains(entry.getKey()) == ravager);
   }

   private static void spawn(ServerPlayer player, LivingEntity target, int count, boolean ravager) {
      ServerLevel world = player.level();
      RpData data = RpMod.data(player);
      Map<UUID, CombatPassives.Summon> summons = state(player).summons;
      int spawned = 0;

      for (int i = 0; i < count; i++) {
         Mob mob = (Mob)(ravager ? new Ravager(net.minecraft.world.entity.EntityTypes.RAVAGER, world) : new Vex(net.minecraft.world.entity.EntityTypes.VEX, world));
         mob.addTag("personage_summoned");
         if (ravager) {
            mob.addTag("personage_ravager");
         }

         mob.setPersistenceRequired();
         if (mob instanceof Vex vex) {
            armVex(vex);
         }

         mob.snapTo(
            player.getX() + Math.cos(i * 1.57) * 2.0, player.getY() + (ravager ? 0 : 1), player.getZ() + Math.sin(i * 1.57) * 2.0, player.getYRot(), 0.0F
         );
         data.merchantSummons.put(mob.getUUID(), player.getUUID());
         if (ravager) {
            data.ravagerSummons.add(mob.getUUID());
         }

         summons.put(mob.getUUID(), new CombatPassives.Summon(player.getUUID(), mob, target));
         if (world.addFreshEntity(mob)) {
            mob.setTarget(target);
            int oozing = SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.MERCHANT, 2), 21, 5);
            long occupied = data.oozingSummons.stream().filter(id -> player.getUUID().equals(data.merchantSummons.get(id))).count();
            if (occupied < oozing && mob.addEffect(new MobEffectInstance(MobEffects.OOZING, -1, 0))) {
               data.oozingSummons.add(mob.getUUID());
            }

            spawned++;
         } else {
            data.merchantSummons.remove(mob.getUUID());
            data.ravagerSummons.remove(mob.getUUID());
            summons.remove(mob.getUUID());
         }
      }

      if (spawned > 0) {
         data.mark("merchant summons");
         RpMod.save(RpMod.server(player));
         player.sendOverlayMessage(ravager ? Component.translatable("personage.summon.ravager_done") : Component.translatable("personage.summon.vex_done", spawned));
      }
   }

   public static void tick(MinecraftServer server) {
      CombatPassives.State state = WORLDS.get(server);
      if (state != null) {
         long now = System.currentTimeMillis();
         if (server.getTickCount() % 100 == 0) {
            state.infestedUntil.values().removeIf(until -> until <= now);
         }

         for (CombatPassives.Summon summon : List.copyOf(state.summons.values())) {
            if (summon.mob.isAlive()) {
               LivingEntity target = summon.target != null && canSummonTarget(summon.mob, summon.target) ? summon.target : null;
               if (summon.mob.getTarget() != target) {
                  summon.mob.setTarget(target);
               }

               if (summon.mob instanceof Ravager && target == null) {
                  ServerPlayer owner = server.getPlayerList().getPlayer(summon.owner);
                  if (owner != null && owner.level() == summon.mob.level() && summon.mob.distanceToSqr(owner) > 36.0) {
                     summon.mob.getNavigation().moveTo(owner, 1.05);
                  }
               }

               if (summon.mob instanceof Vex vex) {
                  ServerPlayer owner = server.getPlayerList().getPlayer(summon.owner);
                  if (owner != null && owner.isAlive() && owner.level() == vex.level()) {
                     patrol(vex, owner, server.getTickCount(), target != null);
                  }
               }
            }
         }

         if (server.getTickCount() % 100 == 0) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
               RpMod.data(p).account(p.getUUID()).skillCooldowns.values().removeIf(until -> until <= now);
            }
         }
      }
   }

   public static void disconnected(MinecraftServer server, UUID id) {
      CombatPassives.State state = WORLDS.get(server);
      if (state != null) {
         state.strikes.remove(id);
         state.lastOpponent.remove(id);
         state.support.remove(id);
         state.hammerCrits.remove(id);
         state.warriorCrits.remove(id);
      }
   }

   private record LastHit(LivingEntity target, long until) {
   }

   private static final class State {
      final Map<UUID, Integer> hammerCrits = new HashMap<>();
      final Map<UUID, Integer> warriorCrits = new HashMap<>();
      final Map<UUID, Long> infestedUntil = new HashMap<>();
      final Map<UUID, Long> tags = new HashMap<>();
      final Map<UUID, CombatPassives.Strike> strikes = new HashMap<>();
      final Map<UUID, CombatPassives.LastHit> lastOpponent = new HashMap<>();
      final Map<UUID, CombatPassives.Summon> summons = new HashMap<>();
      final Map<UUID, Map<Holder<MobEffect>, CombatPassives.Support>> support = new HashMap<>();
   }

   private record Strike(Entity target, int tick, float progress) {
   }

   private record Summon(UUID owner, Mob mob, LivingEntity target) {
   }

   private record Support(MobEffectInstance applied, int shorterDuration, long started) {
   }
}
