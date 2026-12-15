package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Automation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$PotionSlot")
abstract class PotionSlotMixin {
   @Inject(method = "onTake", at = @At("HEAD"))
   private void personage$collect(Player player, ItemStack stack, CallbackInfo callback) {
      if (player instanceof ServerPlayer server) {
         Automation.takeBrew(server, stack);
      }
   }
}
