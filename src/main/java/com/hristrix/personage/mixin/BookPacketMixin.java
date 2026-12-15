package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Gameplay;
import com.hristrix.personage.gameplay.XpActions;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class BookPacketMixin {
   @Shadow
   public ServerPlayer player;

   @Inject(method = "updateBookContents", at = @At("HEAD"), cancellable = true)
   private void personage$write(List<FilteredText> pages, int slot, CallbackInfo callback) {
      if (!Gameplay.noble(this.player, 6, true)) {
         callback.cancel();
      }
   }

   @Inject(method = "signBook", at = @At("HEAD"), cancellable = true)
   private void personage$sign(FilteredText title, List<FilteredText> pages, int slot, CallbackInfo callback) {
      if (!Gameplay.noble(this.player, 10, true)) {
         callback.cancel();
      }
   }

   @Inject(method = "signBook", at = @At("RETURN"))
   private void personage$reward(FilteredText title, List<FilteredText> pages, int slot, CallbackInfo callback) {
      XpActions.book(this.player, this.player.getInventory().getItem(slot));
   }
}
