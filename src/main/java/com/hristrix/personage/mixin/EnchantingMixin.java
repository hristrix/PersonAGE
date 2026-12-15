package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.gameplay.Gameplay;
import com.hristrix.personage.gameplay.Menus;
import com.hristrix.personage.gameplay.XpActions;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.ItemEnchantments.Mutable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentMenu.class)
abstract class EnchantingMixin {
   @Shadow
   @Final
   private Container enchantSlots;
   @Shadow
   @Final
   public int[] costs;
   @Unique
   private Player rp$owner;
   @Unique
   private String rp$preview = "";

   @Shadow
   private List<EnchantmentInstance> getEnchantmentList(RegistryAccess registries, ItemStack stack, int option, int power) {
      throw new AssertionError();
   }

   @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("RETURN"))
   private void rp$owner(int id, Inventory inventory, ContainerLevelAccess context, CallbackInfo callback) {
      this.rp$owner = inventory.player;
   }

   @WrapMethod(method = "getEnchantmentList")
   private List<EnchantmentInstance> rp$enchantability(
      RegistryAccess registries, ItemStack stack, int option, int power, Operation<List<EnchantmentInstance>> original
   ) {
      ItemStack input = this.rp$owner instanceof ServerPlayer player ? StatPassives.enchantable(player, stack) : stack;
      return (List<EnchantmentInstance>)original.call(new Object[]{registries, input, option, power});
   }

   @Inject(method = "slotsChanged", at = @At("TAIL"))
   private void rp$preview(Container changed, CallbackInfo callback) {
      if (this.rp$owner instanceof ServerPlayer player && StatPassives.enchantPreview(player)) {
         ItemStack source = this.enchantSlots.getItem(0);
         if (source.isEmpty()) {
            this.rp$preview = "";
         } else {
            String key = source.toString() + player.getEnchantmentSeed() + Arrays.toString(this.costs);
            if (!key.equals(this.rp$preview)) {
               this.rp$preview = key;

               for (int i = 0; i < 3; i++) {
                  if (this.costs[i] > 0) {
                     MutableComponent text = Component.translatable("personage.enchant.preview_option", i + 1);

                     for (EnchantmentInstance entry : this.getEnchantmentList(player.level().registryAccess(), source, i, this.costs[i])) {
                        text.append(Enchantment.getFullname(entry.enchantment(), entry.level())).append("  ");
                     }

                     player.sendSystemMessage(text);
                  }
               }
            }
         }
      }
   }

   @Inject(method = "clickMenuButton", at = @At("HEAD"), cancellable = true)
   private void personage$checkEnchant(Player player, int option, CallbackInfoReturnable<Boolean> result) {
      if (player instanceof ServerPlayer server && option >= 0 && option < 3 && this.costs[option] > 0) {
         ItemStack prospective = this.enchantSlots.getItem(0).copy();
         Mutable builder = new Mutable(EnchantmentHelper.getEnchantmentsForCrafting(prospective));

         for (EnchantmentInstance entry : this.getEnchantmentList(server.level().registryAccess(), prospective, option, this.costs[option])) {
            builder.upgrade(entry.enchantment(), entry.level());
         }

         EnchantmentHelper.setEnchantments(prospective, builder.toImmutable());
         if (!Gameplay.require(server, Profession.ENCHANTER, null, 0, true) || !Menus.legalOutput(server, prospective)) {
            result.setReturnValue(false);
         }
      }
   }

   @WrapOperation(
      method = "lambda$clickMenuButton$0",
      at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;onEnchantmentPerformed(Lnet/minecraft/world/item/ItemStack;I)V")
   )
   private void rp$cost(Player player, ItemStack stack, int cost, Operation<Void> original) {
      original.call(new Object[]{player, stack, player instanceof ServerPlayer server ? StatPassives.enchantCost(server, cost) : cost});
   }

   @WrapMethod(method = "clickMenuButton")
   private boolean personage$observe(Player player, int option, Operation<Boolean> original) {
      ItemStack before = this.enchantSlots.getItem(0).copy();
      boolean accepted = (Boolean)original.call(new Object[]{player, option});
      ItemStack after = this.enchantSlots.getItem(0);
      if (accepted && player instanceof ServerPlayer server && !ItemStack.matches(before, after)) {
         XpActions.enchant(server, "table", after);
         StatPassives.lapis(server, option + 1);
      }

      return accepted;
   }
}
