package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Automation;
import com.hristrix.personage.gameplay.Gameplay;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
abstract class PlacementMixin {
   @Inject(method = "setBlockState", at = @At("RETURN"))
   private void personage$mark(BlockPos pos, BlockState next, int flags, CallbackInfoReturnable<BlockState> result) {
      BlockState previous = (BlockState)result.getReturnValue();
      if (previous != null && previous.getBlock() != next.getBlock() && ((LevelChunk)(Object)this).getLevel() instanceof ServerLevel world) {
         Gameplay.invalidatePlacement(world, pos);
         if (previous.hasBlockEntity()) {
            Automation.forget(world, pos);
         }

         if (previous.is(Blocks.MOVING_PISTON) || next.is(Blocks.OBSIDIAN) && previous.getFluidState().is(FluidTags.LAVA)) {
            Gameplay.changedMiningBlock(world, pos, next);
         }
      }
   }
}
