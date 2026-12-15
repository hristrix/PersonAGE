package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.PotionPassives;
import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class CharacterPassivesMixin {
   @WrapMethod(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z")
   private boolean rp$resist(MobEffectInstance effect, Entity source, Operation<Boolean> original) {
      return (Boolean)original.call(new Object[]{PotionPassives.resist((LivingEntity)(Object)this, effect), source});
   }

   @Inject(method = "tick", at = @At("HEAD"))
   private void rp$rootTick(CallbackInfo callback) {
      StatPassives.updateRoot((LivingEntity)(Object)this);
   }

   @Inject(method = "jumpFromGround", at = @At("HEAD"), cancellable = true)
   private void rp$rootJump(CallbackInfo callback) {
      if (StatPassives.rooted((LivingEntity)(Object)this)) {
         callback.cancel();
      }
   }
}
