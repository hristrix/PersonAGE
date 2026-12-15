package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(CrossbowItem.class)
abstract class RangedTreeMixin {
   @WrapOperation(
      method = "Lnet/minecraft/world/item/CrossbowItem;tryLoadProjectiles(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;)Z",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/item/CrossbowItem;draw(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)Ljava/util/List;"
      )
   )
   private static List<ItemStack> rp$multishot(ItemStack weapon, ItemStack ammo, LivingEntity entity, Operation<List<ItemStack>> original) {
      if (entity instanceof ServerPlayer player && StatPassives.warriorMultishot(player)) {
         weapon = StatPassives.combatEnchant(player, weapon, Enchantments.MULTISHOT, 1);
      }

      return (List<ItemStack>)original.call(new Object[]{weapon, ammo, entity});
   }
}
