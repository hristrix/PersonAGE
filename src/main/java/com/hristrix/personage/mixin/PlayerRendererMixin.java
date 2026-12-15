package com.hristrix.personage.mixin;

import com.hristrix.personage.client.RpRenderHeight;
import com.hristrix.personage.network.RpNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AvatarRenderer.class)
abstract class PlayerRendererMixin {
   @Inject(
      method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
      at = @At("TAIL")
   )
   private void personage$setHeight(Avatar player, AvatarRenderState state, float delta, CallbackInfo callback) {
      RpNetwork.Name rp = RpNetwork.clientName(player.getUUID());
      float ratio = rp == null ? 1.0F : rp.height() / 180.0F;
      ((RpRenderHeight)state).personage$height(ratio);
      if (state.nameTagAttachment != null) {
         state.nameTagAttachment = state.nameTagAttachment.multiply(1.0, ratio, 1.0);
      }
   }

   @Inject(method = "scale(Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V", at = @At("TAIL"))
   private void personage$scale(AvatarRenderState state, PoseStack matrices, CallbackInfo callback) {
      matrices.scale(1.0F, ((RpRenderHeight)state).personage$height(), 1.0F);
   }
}
