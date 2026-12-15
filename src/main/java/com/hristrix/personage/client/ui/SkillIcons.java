package com.hristrix.personage.client.ui;

import com.hristrix.personage.api.content.SkillTree;
import com.hristrix.personage.character.Profession;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public final class SkillIcons {
   private SkillIcons() {
   }

   public static Item icon(String role, int lane, int tier) {
      Profession profession = Profession.byName(role);
      if (profession != null && profession.skills() != null) {
         return icon(profession.skills(), lane, tier);
      }

      Item[] icons = switch (role) {
         case "WARRIOR" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.IRON_SWORD, Items.RABBIT_FOOT, Items.SHIELD};
               case 1:
                  yield new Item[]{Items.IRON_AXE, Items.DIAMOND_SWORD, Items.FERMENTED_SPIDER_EYE, Items.FEATHER, Items.BLAZE_POWDER};
               default:
                  yield new Item[]{Items.BOW, Items.ARROW, Items.FERMENTED_SPIDER_EYE, Items.LEATHER_BOOTS, Items.SPECTRAL_ARROW};
            }
         }
         case "SMITH" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.IRON_INGOT, Items.ANVIL, Items.IRON_CHESTPLATE};
               case 1:
                  yield new Item[]{Items.GRINDSTONE, Items.IRON_NUGGET, Items.IRON_BLOCK, Items.EXPERIENCE_BOTTLE, Items.SMITHING_TABLE};
               default:
                  yield new Item[]{Items.IRON_CHESTPLATE, Items.SHIELD, Items.OBSIDIAN, Items.GOLDEN_APPLE, Items.TOTEM_OF_UNDYING};
            }
         }
         case "MINER" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.STONE_PICKAXE, Items.FEATHER, Items.IRON_INGOT};
               case 1:
                  yield new Item[]{Items.IRON_PICKAXE, Items.GOLDEN_PICKAXE, Items.STONECUTTER, Items.DIAMOND, Items.BEACON};
               default:
                  yield new Item[]{Items.MACE, Items.PISTON, Items.GHAST_TEAR, Items.ANVIL, Items.GOLDEN_AXE};
            }
         }
         case "FARMER" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.WHEAT, Items.WHEAT_SEEDS, Items.SUSPICIOUS_STEW};
               case 1:
                  yield new Item[]{Items.EGG, Items.SHEARS, Items.HAY_BLOCK, Items.COOKED_BEEF, Items.SADDLE};
               default:
                  yield new Item[]{Items.IRON_HOE, Items.LEATHER_BOOTS, Items.SUSPICIOUS_STEW, Items.RABBIT_FOOT, Items.DIAMOND_HOE};
            }
         }
         case "ALCHEMIST" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.GLASS_BOTTLE, Items.REDSTONE, Items.BREWING_STAND};
               case 1:
                  yield new Item[]{Items.GLOWSTONE_DUST, Items.DRAGON_BREATH, Items.BLAZE_POWDER, Items.GOLDEN_CARROT, Items.BREWING_STAND};
               default:
                  yield new Item[]{Items.SPLASH_POTION, Items.GHAST_TEAR, Items.FEATHER, Items.BUNDLE, Items.GOLDEN_APPLE};
            }
         }
         case "ENCHANTER" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.LAPIS_LAZULI, Items.ANVIL, Items.GRINDSTONE};
               case 1:
                  yield new Item[]{Items.EXPERIENCE_BOTTLE, Items.ENCHANTED_BOOK, Items.AMETHYST_SHARD, Items.LAPIS_BLOCK, Items.ENCHANTING_TABLE};
               default:
                  yield new Item[]{Items.SPLASH_POTION, Items.SPIDER_EYE, Items.FEATHER, Items.BUNDLE, Items.LINGERING_POTION};
            }
         }
         case "CARTOGRAPHER" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.FILLED_MAP, Items.LANTERN, Items.RABBIT_FOOT};
               case 1:
                  yield new Item[]{Items.CARTOGRAPHY_TABLE, Items.COMPASS, Items.SOUL_LANTERN, Items.FEATHER, Items.RECOVERY_COMPASS};
               default:
                  yield new Item[]{Items.BOW, Items.PRISMARINE_SHARD, Items.GLOW_INK_SAC, Items.TURTLE_HELMET, Items.TIPPED_ARROW};
            }
         }
         case "MERCHANT" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.EMERALD, Items.LEATHER_BOOTS, Items.EXPERIENCE_BOTTLE};
               case 1:
                  yield new Item[]{Items.BUNDLE, Items.BOOK, Items.GOLD_NUGGET, Items.EMERALD_BLOCK, Items.BELL};
               default:
                  yield new Item[]{Items.FEATHER, Items.SPECTRAL_ARROW, Items.CLOCK, Items.IRON_SWORD, Items.GOAT_HORN};
            }
         }
         case "NOBLE" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.GOLDEN_CARROT, Items.IRON_HORSE_ARMOR, Items.GOLDEN_APPLE};
               case 1:
                  yield new Item[]{Items.BELL, Items.SHIELD, Items.CACTUS, Items.DIAMOND_CHESTPLATE, Items.TOTEM_OF_UNDYING};
               default:
                  yield new Item[]{Items.SADDLE, Items.DIAMOND_HORSE_ARMOR, Items.RABBIT_FOOT, Items.CROSSBOW, Items.BOW};
            }
         }
         case "BARD" -> {
            switch (lane) {
               case 0:
                  yield new Item[]{Items.NOTE_BLOCK, Items.CLOCK, Items.GHAST_TEAR};
               case 1:
                  yield new Item[]{Items.FEATHER, Items.REPEATER, Items.COMPARATOR, Items.BELL, Items.GOLDEN_APPLE};
               default:
                  yield new Item[]{Items.FEATHER, Items.CLOCK, Items.REPEATER, Items.GOAT_HORN, Items.GOAT_HORN};
            }
         }
         default -> new Item[]{Items.BOOK, Items.BOOK, Items.BOOK, Items.BOOK, Items.ENCHANTED_BOOK};
      };
      return icons[tier];
   }

   /** The icon of a class on the character screen. */
   public static Item icon(Profession profession) {
      return profession.icon() == null ? icon(profession.name(), 0, 0) : item(profession.icon());
   }

   private static Item icon(SkillTree tree, int lane, int tier) {
      return item((lane == 0 ? tree.shared() : (lane == 1 ? tree.upper() : tree.lower()).skills()).get(tier).icon());
   }

   /** An unknown item id shows a book instead of an empty slot. */
   private static Item item(Identifier id) {
      return BuiltInRegistries.ITEM.getOptional(id).orElse(Items.BOOK);
   }
}
