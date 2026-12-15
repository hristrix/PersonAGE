package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.XpActions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.TargetBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TargetBlock.class)
abstract class TargetActivityMixin {
   @Inject(method = "onProjectileHit", at = @At("RETURN"))
   private void personage$target(Level world, BlockState block, BlockHitResult hit, Projectile projectile, CallbackInfo callback) {
      if (projectile.getOwner() instanceof ServerPlayer player) {
         XpActions.target(player, hit.getBlockPos(), projectile);
      }
   }
}
