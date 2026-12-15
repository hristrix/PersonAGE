package com.hristrix.personage.gameplay;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.Item.Properties;

public final class HammerItems {
   static final Identifier COPPER_ID = Identifier.fromNamespaceAndPath("personage", "copper_hammer");
   private static Item copperHammer;

   private HammerItems() {
   }

   public static void register() {
      ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, COPPER_ID);
      copperHammer = (Item)Registry.register(BuiltInRegistries.ITEM, key, new Item(new Properties().setId(key).pickaxe(ToolMaterial.COPPER, 1.0F, -3.1F)));
   }

   public static boolean isCopper(ItemStack stack) {
      return copperHammer != null && stack.is(copperHammer);
   }
}
