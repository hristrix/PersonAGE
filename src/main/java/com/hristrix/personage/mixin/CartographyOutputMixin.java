package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.world.inventory.CartographyTableMenu$5")
abstract class CartographyOutputMixin {
   @WrapOperation(
      method = "onTake",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/Slot;remove(I)Lnet/minecraft/world/item/ItemStack;", ordinal = 1)
   )
   private ItemStack personage$copy(Slot slot, int count, Operation<ItemStack> original, Player player, ItemStack result) {
      ItemStack consumed = (ItemStack)original.call(new Object[]{slot, count});
      if (consumed.is(Items.MAP) && player instanceof ServerPlayer server && StatPassives.saveBlankMap(server)) {
         server.handleExtraItemsCreatedOnUse(consumed.copy());
         server.sendOverlayMessage(Component.translatable("personage.map.blank_kept"));
      }

      return consumed;
   }
}
