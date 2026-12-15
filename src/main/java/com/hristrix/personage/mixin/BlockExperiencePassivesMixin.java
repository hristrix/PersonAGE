package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Block.class)
abstract class BlockExperiencePassivesMixin {
   @WrapOperation(
      method = "popExperience",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"
      )
   )
   private void rp$oreXp(ServerLevel world, Vec3 pos, int amount, Operation<Void> original) {
      original.call(new Object[]{world, pos, StatPassives.oreXp(amount)});
   }
}
