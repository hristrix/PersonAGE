package com.hristrix.personage.mixin;

import com.hristrix.personage.client.RpClient;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Hud.class)
abstract class HornHudMixin {
   @Inject(method = "extractSlot", at = @At("TAIL"))
   private void rp$timer(GuiGraphicsExtractor context, int x, int y, DeltaTracker tick, Player player, ItemStack stack, int seed, CallbackInfo callback) {
      long left = RpClient.hornSeconds(stack);
      if (left > 0L) {
         context.text(Minecraft.getInstance().font, Long.toString(left), x, y + 8, -8841);
      }
   }
}
