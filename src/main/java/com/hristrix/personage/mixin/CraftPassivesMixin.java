package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SuspiciousStewEffects.class)
abstract class CraftPassivesMixin {
   @Inject(method = "onConsume", at = @At("TAIL"))
   private void rp$stew(Level world, LivingEntity user, ItemStack stack, Consumable consume, CallbackInfo callback) {
      if (user instanceof ServerPlayer player) {
         StatPassives.stew(player, (SuspiciousStewEffects)(Object)this);
      }
   }
}
