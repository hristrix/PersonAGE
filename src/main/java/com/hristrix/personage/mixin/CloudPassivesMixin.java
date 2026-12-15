package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.PotionPassives;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AreaEffectCloud.class)
abstract class CloudPassivesMixin {
   @WrapOperation(
      method = "serverTick",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"
      )
   )
   private boolean rp$apply(LivingEntity target, MobEffectInstance base, Entity cloud, Operation<Boolean> original) {
      LivingEntity owner = ((AreaEffectCloud)(Object)this).getOwner();
      if (!PotionPassives.canAffect(owner, target, (MobEffect)base.getEffect().value())) {
         return false;
      } else {
         MobEffectInstance modified = PotionPassives.duration(owner, target, base, false);
         boolean applied = (Boolean)original.call(new Object[]{target, modified, cloud});
         if (applied) {
            PotionPassives.trackRegeneration(owner, target, base, modified);
            if (!((MobEffect)base.getEffect().value()).isBeneficial()) {
               PotionPassives.onPotionImpact(owner, target, false, true);
            }
         }

         return applied;
      }
   }

   @WrapOperation(
      method = "serverTick",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/effect/MobEffect;applyInstantaneousEffect(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;ID)V"
      )
   )
   private void rp$power(
      MobEffect effect, ServerLevel world, Entity cloud, Entity owner, LivingEntity target, int amplifier, double strength, Operation<Void> original
   ) {
      if (PotionPassives.canAffect(owner, target, effect)) {
         float health = target.getHealth();
         original.call(new Object[]{effect, world, cloud, owner, target, amplifier, PotionPassives.instant(owner, target, effect, strength)});
         PotionPassives.onPotionImpact(owner, target, target.getHealth() > health, target.getHealth() < health);
      }
   }
}
