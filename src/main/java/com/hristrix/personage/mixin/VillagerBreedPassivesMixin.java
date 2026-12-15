package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.VillagerMakeLove;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(VillagerMakeLove.class)
abstract class VillagerBreedPassivesMixin {
   @Inject(method = "breed", at = @At("RETURN"))
   private void rp$twins(ServerLevel world, Villager parent, Villager other, CallbackInfoReturnable<Optional<Villager>> result) {
      result.getReturnValue().ifPresent(child -> StatPassives.merchantTwins(world, parent, other, child));
   }
}
