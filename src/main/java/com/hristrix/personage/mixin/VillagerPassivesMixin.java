package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Villager.class)
abstract class VillagerPassivesMixin {
   @Inject(method = "getPlayerReputation", at = @At("RETURN"), cancellable = true)
   private void rp$reputation(Player player, CallbackInfoReturnable<Integer> result) {
      result.setReturnValue(StatPassives.merchantReputation((Villager)(Object)this, player, result.getReturnValueI()));
   }
}
