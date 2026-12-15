package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ProjectileWeaponItem.class)
abstract class PassiveAmmoMixin {
   @Inject(method = "useAmmo", at = @At("HEAD"), cancellable = true)
   private static void rp$infinity(ItemStack weapon, ItemStack ammo, LivingEntity shooter, boolean multishot, CallbackInfoReturnable<ItemStack> result) {
      if (shooter instanceof ServerPlayer player && StatPassives.infiniteArrow(player, weapon, ammo)) {
         result.setReturnValue(ammo.copyWithCount(1));
      }
   }
}
