package com.hristrix.personage.mixin;

import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MerchantOffer.class)
interface TradeOfferAccess {
   @Accessor("uses")
   void rp$uses(int var1);
}
