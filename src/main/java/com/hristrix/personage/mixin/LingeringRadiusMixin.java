package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.PotionPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownLingeringPotion;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ThrownLingeringPotion.class)
abstract class LingeringRadiusMixin {
   @WrapOperation(method = "onHitAsPotion", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/AreaEffectCloud;setRadius(F)V"))
   private void rp$radius(AreaEffectCloud cloud, float radius, Operation<Void> original, ServerLevel world, ItemStack stack) {
      original.call(new Object[]{cloud, (float)(radius * PotionPassives.radius((Entity)(Object)this, stack))});
   }
}
