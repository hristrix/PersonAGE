package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.gameplay.XpActions;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Player.class)
abstract class EntityActivityMixin {
   @WrapMethod(method = "interactOn")
   private InteractionResult personage$observe(Entity target, InteractionHand hand, net.minecraft.world.phys.Vec3 hitLocation, Operation<InteractionResult> original) {
      if (!((Object)this instanceof ServerPlayer player)) {
         return (InteractionResult)original.call(new Object[]{target, hand, hitLocation});
      } else {
         ItemStack before = player.getItemInHand(hand).copy();
         boolean unsheared = target instanceof Sheep sheep && !sheep.isSheared();
         InteractionResult result = (InteractionResult)original.call(new Object[]{target, hand, hitLocation});
         if (!result.consumesAction()) {
            return result;
         } else {
            if (target instanceof Cow && before.is(Items.BUCKET) && !ItemStack.matches(before, player.getItemInHand(hand))) {
               XpActions.farm(player, "milk", target.getStringUUID());
            } else if (unsheared && target instanceof Sheep sheepx && sheepx.isSheared() && before.is(Items.SHEARS)) {
               XpActions.farm(player, "shear", target.getStringUUID());
               StatPassives.wool(player, sheepx);
            }

            return result;
         }
      }
   }
}
