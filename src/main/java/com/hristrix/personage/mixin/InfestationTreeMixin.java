package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.CombatPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.effect.InfestedMobEffect")
abstract class InfestationTreeMixin {
   @WrapOperation(
      method = "spawnSilverfish",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z")
   )
   private boolean rp$owner(ServerLevel world, Entity fish, Operation<Boolean> original, ServerLevel sameWorld, LivingEntity host) {
      CombatPassives.associateSilverfish(fish, host);
      return (Boolean)original.call(new Object[]{world, fish});
   }
}
