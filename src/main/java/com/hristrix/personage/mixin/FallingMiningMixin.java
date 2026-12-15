package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Gameplay;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FallingBlockEntity.class)
abstract class FallingMiningMixin {
   private static final String RP_PLACED = "personage_placed_mining_block";

   @WrapMethod(method = "fall")
   private static FallingBlockEntity rp$rememberOrigin(Level world, BlockPos pos, BlockState block, Operation<FallingBlockEntity> original) {
      FallingBlockEntity falling = (FallingBlockEntity)original.call(new Object[]{world, pos, block});
      if (world instanceof ServerLevel server && Gameplay.clearMiningPlacement(server, pos)) {
         falling.addTag("personage_placed_mining_block");
      }

      return falling;
   }

   @WrapOperation(
      method = "tick",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlockAndUpdate(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)Z")
   )
   private boolean rp$restoreOrigin(Level world, BlockPos pos, BlockState block, Operation<Boolean> original) {
      boolean placed = (Boolean)original.call(new Object[]{world, pos, block});
      if (placed && world instanceof ServerLevel server) {
         if (((FallingBlockEntity)(Object)this).entityTags().contains("personage_placed_mining_block")) {
            Gameplay.changedMiningBlock(server, pos, block);
         } else {
            Gameplay.clearMiningPlacement(server, pos);
         }
      }

      return placed;
   }
}
