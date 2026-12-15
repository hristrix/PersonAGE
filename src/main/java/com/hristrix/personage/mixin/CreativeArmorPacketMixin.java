package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Gameplay;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class CreativeArmorPacketMixin {
   @Shadow
   public ServerPlayer player;

   @Inject(
      method = "handleSetCreativeModeSlot",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
         shift = Shift.AFTER
      ),
      cancellable = true
   )
   private void personage$checkArmorSlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo callback) {
      int slot = packet.slotNum();
      if (this.player.isCreative()
         && (
            slot >= 5 && slot <= 8 && !Gameplay.canEquip(this.player, packet.itemStack())
               || slot == 45 && !packet.itemStack().isEmpty() && Gameplay.offhandLocked(this.player)
         )) {
         callback.cancel();
         this.player.inventoryMenu.sendAllDataToRemote();
      }
   }

   @Inject(
      method = "handlePlayerAction",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/server/level/ServerLevel;)V",
         shift = Shift.AFTER
      ),
      cancellable = true
   )
   private void personage$checkSwap(ServerboundPlayerActionPacket packet, CallbackInfo callback) {
      if (packet.getAction() == Action.SWAP_ITEM_WITH_OFFHAND && Gameplay.offhandLocked(this.player)) {
         Gameplay.offhandAvailable(this.player, InteractionHand.OFF_HAND, true);
         callback.cancel();
      }
   }
}
