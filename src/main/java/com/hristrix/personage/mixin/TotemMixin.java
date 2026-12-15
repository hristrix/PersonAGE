package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Gameplay;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class TotemMixin {
   @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
   private void personage$totem(DamageSource source, CallbackInfoReturnable<Boolean> result) {
      if ((Object)this instanceof ServerPlayer player
         && (
            player.getItemInHand(InteractionHand.MAIN_HAND).is(Items.TOTEM_OF_UNDYING)
               || player.getItemInHand(InteractionHand.OFF_HAND).is(Items.TOTEM_OF_UNDYING)
         )
         && !Gameplay.canUseTotem(player)) {
         result.setReturnValue(false);
      }
   }

   @Inject(method = "checkTotemDeathProtection", at = @At("RETURN"))
   private void personage$startCooldown(DamageSource source, CallbackInfoReturnable<Boolean> result) {
      if (result.getReturnValueZ() && (Object)this instanceof ServerPlayer player) {
         Gameplay.startConsumableCooldown(player, new ItemStack(Items.TOTEM_OF_UNDYING));
      }
   }
}
