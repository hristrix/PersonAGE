package com.hristrix.personage.mixin;

import com.hristrix.personage.client.RpRenderHeight;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
abstract class PlayerStateMixin implements RpRenderHeight {
   @Unique
   private float personage$height = 1.0F;

   @Override
   public float personage$height() {
      return this.personage$height;
   }

   @Override
   public void personage$height(float value) {
      this.personage$height = value;
   }
}
