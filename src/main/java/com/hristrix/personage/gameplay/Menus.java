package com.hristrix.personage.gameplay;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.ability.Horns;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.mixin.MerchantAccess;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

public final class Menus {
   private Menus() {
   }

   public static int enchanting(ItemStack item) {
      return 8 + Equipment.weight(Equipment.enchantments(item), null);
   }

   public static boolean canClick(AbstractContainerMenu menu, int slot, int button, ContainerInput type, ServerPlayer player) {
      if (slot >= 0 && slot < menu.slots.size()) {
         ItemStack stack = menu.getSlot(slot).getItem();
         if (menu instanceof InventoryMenu && slot >= 5 && slot <= 8) {
            ItemStack incoming = type == ContainerInput.SWAP ? player.getInventory().getItem(button == 40 ? 40 : button) : menu.getCarried();
            if (!incoming.isEmpty() && !Gameplay.canEquip(player, incoming)) {
               return false;
            }
         }

         if (menu instanceof InventoryMenu
            && type == ContainerInput.QUICK_MOVE
            && slot >= 9
            && stack.has(DataComponents.EQUIPPABLE)
            && !Gameplay.canEquip(player, stack)) {
            return false;
         } else if (stack.isEmpty()) {
            return true;
         } else if (RpMod.hero(player) == null) {
            return false;
         } else if (slot != 0 || !(menu instanceof CraftingMenu) && !(menu instanceof InventoryMenu)) {
            if (menu instanceof AnvilMenu && slot == 2) {
               ItemStack left = menu.getSlot(0).getItem();
               ItemStack right = menu.getSlot(1).getItem();
               Map<String, Integer> before = Equipment.enchantments(left);
               Map<String, Integer> after = Equipment.enchantments(stack);
               if (Equipment.path(stack).endsWith("_banner") && !need(player, Profession.CARTOGRAPHER, Profession.Stat.WIT, 8)) {
                  return false;
               } else {
                  if (after.entrySet().stream().anyMatch(enchant -> enchant.getValue() > before.getOrDefault(enchant.getKey(), 0))) {
                     if (after.getOrDefault("minecraft:sharpness", 0) > 5 && after.get("minecraft:sharpness") > before.getOrDefault("minecraft:sharpness", 0)) {
                        player.sendOverlayMessage(Component.translatable("personage.anvil.sharpness_dungeon_only"));
                        return false;
                     }

                     if (!need(player, Profession.ENCHANTER, null, 0)) {
                        return false;
                     }
                  }

                  return !right.isEmpty()
                        && !right.is(Items.ENCHANTED_BOOK)
                        && (stack.getDamageValue() < left.getDamageValue() || before.equals(after))
                        && !need(player, Profession.SMITH, null, 0)
                     ? false
                     : legalOutput(player, stack);
               }
            } else if (menu instanceof SmithingMenu && slot == 3) {
               boolean upgrade = menu.getSlot(0).getItem().is(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
               return need(player, Profession.SMITH, null, 0) && legalOutput(player, stack);
            } else if (menu instanceof GrindstoneMenu && slot == 2) {
               ItemStack left = menu.getSlot(0).getItem();
               ItemStack right = menu.getSlot(1).getItem();
               boolean enchanted = !Equipment.enchantments(left).isEmpty() || !Equipment.enchantments(right).isEmpty();
               return (!enchanted || need(player, Profession.ENCHANTER, null, 0))
                  && (left.isEmpty() || right.isEmpty() || need(player, Profession.SMITH, null, 0));
            } else if (menu instanceof LoomMenu && slot == 3) {
               return need(player, Profession.CARTOGRAPHER, null, 0);
            } else if (menu instanceof CartographyTableMenu && slot == 2) {
               ItemStack input = menu.getSlot(1).getItem();
               return need(player, Profession.CARTOGRAPHER, null, 0);
            } else if (menu instanceof StonecutterMenu && slot == 1) {
               return need(player, Profession.MINER, null, 0);
            } else {
               return menu instanceof MerchantMenu && slot == 2 ? Gameplay.market(player, ((MerchantAccess)menu).rp$merchant(), true) : true;
            }
         } else {
            return recipe(player, stack);
         }
      } else {
         return true;
      }
   }

   public static boolean recipe(ServerPlayer player, ItemStack stack) {
      String item = Equipment.path(stack);
      if (Equipment.moreTools(stack)) {
         return need(player, Profession.SMITH, null, 0);
      } else if (stack.is(Items.GOAT_HORN) && Horns.hornId(stack, player.level().registryAccess()).startsWith("merchant_")) {
         return need(player, Profession.MERCHANT, null, 0);
      } else if (item.endsWith("_banner")) {
         return need(
            player,
            Profession.CARTOGRAPHER,
            Profession.Stat.WIT,
            stack.has(DataComponents.BANNER_PATTERNS) && !((BannerPatternLayers)stack.get(DataComponents.BANNER_PATTERNS)).layers().isEmpty() ? 14 : 8
         );
      } else if (stack.is(Items.WRITABLE_BOOK)) {
         return Gameplay.noble(player, 6, true);
      } else if (stack.is(Items.WRITTEN_BOOK)) {
         return Gameplay.noble(player, 12, true);
      } else if (stack.is(Items.FILLED_MAP)) {
         return need(player, Profession.CARTOGRAPHER, null, 0);
      } else if (stack.is(Items.GOLDEN_APPLE)) {
         return need(player, Profession.ALCHEMIST, null, 0);
      } else if (stack.is(Items.TIPPED_ARROW)) {
         return need(player, Profession.ALCHEMIST, null, 0) && SkillTrees.rank(RpMod.hero(player), Profession.ALCHEMIST, 1) >= 22;
      } else if (stack.is(Items.SADDLE) || stack.is(Items.TURTLE_HELMET)) {
         return need(player, Profession.FARMER, null, 0);
      } else if (stack.is(Items.SHIELD) && stack.has(DataComponents.BASE_COLOR)) {
         return need(player, Profession.CARTOGRAPHER, null, 0);
      } else {
         int smithing = Equipment.equipmentRecipe(stack) ? Equipment.smithing(stack) : 0;
         return smithing == 0 || need(player, Profession.SMITH, null, 0);
      }
   }

   public static boolean legalOutput(ServerPlayer player, ItemStack stack) {
      if (!Equipment.overCap(stack)) {
         return true;
      } else {
         player.sendOverlayMessage(Component.translatable("personage.item.result_over_cap"));
         return false;
      }
   }

   public static void crafted(ServerPlayer player, ItemStack result) {
      XpActions.crafted(player, result);
   }

   private static boolean need(ServerPlayer player, Profession role, Profession.Stat stat, int points) {
      return Gameplay.require(player, role, stat, points, true);
   }
}
