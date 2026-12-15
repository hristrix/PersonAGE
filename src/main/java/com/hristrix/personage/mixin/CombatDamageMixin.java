package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.CombatPassives;
import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class CombatDamageMixin {
   @ModifyExpressionValue(
      method = "getDamageAfterMagicAbsorb",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getDamageProtection(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)F"
      )
   )
   private float rp$featherFalling(float protection, DamageSource source) {
      return (Object)this instanceof ServerPlayer player && source.is(DamageTypeTags.IS_FALL) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
         ? StatPassives.fallProtection(player, protection)
         : protection;
   }

   @ModifyExpressionValue(
      method = "getDamageAfterMagicAbsorb",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;getDamageProtection(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)F"
      )
   )
   private float rp$fireProtection(float protection, DamageSource source) {
      return (Object)this instanceof ServerPlayer player && source.is(DamageTypeTags.IS_FIRE) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
         ? protection + StatPassives.alchemistFireProtection(player)
         : protection;
   }

   @WrapMethod(method = "hurtServer")
   private boolean rp$damage(ServerLevel world, DamageSource source, float amount, Operation<Boolean> original) {
      LivingEntity target = (LivingEntity)(Object)this;
      float previousHealth = target.getHealth();
      float damage = CombatPassives.damage(target, source, amount);
      if (amount > 0.0F && damage <= 0.0F) {
         return false;
      } else {
         boolean accepted = (Boolean)original.call(new Object[]{world, source, damage});
         if (accepted && previousHealth > 0.0F && !target.isAlive()) {
            CombatPassives.lethalHammerHit(target, source, previousHealth);
         }

         return accepted;
      }
   }

   @Inject(method = "dropExperience", at = @At("HEAD"), cancellable = true)
   private void rp$noSummonXp(ServerLevel world, Entity attacker, CallbackInfo callback) {
      if (CombatPassives.summoned((LivingEntity)(Object)this)) {
         callback.cancel();
      }
   }

   @Inject(method = "shouldDropLoot", at = @At("HEAD"), cancellable = true)
   private void rp$noSummonLoot(ServerLevel world, CallbackInfoReturnable<Boolean> result) {
      if (CombatPassives.summoned((LivingEntity)(Object)this)) {
         result.setReturnValue(false);
      }
   }
}
