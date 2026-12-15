package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.CombatPassives;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class SummonLifecycleMixin {
   @Inject(method = "checkDespawn", at = @At("HEAD"), cancellable = true)
   private void personage$keepSummon(CallbackInfo callback) {
      if (CombatPassives.summoned((Mob)(Object)this)) {
         callback.cancel();
      }
   }

   @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
   private void personage$limitTarget(LivingEntity target, CallbackInfo callback) {
      if (!CombatPassives.canSummonTarget((Mob)(Object)this, target)) {
         callback.cancel();
      }
   }
}
