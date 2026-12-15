package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.gameplay.Gameplay;
import com.hristrix.personage.gameplay.Menus;
import com.hristrix.personage.gameplay.XpActions;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
abstract class ScreenHandlerMixin {
   @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
   private void personage$output(int slot, int button, ContainerInput type, Player player, CallbackInfo callback) {
      AbstractContainerMenu handler = (AbstractContainerMenu)(Object)this;
      if (!Gameplay.offhandLocked(player)
         || (type != ContainerInput.SWAP || button != 40) && (!(handler instanceof InventoryMenu) || slot != 45 || handler.getCarried().isEmpty())) {
         if (!(player instanceof ServerPlayer)
            && handler instanceof InventoryMenu
            && type == ContainerInput.QUICK_MOVE
            && slot >= 9
            && slot < handler.slots.size()
            && !Gameplay.canEquip(player, handler.getSlot(slot).getItem())) {
            callback.cancel();
         } else if (player instanceof ServerPlayer server && !Menus.canClick(handler, slot, button, type, server)) {
            callback.cancel();
            handler.sendAllDataToRemote();
            if (handler instanceof AnvilMenu) {
               server.connection.send(new ClientboundSetExperiencePacket(server.experienceProgress, server.totalExperience, server.experienceLevel));
            }
         }
      } else {
         callback.cancel();
         if (player instanceof ServerPlayer) {
            handler.sendAllDataToRemote();
         }
      }
   }

   @WrapMethod(method = "clicked")
   private void personage$observe(int slot, int button, ContainerInput type, Player player, Operation<Void> original) {
      AbstractContainerMenu handler = (AbstractContainerMenu)(Object)this;
      if (player instanceof ServerPlayer server
         && (potion(handler.getCarried()) || slot >= 0 && slot < handler.slots.size() && potion(handler.getSlot(slot).getItem()))) {
         StatPassives.potionStacks(server);
      }

      XpActions.Work work = player instanceof ServerPlayer server ? XpActions.observeInput(server, handler, slot) : null;
      original.call(new Object[]{slot, button, type, player});
      if (player instanceof ServerPlayer serverx) {
         if (work != null) {
            XpActions.observeOutput(serverx, handler, work);
         }

         Gameplay.clearLockedOffhand(serverx);
      }
   }

   @Unique
   private static boolean potion(ItemStack stack) {
      return stack.is(Items.POTION) || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
   }
}
