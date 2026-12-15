package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.PotionPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Arrow.class)
abstract class ArrowPassivesMixin {
   @WrapOperation(
      method = "lambda$doPostHurtEffects$0",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"
      )
   )
   private static boolean rp$duration(LivingEntity target, MobEffectInstance effect, Entity owner, Operation<Boolean> original) {
      return PotionPassives.instantArrow(owner, target, effect)
         ? true
         : (Boolean)original.call(new Object[]{target, PotionPassives.duration(owner, target, effect, true), owner});
   }
}
