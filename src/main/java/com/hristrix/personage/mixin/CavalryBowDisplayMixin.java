package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.UseDuration;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(UseDuration.class)
abstract class CavalryBowDisplayMixin {
   @Inject(method = "get", at = @At("RETURN"), cancellable = true)
   private void personage$draw(ItemStack stack, ClientLevel world, ItemOwner context, int seed, CallbackInfoReturnable<Float> result) {
      if (!((UseDuration)(Object)this).remaining() && stack.is(Items.BOW) && context != null && context.asLivingEntity() instanceof Player player) {
         result.setReturnValue(StatPassives.clientBowCharge(player, result.getReturnValueF()));
      }
   }
}
