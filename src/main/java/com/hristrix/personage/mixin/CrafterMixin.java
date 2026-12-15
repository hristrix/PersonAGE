package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Automation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CrafterBlock.class)
abstract class CrafterMixin {
   @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
   private void personage$permission(BlockState state, ServerLevel world, BlockPos pos, CallbackInfo callback) {
      if (!Automation.craft(world, pos)) {
         callback.cancel();
      }
   }
}
