package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Menus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ResultSlot.class)
abstract class CraftingResultMixin {
   @Shadow
   @Final
   private Player player;
   @Shadow
   private int removeCount;

   @Inject(method = "checkTakeAchievements(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"))
   private void personage$reward(ItemStack stack, CallbackInfo callback) {
      if (this.removeCount > 0 && this.player instanceof ServerPlayer server) {
         Menus.crafted(server, stack);
      }
   }
}
