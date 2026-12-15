package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Gameplay;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.inventory.ArmorSlot")
abstract class ArmorSlotMixin {
   @Shadow
   @Final
   private LivingEntity owner;

   @Inject(method = "mayPlace", at = @At("RETURN"), cancellable = true)
   private void personage$checkBeforeInsert(ItemStack stack, CallbackInfoReturnable<Boolean> result) {
      if (result.getReturnValueZ() && this.owner instanceof Player player && !Gameplay.canEquip(player, stack)) {
         result.setReturnValue(false);
      }
   }
}
