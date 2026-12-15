package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.EnchantedCountIncreaseFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantedCountIncreaseFunction.class)
abstract class FarmLootMixin {
   @WrapOperation(
      method = "run",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getEnchantmentLevel(Lnet/minecraft/core/Holder;Lnet/minecraft/world/entity/LivingEntity;)I"
      )
   )
   private int rp$looting(Holder<Enchantment> enchant, LivingEntity attacker, Operation<Integer> original, @Local(argsOnly = true) LootContext context) {
      int base = (Integer)original.call(new Object[]{enchant, attacker});
      return enchant.is(Enchantments.LOOTING)
            && attacker instanceof ServerPlayer player
            && context.getOptional(LootContextParams.THIS_ENTITY) instanceof Animal
         ? Math.max(base, StatPassives.looting(player))
         : base;
   }
}
