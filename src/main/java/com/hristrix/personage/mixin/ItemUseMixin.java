package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.gameplay.Gameplay;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
abstract class ItemUseMixin {
   @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
   private void personage$blockUse(UseOnContext context, CallbackInfoReturnable<InteractionResult> callback) {
      if (context.getPlayer() instanceof ServerPlayer player
         && !Gameplay.canUseOnBlock(player, (ItemStack)(Object)this, context.getLevel().getBlockState(context.getClickedPos()))) {
         callback.setReturnValue(Gameplay.refuseInteraction(player));
      }
   }

   @WrapMethod(method = "finishUsingItem")
   private ItemStack personage$finish(Level world, LivingEntity user, Operation<ItemStack> original) {
      ItemStack stack = (ItemStack)(Object)this;
      if (user instanceof ServerPlayer player) {
         if (!Gameplay.canRelease(player, stack)) {
            Gameplay.refuseInteraction(player);
            return stack;
         } else {
            ItemStack apple = !stack.is(Items.GOLDEN_APPLE) && !stack.is(Items.ENCHANTED_GOLDEN_APPLE) ? ItemStack.EMPTY : stack.copyWithCount(1);
            ItemStack bottle = stack.is(Items.OMINOUS_BOTTLE) ? stack.copyWithCount(1) : ItemStack.EMPTY;
            ItemStack result = (ItemStack)original.call(new Object[]{world, user});
            if (!bottle.isEmpty()) {
               StatPassives.raidOmen(player, bottle);
            }

            if (!apple.isEmpty()) {
               Gameplay.startConsumableCooldown(player, apple);
            }

            return result;
         }
      } else {
         return (ItemStack)original.call(new Object[]{world, user});
      }
   }

   @Inject(method = "releaseUsing", at = @At("HEAD"), cancellable = true)
   private void personage$release(Level world, LivingEntity user, int time, CallbackInfo callback) {
      if (user instanceof ServerPlayer player && !Gameplay.canRelease(player, (ItemStack)(Object)this)) {
         Gameplay.refuseInteraction(player);
         callback.cancel();
      }
   }
}
