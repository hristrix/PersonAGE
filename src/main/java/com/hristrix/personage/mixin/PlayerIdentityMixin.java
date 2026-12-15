package com.hristrix.personage.mixin;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.network.RpNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerIdentityMixin {
   @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
   private void personage$name(CallbackInfoReturnable<Component> result) {
      Player player = (Player)(Object)this;
      RpNetwork.Name name = player instanceof ServerPlayer server ? RpMod.displayName(server) : RpNetwork.clientName(player.getUUID());
      if (name != null) {
         result.setReturnValue(name.asText());
      }
   }
}
