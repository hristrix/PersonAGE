package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
abstract class PlayerExperiencePassivesMixin {
   @WrapMethod(method = "giveExperiencePoints")
   private void rp$bonus(int amount, Operation<Void> original) {
      original.call(new Object[]{(Object)this instanceof ServerPlayer player ? StatPassives.extraVanillaXp(player, amount) : amount});
   }
}
