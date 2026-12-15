package com.hristrix.personage.mixin;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.network.RpNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class TabNameMixin {
   @Inject(method = "getTabListDisplayName", at = @At("HEAD"), cancellable = true)
   private void personage$tab(CallbackInfoReturnable<Component> result) {
      RpNetwork.Name name = RpMod.displayName((ServerPlayer)(Object)this);
      if (name != null) {
         result.setReturnValue(name.asText());
      }
   }
}
