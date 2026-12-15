package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.CombatPassives;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class SummonMountMixin {
   @Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z", at = @At("HEAD"), cancellable = true)
   private void rp$denyPassenger(Entity vehicle, boolean force, boolean event, CallbackInfoReturnable<Boolean> result) {
      if (CombatPassives.forbidRide(vehicle)) {
         result.setReturnValue(false);
      }
   }
}
