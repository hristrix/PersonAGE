package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.gameplay.Equipment;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ItemStack.class)
abstract class ToolWearMixin {
   @WrapMethod(method = "processDurabilityChange")
   private int rp$wear(int amount, ServerLevel world, ServerPlayer player, Operation<Integer> original) {
      int damage = (Integer)original.call(new Object[]{amount, world, player});
      return player != null && damage > 0 && Equipment.isTool((ItemStack)(Object)this) && StatPassives.saveWear(player, (ItemStack)(Object)this) ? damage - 1 : damage;
   }
}
