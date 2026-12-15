package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Gameplay;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TridentItem.class)
abstract class RiptideTreeMixin {
   @Inject(method = "releaseUsing", at = @At("HEAD"), cancellable = true)
   private void rp$check(ItemStack stack, Level world, LivingEntity entity, int ticks, CallbackInfoReturnable<Boolean> result) {
      if (entity instanceof ServerPlayer server && !Gameplay.canRelease(server, stack)) {
         result.setReturnValue(false);
      }
   }
}
