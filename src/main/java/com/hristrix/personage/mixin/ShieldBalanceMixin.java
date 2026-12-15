package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Gameplay;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class ShieldBalanceMixin {
   @Inject(method = "startUsingItem", at = @At("HEAD"), cancellable = true)
   private void personage$startShield(InteractionHand hand, CallbackInfo callback) {
      if ((Object)this instanceof Player player
         && player.getItemInHand(hand).is(Items.SHIELD)
         && (!Gameplay.offhandAvailable(player, hand, true) || !Gameplay.canEquip(player, player.getItemInHand(hand), true))) {
         callback.cancel();
      }
   }

   @Inject(method = "getItemBlockingWith", at = @At("RETURN"), cancellable = true)
   private void personage$blockingShield(CallbackInfoReturnable<ItemStack> result) {
      ItemStack stack = (ItemStack)result.getReturnValue();
      if (stack != null
         && stack.is(Items.SHIELD)
         && (Object)this instanceof Player player
         && (!Gameplay.offhandAvailable(player, player.getUsedItemHand(), false) || !Gameplay.canEquip(player, stack, false))) {
         result.setReturnValue(null);
      }
   }

   @Inject(method = "applyItemBlocking", at = @At("RETURN"), cancellable = true)
   private void personage$partialShield(ServerLevel world, DamageSource source, float damage, CallbackInfoReturnable<Float> result) {
      if ((Object)this instanceof ServerPlayer player && player.getUseItem().is(Items.SHIELD)) {
         result.setReturnValue(result.getReturnValueF() * 0.7F);
      }
   }

   @Inject(method = "getSecondsToDisableBlocking", at = @At("RETURN"), cancellable = true)
   private void personage$axeDisable(CallbackInfoReturnable<Float> result) {
      if ((Object)this instanceof ServerPlayer player && player.getMainHandItem().is(ItemTags.AXES)) {
         result.setReturnValue(3.0F);
      }
   }
}
