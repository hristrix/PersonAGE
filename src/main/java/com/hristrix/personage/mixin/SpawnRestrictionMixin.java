package com.hristrix.personage.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SpawnPlacements.class)
abstract class SpawnRestrictionMixin {
   @Inject(method = "checkSpawnRules", at = @At("HEAD"), cancellable = true)
   private static <T extends Entity> void personage$natural(
      EntityType<T> type, ServerLevelAccessor world, EntitySpawnReason reason, BlockPos pos, RandomSource random, CallbackInfoReturnable<Boolean> result
   ) {
      if (type.getCategory() == MobCategory.MONSTER
         && pos.getY() > 0
         && (reason == EntitySpawnReason.NATURAL || reason == EntitySpawnReason.CHUNK_GENERATION)
         && world.getLevel().dimension().equals(Level.OVERWORLD)) {
         result.setReturnValue(false);
      }
   }
}
