package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Gameplay;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Equippable.class)
abstract class EquipActionMixin {
   @Inject(method = "swapWithEquipmentSlot", at = @At("HEAD"), cancellable = true)
   private void personage$checkBeforeSwap(ItemStack stack, Player player, CallbackInfoReturnable<InteractionResult> result) {
      if (!Gameplay.canEquip(player, stack)) {
         result.setReturnValue(InteractionResult.FAIL);
      }
   }
}
