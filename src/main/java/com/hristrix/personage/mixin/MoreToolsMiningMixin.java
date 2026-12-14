package com.hristrix.personage.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "pw.smto.moretools.item.BaseToolItem", remap = false)
abstract class MoreToolsMiningMixin {
   @Inject(method = "doToolPowerIfAllowed", at = @At("HEAD"), cancellable = true)
   private void personage$skipPowerWhileSneaking(
      BlockState state, BlockPos pos, Direction face, ServerPlayer player, Level world, ItemStack stack, CallbackInfo callback
   ) {
      if (player.isShiftKeyDown()) {
         callback.cancel();
      }
   }
}
