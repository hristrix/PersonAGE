package com.hristrix.personage.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.EndPortalBlock;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({NetherPortalBlock.class, EndPortalBlock.class})
abstract class PortalMixin {
   @Inject(method = "getPortalDestination", at = @At("HEAD"), cancellable = true)
   private void personage$disable(ServerLevel world, Entity entity, BlockPos pos, CallbackInfoReturnable<TeleportTransition> result) {
      result.setReturnValue(null);
   }
}
