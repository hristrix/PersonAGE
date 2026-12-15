package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CraftingMenu.class)
abstract class CraftOutputPassivesMixin {
   @ModifyExpressionValue(
      method = "slotChangedCraftingGrid",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/item/crafting/CraftingRecipe;assemble(Lnet/minecraft/world/item/crafting/RecipeInput;)Lnet/minecraft/world/item/ItemStack;"
      )
   )
   private static ItemStack rp$craft(ItemStack result, AbstractContainerMenu handler, ServerLevel world, Player player) {
      return player instanceof ServerPlayer server ? StatPassives.crafted(server, result) : result;
   }
}
