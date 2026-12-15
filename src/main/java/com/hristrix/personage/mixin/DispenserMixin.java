package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Automation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DispenserBlock.class)
abstract class DispenserMixin {
   @Inject(method = "dispenseFrom", at = @At("HEAD"), cancellable = true)
   private void personage$permission(ServerLevel world, BlockState state, BlockPos pos, CallbackInfo callback) {
      if (!Automation.dispense(world, pos)) {
         callback.cancel();
      }
   }
}
