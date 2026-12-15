package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class MiningSpeedMixin {
   @Inject(method = "getDestroySpeed", at = @At("RETURN"), cancellable = true)
   private void rp$speed(BlockState block, CallbackInfoReturnable<Float> result) {
      Player player = (Player)(Object)this;
      if (player instanceof ServerPlayer || player.isLocalPlayer()) {
         result.setReturnValue(StatPassives.miningSpeed(player, block, (Float)result.getReturnValue()));
      }
   }

   @ModifyVariable(method = "onEnchantmentPerformed", at = @At("HEAD"), argsOnly = true)
   private int rp$enchantingCost(int cost) {
      return (Object)this instanceof ServerPlayer player ? StatPassives.enchantCost(player, cost) : cost;
   }
}
