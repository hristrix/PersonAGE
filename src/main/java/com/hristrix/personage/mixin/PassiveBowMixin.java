package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BowItem.class)
abstract class PassiveBowMixin {
   @Inject(method = "shootProjectile", at = @At("HEAD"))
   private void rp$pickup(
      LivingEntity shooter, Projectile projectile, int index, float speed, float spread, float yaw, LivingEntity target, CallbackInfo callback
   ) {
      if (shooter instanceof ServerPlayer player
         && projectile instanceof AbstractArrow arrow
         && StatPassives.infiniteArrow(player, new ItemStack(Items.BOW), arrow.getPickupItemStackOrigin())) {
         arrow.pickup = Pickup.CREATIVE_ONLY;
      }
   }

   @WrapOperation(method = "releaseUsing", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BowItem;getPowerForTime(I)F"))
   private float rp$mountedCharge(int ticks, Operation<Float> original, ItemStack stack, Level world, LivingEntity shooter, int remaining) {
      return (Float)original.call(new Object[]{shooter instanceof ServerPlayer player ? StatPassives.bowCharge(player, ticks) : ticks});
   }
}
