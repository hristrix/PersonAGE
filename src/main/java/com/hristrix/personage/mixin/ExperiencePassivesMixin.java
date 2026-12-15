package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ServerPlayerGameMode.class)
abstract class ExperiencePassivesMixin {
   @Shadow
   @Final
   protected ServerPlayer player;

   @WrapMethod(method = "destroyBlock")
   private boolean rp$miner(BlockPos pos, Operation<Boolean> original) {
      boolean var3;
      try {
         StatPassives.beginMiningXp(this.player, pos);
         var3 = (Boolean)original.call(new Object[]{pos});
      } finally {
         StatPassives.endMiningXp();
      }

      return var3;
   }
}
