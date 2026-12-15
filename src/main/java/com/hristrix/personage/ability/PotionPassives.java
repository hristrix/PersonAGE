package com.hristrix.personage.ability;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.Gameplay;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.ItemStack;

public final class PotionPassives {
   private PotionPassives() {
   }

   public static MobEffectInstance duration(Entity source, LivingEntity target, MobEffectInstance effect, boolean arrow) {
      ServerPlayer player = CombatPassives.playerBehind(source);
      if (player != null && !effect.isInfiniteDuration()) {
         RpData.Hero hero = RpMod.hero(player);
         Holder<MobEffect> type = effect.getEffect();
         if (arrow && SkillTrees.rank(hero, Profession.CARTOGRAPHER, 2) == 35) {
            return copy(effect, scale(effect.getDuration(), hostile(player, target) ? 0.15 : 0.3));
         } else {
            int medicine = SkillTrees.rank(hero, Profession.ALCHEMIST, 2);
            if (type.equals(MobEffects.REGENERATION) && target instanceof ServerPlayer recipient && CombatPassives.ally(player, recipient)) {
               boolean pvp = CombatPassives.tagged(recipient);
               double modifier = SkillTrees.step(medicine, 21, 5) * (pvp ? 0.03 : 0.06);
               return copy(effect, scale(effect.getDuration(), modifier));
            } else {
               int enchanter = SkillTrees.rank(hero, Profession.ENCHANTER, 2);
               if (type.equals(MobEffects.POISON) && !(target instanceof ServerPlayer recipient && !CombatPassives.hostile(player, recipient))) {
                  boolean pvp = hostile(player, target);
                  double modifier = SkillTrees.step(enchanter, 21, 5) * (pvp ? 0.03 : 0.06);
                  int duration = scale(effect.getDuration(), modifier);
                  return copy(effect, duration);
               } else {
                  return effect;
               }
            }
         }
      } else {
         return effect;
      }
   }

   public static void trackRegeneration(Entity source, LivingEntity target, MobEffectInstance base, MobEffectInstance modified) {
      ServerPlayer player = CombatPassives.playerBehind(source);
      if (player != null
         && base != modified
         && target instanceof ServerPlayer recipient
         && !CombatPassives.tagged(recipient)
         && base.getEffect().equals(MobEffects.REGENERATION)
         && CombatPassives.ally(player, recipient)) {
         int rank = SkillTrees.rank(RpMod.hero(player), Profession.ALCHEMIST, 2);
         CombatPassives.trackSupport(recipient, base.getEffect(), scale(base.getDuration(), SkillTrees.step(rank, 21, 5) * 0.03));
      }
   }

   public static boolean instantArrow(Entity source, LivingEntity target, MobEffectInstance effect) {
      ServerPlayer shooter = CombatPassives.playerBehind(source);
      if (shooter != null
         && SkillTrees.rank(RpMod.hero(shooter), Profession.CARTOGRAPHER, 2) == 35
         && ((MobEffect)effect.getEffect().value()).isInstantaneous()
         && target.level() instanceof ServerLevel world) {
         ((MobEffect)effect.getEffect().value())
            .applyInstantaneousEffect(world, source, shooter, target, effect.getAmplifier(), hostile(shooter, target) ? 1.08 : 1.15);
         return true;
      } else {
         return false;
      }
   }

   public static double instant(Entity source, LivingEntity target, MobEffect effect, double strength) {
      ServerPlayer player = CombatPassives.playerBehind(source);
      if (player == null) {
         return strength;
      } else {
         RpData.Hero hero = RpMod.hero(player);
         if (effect != MobEffects.INSTANT_HEALTH.value()
            || !(target instanceof ServerPlayer recipient && CombatPassives.ally(player, recipient))
               && !target.getType().builtInRegistryHolder().is(EntityTypeTags.INVERTED_HEALING_AND_HARM)) {
            if (effect != MobEffects.INSTANT_DAMAGE.value() || target instanceof ServerPlayer recipientx && !CombatPassives.hostile(player, recipientx)) {
               return strength;
            } else {
               int rank = SkillTrees.rank(hero, Profession.ENCHANTER, 2);
               boolean pvp = hostile(player, target);
               double bonus = doseBonus(rank, pvp);
               return strength * (1.0 + bonus);
            }
         } else {
            int rank = SkillTrees.rank(hero, Profession.ALCHEMIST, 2);
            boolean pvp = target instanceof ServerPlayer recipientx && CombatPassives.tagged(recipientx);
            double bonus = doseBonus(rank, pvp);
            return strength * (1.0 + bonus);
         }
      }
   }

