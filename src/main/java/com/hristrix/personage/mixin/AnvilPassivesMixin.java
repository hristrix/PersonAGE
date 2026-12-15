package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AnvilMenu.class)
abstract class AnvilPassivesMixin {
   @Shadow
   private int repairItemCountCost;

   @WrapOperation(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/inventory/DataSlot;set(I)V"))
   private void personage$cost(DataSlot property, int cost, Operation<Void> original) {
      AnvilMenu menu = (AnvilMenu)(Object)this;
      if (cost > 0 && ((ForgingAccess)menu).rp$player() instanceof ServerPlayer server) {
         ItemStack left = menu.getSlot(0).getItem();
         ItemStack right = menu.getSlot(1).getItem();
         int penalty = (int)Math.min(
            2147483647L,
            (long)((Integer)left.getOrDefault(DataComponents.REPAIR_COST, 0)).intValue()
               + ((Integer)right.getOrDefault(DataComponents.REPAIR_COST, 0)).intValue()
         );
         if (this.repairItemCountCost > 0) {
            cost = StatPassives.repairCost(server, cost, penalty);
         } else if (!EnchantmentHelper.getEnchantmentsForCrafting(right).isEmpty() || right.has(DataComponents.STORED_ENCHANTMENTS)) {
            cost = StatPassives.combineCost(server, cost, penalty);
         }
      }

      original.call(new Object[]{property, cost});
   }

   @Inject(method = "createResult", at = @At("RETURN"))
   private void personage$repair(CallbackInfo callback) {
      AnvilMenu menu = (AnvilMenu)(Object)this;
      if (((ForgingAccess)menu).rp$player() instanceof ServerPlayer server) {
         ItemStack var8 = menu.getSlot(0).getItem();
         ItemStack after = menu.getSlot(2).getItem();
         if (!after.isEmpty() && !var8.isEmpty() && this.repairItemCountCost > 0 && after.getDamageValue() < var8.getDamageValue()) {
            int damage = StatPassives.repairDamage(server, var8, after);
            if (damage != after.getDamageValue()) {
               ItemStack improved = after.copy();
               improved.setDamageValue(damage);
               menu.getSlot(2).setByPlayer(improved);
               menu.broadcastChanges();
            }
         }
      }
   }
}
