package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.gameplay.Gameplay;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(MerchantResultSlot.class)
abstract class TradeRewardMixin {
   @WrapOperation(method = "onTake", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/trading/Merchant;notifyTrade(Lnet/minecraft/world/item/trading/MerchantOffer;)V"))
   private void personage$trade(Merchant merchant, MerchantOffer offer, Operation<Void> original, Player player, ItemStack output) {
      ItemStack first = offer.getCostA();
      ItemStack second = offer.getCostB();
      int paid = (first.is(Items.EMERALD) ? first.getCount() : 0) + (second.is(Items.EMERALD) ? second.getCount() : 0);
      int before = offer.getUses();
      original.call(new Object[]{merchant, offer});
      if (player instanceof ServerPlayer server) {
         if (offer.getUses() > before && StatPassives.saveTradeUse(server)) {
            ((TradeOfferAccess)offer).rp$uses(before);
         }

         Gameplay.traded(server, offer, paid, merchant);
      }
   }
}