   public static void onPotionImpact(Entity source, LivingEntity target, boolean healing, boolean harmful) {
      ServerPlayer player = CombatPassives.playerBehind(source);
      if (player != null) {
         RpData.Hero hero = RpMod.hero(player);
         if (healing && target instanceof ServerPlayer recipient && CombatPassives.ally(player, recipient)) {
            int speed = SkillTrees.step(SkillTrees.rank(hero, Profession.ALCHEMIST, 2), 26, 5);
            if (speed > 0 && CombatPassives.ready(player, "medic_speed", 20)) {
               CombatPassives.effect(player, MobEffects.SPEED, speed * 20, 0);
            }
         }

         if (harmful && target != player && (!(target instanceof ServerPlayer) || hostile(player, target))) {
            CombatPassives.harmfulPotion(player, target);
            int speed = SkillTrees.step(SkillTrees.rank(hero, Profession.ENCHANTER, 2), 26, 5);
            if (speed > 0 && CombatPassives.ready(player, "hex_speed", 25)) {
               CombatPassives.effect(player, MobEffects.SPEED, speed * 20, 0);
            }
         }
      }
   }

   private static double doseBonus(int rank, boolean pvp) {
      int step = SkillTrees.step(rank, 16, 5);
      return step == 0 ? 0.0 : (pvp ? 0.02 * (step + 1) : 0.05 * step);
   }

   public static boolean canAffect(Entity source, LivingEntity target, MobEffect effect) {
      if (!effect.isBeneficial() && (target instanceof Villager || target instanceof WanderingTrader)) {
         ServerPlayer player = CombatPassives.playerBehind(source);
         return player == null || player.isCreative() || Gameplay.require(player, Profession.MERCHANT, null, 0, false);
      } else {
         return true;
      }
   }

   public static double radius(Entity source, ItemStack stack) {
      ServerPlayer player = CombatPassives.playerBehind(source);
      if (player == null) {
         return 1.0;
      } else {
         RpData.Hero hero = RpMod.hero(player);
         return (SkillTrees.rank(hero, Profession.ALCHEMIST, 2) != 35 || !StatPassives.potionPolarity(stack, true))
               && (SkillTrees.rank(hero, Profession.ENCHANTER, 2) != 35 || !StatPassives.potionPolarity(stack, false))
            ? 1.0
            : 1.33;
      }
   }

   public static MobEffectInstance resist(LivingEntity target, MobEffectInstance effect) {
      if (target instanceof ServerPlayer player
         && !effect.isInfiniteDuration()
         && ((MobEffect)effect.getEffect().value()).getCategory() == MobEffectCategory.HARMFUL) {
         int reduction = 5 * SkillTrees.step(SkillTrees.rank(RpMod.hero(player), Profession.CARTOGRAPHER, 2), 21, 5);
         return copy(effect, Math.max(1, effect.getDuration() * (100 - reduction) / 100));
      } else {
         return effect;
      }
   }

   private static boolean hostile(ServerPlayer player, LivingEntity target) {
      return target instanceof ServerPlayer recipient && CombatPassives.hostile(player, recipient);
   }

   private static int scale(int duration, double bonus) {
      return (int)Math.round(duration * (1.0 + bonus));
   }

   private static MobEffectInstance copy(MobEffectInstance i, int duration) {
      return duration == i.getDuration() ? i : new MobEffectInstance(i.getEffect(), duration, i.getAmplifier(), i.isAmbient(), i.isVisible(), i.showIcon());
   }
}
