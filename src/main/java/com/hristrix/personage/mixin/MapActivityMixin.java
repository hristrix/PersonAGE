package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.XpActions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.EmptyMapItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EmptyMapItem.class)
abstract class MapActivityMixin {
   @Inject(method = "use", at = @At("RETURN"))
   private void personage$map(Level world, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> result) {
      if (((InteractionResult)result.getReturnValue()).consumesAction() && player instanceof ServerPlayer server) {
         XpActions.freshMap(server);
      }
   }
}
