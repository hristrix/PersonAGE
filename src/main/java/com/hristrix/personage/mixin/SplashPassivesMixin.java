package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.PotionPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ThrownSplashPotion.class)
abstract class SplashPassivesMixin {
   @ModifyConstant(method = "onHitAsPotion", constant = @Constant(doubleValue = 4.0))
   private double rp$radius(double radius, ServerLevel world, ItemStack stack) {
      return radius * PotionPassives.radius((Entity)(Object)this, stack);
   }

   @ModifyConstant(method = "onHitAsPotion", constant = @Constant(doubleValue = 2.0))
   private double rp$height(double radius, ServerLevel world, ItemStack stack) {
      return radius * PotionPassives.radius((Entity)(Object)this, stack);
   }

   @ModifyConstant(method = "onHitAsPotion", constant = @Constant(doubleValue = 16.0))
   private double rp$range(double square, ServerLevel world, ItemStack stack) {
      double multiplier = PotionPassives.radius((Entity)(Object)this, stack);
      return square * multiplier * multiplier;
   }

   @WrapOperation(
      method = "onHitAsPotion",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"
      )
   )
   private boolean rp$duration(LivingEntity target, MobEffectInstance effect, Entity cause, Operation<Boolean> original) {
      if (!PotionPassives.canAffect((Entity)(Object)this, target, (MobEffect)effect.getEffect().value())) {
         return false;
      } else {
         MobEffectInstance modified = PotionPassives.duration((Entity)(Object)this, target, effect, false);
         Boolean result = (Boolean)original.call(new Object[]{target, modified, cause});
         if (result) {
            PotionPassives.trackRegeneration((Entity)(Object)this, target, effect, modified);
         }

         if (result && !((MobEffect)effect.getEffect().value()).isBeneficial()) {
            PotionPassives.onPotionImpact((Entity)(Object)this, target, false, true);
         }

         return result;
      }
   }

   @WrapOperation(
      method = "onHitAsPotion",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/effect/MobEffect;applyInstantaneousEffect(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;ID)V"
      )
   )
   private void rp$power(
      MobEffect effect, ServerLevel world, Entity source, Entity owner, LivingEntity target, int amplifier, double strength, Operation<Void> original
   ) {
      if (PotionPassives.canAffect(owner, target, effect)) {
         float health = target.getHealth();
         original.call(new Object[]{effect, world, source, owner, target, amplifier, PotionPassives.instant(owner, target, effect, strength)});
         PotionPassives.onPotionImpact(owner, target, target.getHealth() > health, target.getHealth() < health);
      }
   }
}
