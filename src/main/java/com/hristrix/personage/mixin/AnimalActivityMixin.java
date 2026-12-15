package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.gameplay.XpActions;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Animal.class)
abstract class AnimalActivityMixin {
   @Inject(
      method = "finalizeSpawnChildFromBreeding(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/animal/Animal;Lnet/minecraft/world/entity/AgeableMob;)V",
      at = @At("HEAD")
   )
   private void personage$bred(ServerLevel world, Animal partner, AgeableMob baby, CallbackInfo callback) {
      Animal self = (Animal)(Object)this;
      ServerPlayer player = self.getLoveCause();
      if (player == null) {
         player = partner.getLoveCause();
      }

      if (player != null && baby != null) {
         XpActions.farm(player, "breed", baby.getStringUUID());
      }
   }

   @WrapMethod(
      method = "finalizeSpawnChildFromBreeding(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/animal/Animal;Lnet/minecraft/world/entity/AgeableMob;)V"
   )
   private void rp$farming(ServerLevel world, Animal partner, AgeableMob baby, Operation<Void> original) {
      Animal parent = (Animal)(Object)this;
      ServerPlayer player = parent.getLoveCause();
      if (player == null) {
         player = partner.getLoveCause();
      }

      original.call(new Object[]{world, partner, baby});
      if (player != null && baby != null) {
         StatPassives.breed(player, baby);
         StatPassives.farmBreed(player, parent, baby);
      }
   }
}
