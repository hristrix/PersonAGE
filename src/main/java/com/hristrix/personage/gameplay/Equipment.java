package com.hristrix.personage.gameplay;

import com.hristrix.personage.character.Profession;
import com.hristrix.personage.text.RpText;
import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.OminousBottleAmplifier;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class Equipment {
   private static final int UNSUPPORTED_ENCHANTMENT = 62;
   private static final int MINING_WEIGHT_SCALE = 24;
   private static final Set<String> MATERIALS = Set.of("wooden", "stone", "copper", "golden", "iron", "diamond", "netherite");
   private static final Set<String> ARMOR = Set.of("helmet", "chestplate", "leggings", "boots");
   private static final Map<String, Equipment.Weight> WEIGHTS = new HashMap<>();

   private Equipment() {
   }

   private static void add(String ids, String levels, Equipment.Action... actions) {
      int[] values = Arrays.stream(levels.split(" ")).mapToInt(Integer::parseInt).toArray();

      for (String id : ids.split(" ")) {
         WEIGHTS.put("minecraft:" + id, new Equipment.Weight(Set.of(actions), values));
      }
   }

   static Map<String, Integer> enchantments(ItemStack stack) {
      HashMap<String, Integer> result = new HashMap<>();
      ItemEnchantments component = (ItemEnchantments)stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, EnchantmentHelper.getEnchantmentsForCrafting(stack));

      for (Entry<Holder<Enchantment>> entry : component.entrySet()) {
         entry.getKey().unwrapKey().ifPresent(key -> result.put(key.identifier().toString(), entry.getIntValue()));
      }

      return result;
   }

   static int weight(Map<String, Integer> enchants, Equipment.Action action) {
      int total = 0;

      for (java.util.Map.Entry<String, Integer> entry : enchants.entrySet()) {
         Equipment.Weight weight = WEIGHTS.get(entry.getKey());
         if (weight == null) {
            return 62;
         }

         if (action == null || weight.actions.isEmpty() || weight.actions.contains(action)) {
            int level = entry.getValue();
            if (level < 1 || level > weight.levels.length) {
               return 62;
            }

            total += weight.levels[level - 1];
         }
      }

      return total;
   }

   public static String id(ItemStack stack) {
      return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
   }

   public static String path(ItemStack stack) {
      return BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
   }

   public static boolean isHammer(ItemStack stack) {
      return moreTools(stack) && path(stack).endsWith("_hammer");
   }

   static boolean moreTools(ItemStack stack) {
      return HammerItems.isCopper(stack) || id(stack).startsWith("more_tools:") || id(stack).startsWith("moretools:");
   }

   private static String suffix(String path) {
      int split = path.indexOf(95);
      return split < 0 ? "" : path.substring(split + 1);
   }

   private static String material(String path) {
      int split = path.indexOf(95);
      String name = split < 0 ? "" : path.substring(0, split);
      return name.equals("wood") ? "wooden" : (name.equals("gold") ? "golden" : name);
   }

   private static int tier(String material, int... values) {
      return switch (material) {
         case "wooden" -> values[0];
         case "stone" -> values[1];
         case "copper" -> values[2];
         case "golden" -> values[3];
         case "iron" -> values[4];
         case "diamond" -> values[5];
         case "netherite" -> values[6];
         default -> 0;
      };
   }

   private static Equipment.Rule base(ItemStack stack, Equipment.Action action, boolean area) {
      if (stack.isEmpty()) {
         return null;
      } else {
         String path = path(stack);
         String material = material(path);
         String suffix = suffix(path);
         boolean vanilla = id(stack).startsWith("minecraft:");
         if (vanilla || (action == Equipment.Action.MINE || action == Equipment.Action.MELEE) && moreTools(stack)) {
            return switch (action) {
               case MELEE, RANGED, ROCKET, RIPTIDE -> {
                  if (action == Equipment.Action.MELEE) {
                     if (isHammer(stack)) {
                        int strength = tier(material, 5, 8, 10, 12, 15, 20, 25);
                        yield new Equipment.Rule(Profession.Stat.STR, strength, Profession.MINER);
                     }

                     if (vanilla && suffix.equals("hoe")) {
                        int strength = tier(material, 5, 8, 10, 12, 15, 20, 25);
                        yield strength == 0 ? null : new Equipment.Rule(Profession.Stat.AGI, strength, Profession.FARMER);
                     }
                  }

                  yield weaponRule(path, action);
               }
               case MINE -> mining(stack, material, suffix, area);
               case ARMOR -> {
                  if (path.equals("shield")) {
                     yield new Equipment.Rule(Profession.Stat.WIT, 9);
                  } else if (path.equals("turtle_helmet")) {
                     yield new Equipment.Rule(Profession.Stat.VIT, 18);
                  } else if (path.equals("elytra")) {
                     yield new Equipment.Rule(Profession.Stat.VIT, 62);
                  } else if (!ARMOR.contains(suffix)) {
                     yield null;
                  } else {
                     Profession.Stat var11 = Profession.Stat.VIT;

                     yield positive(var11, switch (material) {
                        case "leather" -> 3;
                        case "golden" -> 7;
                        case "copper" -> 9;
                        case "chainmail" -> 11;
                        case "iron" -> 15;
                        case "diamond" -> 28;
                        case "netherite" -> 38;
                        default -> 0;
                     });
                  }
               }
               case USE -> {
                  switch (path) {
                     case "golden_apple":
                        yield new Equipment.Rule(Profession.Stat.WIT, 18);
                     case "enchanted_golden_apple":
                        yield new Equipment.Rule(Profession.Stat.WIT, 30);
                     case "ender_pearl":
                        yield new Equipment.Rule(Profession.Stat.WIT, 20);
                     case "ominous_bottle":
                        yield new Equipment.Rule(
                           Profession.Stat.WIT,
                           18
                              + 4
                                 * (
                                    stack.has(DataComponents.OMINOUS_BOTTLE_AMPLIFIER)
                                       ? ((OminousBottleAmplifier)stack.get(DataComponents.OMINOUS_BOTTLE_AMPLIFIER)).value()
                                       : 0
                                 )
                        );
                     case "wind_charge":
                        yield new Equipment.Rule(Profession.Stat.AGI, 12);
                     case "flint_and_steel":
                        yield new Equipment.Rule(null, 6);
                     case "lava_bucket":
                     case "brush":
                        yield new Equipment.Rule(null, 8);
                     case "shears":
                        yield new Equipment.Rule(null, 6);
                     case "potion":
                     case "splash_potion":
                     case "lingering_potion":
                        yield potionUse(stack);
                     default:
                        yield null;
                  }
               }
               case FISH -> null;
               case TOTEM -> path.equals("totem_of_undying") ? new Equipment.Rule(Profession.Stat.WIT, 34) : null;
            };
         } else {
            return null;
         }
      }
   }

   static Equipment.Rule weaponRule(String path, Equipment.Action action) {
      return switch (action) {
         case MELEE -> {
            switch (path) {
               case "mace":
                  yield new Equipment.Rule(Profession.Stat.STR, 42, Profession.WARRIOR);
               case "trident":
                  yield new Equipment.Rule(Profession.Stat.STR, 25, Profession.WARRIOR);
               case "diamond_sword":
                  yield new Equipment.Rule(Profession.Stat.STR, 30, Profession.WARRIOR);
               case "netherite_sword":
                  yield new Equipment.Rule(Profession.Stat.STR, 40, Profession.WARRIOR);
               default:
                  String var4 = suffix(path);
                  switch (var4) {
                     case "sword":
                        yield positive(Profession.Stat.STR, tier(material(path), 3, 6, 8, 9, 15, 30, 40));
                     case "axe":
                        int threshold = tier(material(path), 5, 10, 12, 13, 20, 35, 45);
                        yield threshold == 0 ? null : new Equipment.Rule(Profession.Stat.STR, threshold, Profession.WARRIOR);
                     default:
                        yield null;
                  }
            }
         }
         default -> null;
         case RANGED -> {
            switch (path) {
               case "bow":
                  yield new Equipment.Rule(Profession.Stat.AGI, 8);
               case "crossbow":
                  yield new Equipment.Rule(Profession.Stat.AGI, 16, Profession.WARRIOR);
               case "trident":
                  yield new Equipment.Rule(Profession.Stat.AGI, 25, Profession.WARRIOR);
               default:
                  yield null;
            }
         }
         case ROCKET -> path.equals("crossbow") ? new Equipment.Rule(Profession.Stat.AGI, 28, Profession.WARRIOR) : null;
         case RIPTIDE -> path.equals("trident") ? new Equipment.Rule(Profession.Stat.AGI, 25, Profession.WARRIOR) : null;
      };
   }

   private static Equipment.Rule positive(Profession.Stat stat, int value) {
      return value > 0 ? new Equipment.Rule(stat, value) : null;
   }

   private static Equipment.Rule mining(ItemStack stack, String material, String kind, boolean area) {
      int level = tier(material, 1, 3, 5, 6, 9, 15, 22);
      if (moreTools(stack)) {
         if (!area) {
            return positive(null, level);
         } else {
            int requirement = switch (kind) {
               case "hammer" -> tier(material, 5, 8, 11, 10, 16, 26, 36);
               case "excavator" -> tier(material, 4, 7, 0, 9, 14, 24, 34);
               case "saw" -> tier(material, 6, 9, 0, 11, 17, 26, 36);
               case "vein_hammer" -> tier(material, 12, 16, 0, 18, 24, 34, 42);
               case "vein_excavator" -> tier(material, 10, 14, 0, 16, 22, 32, 40);
               default -> 0;
            };
            boolean basicMaterial = material.equals("wooden") || material.equals("stone");
            return requirement > 0 ? new Equipment.Rule(null, requirement, basicMaterial && !publicHammer(stack) ? null : Profession.MINER) : null;
         }
      } else {
         return Set.of("pickaxe", "shovel", "axe", "hoe").contains(kind) && level > 0 ? new Equipment.Rule(null, level) : null;
      }
   }

   public static Equipment.Rule rule(ItemStack stack, Equipment.Action action, boolean area) {
      Equipment.Rule base = base(stack, action, area);
      if (base == null) {
         return null;
      } else if (base.stat != null || action == Equipment.Action.MINE || action == Equipment.Action.MELEE && isTool(stack)) {
         Map<String, Integer> enchants = enchantments(stack);
         if (action == Equipment.Action.MELEE && (isHammer(stack) || suffix(path(stack)).equals("hoe"))) {
            enchants.keySet()
               .retainAll(Set.of("minecraft:sharpness", "minecraft:smite", "minecraft:bane_of_arthropods", "minecraft:fire_aspect", "minecraft:sweeping_edge"));
         }

         int weight = weight(enchants, action);
         if (action == Equipment.Action.MINE && weight != 62) {
            int materialScale = tier(material(path(stack)), 6, 8, 10, 9, 14, 24, 24);
            weight = (weight * materialScale + 12) / 24;
         }

         return new Equipment.Rule(base.stat, base.threshold + weight, base.role);
      } else {
         return base;
      }
   }

   static Equipment.Rule forProfession(ItemStack stack, Equipment.Action action, boolean area, boolean miner) {
      Equipment.Rule base = rule(stack, action, area);
      return !miner && base != null && action == Equipment.Action.MINE && area && publicHammer(stack) ? new Equipment.Rule(null, base.threshold + 4) : base;
   }

   private static boolean publicHammer(ItemStack stack) {
      return moreTools(stack) && Set.of("stone_hammer", "copper_hammer", "golden_hammer", "gold_hammer").contains(path(stack));
   }

   static boolean overCap(ItemStack stack) {
      for (Equipment.Action action : Equipment.Action.values()) {
         Equipment.Rule rule = rule(stack, action, false);
         if (rule != null && rule.exceedsCap()) {
            return true;
         }
      }

      return false;
   }

   static boolean twoHanded(ItemStack stack) {
      return !stack.isEmpty()
         && id(stack).startsWith("minecraft:")
         && (path(stack).equals("mace") || path(stack).equals("trident") || suffix(path(stack)).equals("axe"));
   }

   private static Equipment.Rule potionUse(ItemStack stack) {
      return new Equipment.Rule(Profession.Stat.WIT, potionThreshold(stack));
   }

   public static String potionId(ItemStack stack) {
      PotionContents contents = (PotionContents)stack.get(DataComponents.POTION_CONTENTS);
      return contents == null ? "" : contents.potion().flatMap(entry -> entry.unwrapKey()).map(key -> key.identifier().getPath()).orElse("");
   }

   public static int potionThreshold(ItemStack stack) {
      if (stack.is(Items.TIPPED_ARROW)) {
         return arrowPotionThreshold(stack);
      } else {
         String potion = potionId(stack);
         int variant = potion.startsWith("strong_") ? 10 : (potion.startsWith("long_") ? 5 : 0);
         String var4 = potionFamily(stack);

         int base = switch (var4) {
            case "water" -> 4;
            case "awkward", "mundane", "thick" -> 6;
            case "night_vision", "water_breathing" -> 14;
            case "leaping", "slow_falling" -> 18;
            case "fire_resistance" -> 22;
            case "swiftness", "weakness" -> 27;
            case "slowness", "healing" -> 30;
            case "poison" -> 33;
            case "regeneration", "invisibility" -> 35;
            case "harming", "strength" -> 39;
            case "wind_charging", "weaving", "oozing", "infestation" -> 42;
            case "turtle_master" -> 51;
            default -> 46;
         };
         int var8 = base + variant;
         var4 = path(stack);

         return var8 + switch (var4) {
            case "splash_potion" -> 4;
            case "lingering_potion" -> 6;
            default -> 0;
         };
      }
   }

   static String potionFamily(ItemStack stack) {
      String id = potionId(stack);
      if (id.startsWith("long_")) {
         return id.substring(5);
      } else {
         return id.startsWith("strong_") ? id.substring(7) : id;
      }
   }

   private static int arrowPotionThreshold(ItemStack stack) {
      String potion = potionId(stack);
      int variant = potion.startsWith("strong_") ? 8 : (potion.startsWith("long_") ? 3 : 0);
      String var4 = potion.replaceFirst("^(long_|strong_)", "");

      int base = switch (var4) {
         case "water" -> 3;
         case "awkward", "mundane", "thick" -> 4;
         case "night_vision", "water_breathing", "fire_resistance" -> 8;
         case "swiftness", "leaping", "healing", "slow_falling" -> 10;
         case "slowness", "weakness", "poison", "harming" -> 14;
         case "strength", "regeneration", "invisibility" -> 18;
         case "wind_charging", "weaving", "oozing", "infestation", "turtle_master" -> 24;
         default -> 30;
      };
      return base + variant;
   }

   public static boolean isTool(ItemStack stack) {
      return moreTools(stack) || Set.of("pickaxe", "axe", "shovel", "hoe").contains(suffix(path(stack)));
   }

   static boolean equipmentRecipe(ItemStack stack) {
      String item = path(stack);
      return moreTools(stack)
         || MATERIALS.contains(material(item)) && (Set.of("pickaxe", "axe", "shovel", "hoe", "sword").contains(suffix(item)) || ARMOR.contains(suffix(item)))
         || Set.of("shield", "crossbow", "mace").contains(item);
   }

   static int smithing(ItemStack stack) {
      String path = path(stack);
      int base = tier(material(path), 0, 0, 9, 12, 15, 26, 42);
      if (moreTools(stack)) {
         return base + (path.contains("vein") ? 14 : (path.contains("saw") ? 10 : 8));
      } else {
         return switch (path) {
            case "shield" -> 12;
            case "crossbow" -> 16;
            case "mace" -> 34;
            default -> base;
         };
      }
   }

   public static List<String> tooltip(ItemStack stack) {
      return tooltip(stack, 0);
   }

   public static List<String> tooltip(ItemStack stack, int witReduction) {
      ArrayList<String> lines = new ArrayList<>();
      if (twoHanded(stack)) {
         lines.add(Component.translatable("personage.item.two_handed").getString());
      }

      for (Equipment.Action action : Equipment.Action.values()) {
         Equipment.Rule rule = rule(stack, action, moreTools(stack));
         Component label = action == Equipment.Action.MINE && moreTools(stack) && suffix(path(stack)).startsWith("vein_")
            ? Component.translatable("personage.item.action.vein") : action.text().component();
         if (rule != null && rule.stat == Profession.Stat.WIT && witReduction > 0) {
            rule = new Equipment.Rule(rule.stat, Math.max(1, rule.threshold - witReduction), rule.role);
         }

         if (rule != null) {
            lines.add(
               rule.role == null
                  ? Component.translatable("personage.item.requirement", label, rule.requirementLabel()).getString()
                  : Component.translatable("personage.item.requirement_class", label, rule.requirementLabel(), rule.role.text().component()).getString()
            );
         }
      }

      if (moreTools(stack)) {
         if (publicHammer(stack)) {
            Equipment.Rule shared = forProfession(stack, Equipment.Action.MINE, true, false);
            lines.add(Component.translatable("personage.item.hammer_shared", shared.requirementLabel()).getString());
         }

         Equipment.Rule single = rule(stack, Equipment.Action.MINE, false);
         if (single != null) {
            lines.add(Component.translatable("personage.item.hammer_single", single.requirementLabel()).getString());
         }
      }

      return lines;
   }

   static {
      add("sharpness", "2 5 8 11 15 20 25", Equipment.Action.MELEE);
      add("smite bane_of_arthropods", "1 3 5 7 10", Equipment.Action.MELEE);
      add("knockback", "2 5", Equipment.Action.MELEE);
      add("fire_aspect", "3 6", Equipment.Action.MELEE);
      add("looting", "2 4 7", Equipment.Action.MELEE);
      add("sweeping_edge", "1 2 4", Equipment.Action.MELEE);
      add("density", "2 4 6 8 10", Equipment.Action.MELEE);
      add("breach", "3 6 9 12", Equipment.Action.MELEE);
      add("wind_burst", "2 4 7", Equipment.Action.MELEE);
      add("power", "2 5 8 11 15", Equipment.Action.RANGED);
      add("punch", "3 6", Equipment.Action.RANGED);
      add("flame", "4", Equipment.Action.RANGED);
      add("infinity", "6", Equipment.Action.RANGED);
      add("quick_charge", "2 5 9", Equipment.Action.RANGED, Equipment.Action.ROCKET);
      add("piercing", "2 4 6 9", Equipment.Action.RANGED);
      add("multishot", "7", Equipment.Action.RANGED, Equipment.Action.ROCKET);
      add("impaling", "2 4 6 8 11", Equipment.Action.MELEE, Equipment.Action.RANGED);
      add("loyalty", "2 4 6", Equipment.Action.RANGED);
      add("channeling", "6", Equipment.Action.RANGED);
      add("riptide", "3 6 10", Equipment.Action.RIPTIDE);
      add("protection", "3 6 9 12", Equipment.Action.ARMOR);
      add("fire_protection blast_protection projectile_protection", "2 4 6 9", Equipment.Action.ARMOR);
      add("thorns", "2 4 7", Equipment.Action.ARMOR);
      add("feather_falling", "1 3 5 8", Equipment.Action.ARMOR);
      add("swift_sneak", "2 5 8", Equipment.Action.ARMOR);
      add("respiration", "1 3 5", Equipment.Action.ARMOR);
      add("aqua_affinity", "3", Equipment.Action.ARMOR);
      add("depth_strider", "2 4 6", Equipment.Action.ARMOR);
      add("frost_walker", "3 6", Equipment.Action.ARMOR);
      add("soul_speed", "2 4 7", Equipment.Action.ARMOR);
      add("efficiency", "2 4 6 9 12", Equipment.Action.MINE);
      add("fortune", "3 6 10", Equipment.Action.MINE);
      add("silk_touch", "8", Equipment.Action.MINE);
      add("lure luck_of_the_sea", "2 4 7", Equipment.Action.FISH);
      add("unbreaking", "0 1 2");
      add("mending", "2");
      add("binding_curse vanishing_curse", "0");
   }

   public static enum Action {
      MELEE,
      MINE,
      RANGED,
      ROCKET,
      RIPTIDE,
      ARMOR,
      USE,
      FISH,
      TOTEM;

      public RpText text() {
         return RpText.tr("personage.item.action." + this.name().toLowerCase(java.util.Locale.ROOT));
      }
   }

   public record Rule(Profession.Stat stat, int threshold, Profession role) {
      Rule(Profession.Stat stat, int threshold) {
         this(stat, threshold, null);
      }

      boolean exceedsCap() {
         return this.threshold > (this.stat == null ? 50 : 61);
      }

      String requirementLabel() {
         return this.stat == null && this.exceedsCap()
            ? Component.translatable("personage.item.too_powerful").getString()
            : (this.stat == null ? Component.translatable("personage.item.level_requirement", this.threshold).getString()
               : Component.translatable("personage.stat.requirement", this.threshold, this.stat.shortText().component()).getString());
      }
   }

   private record Weight(Set<Equipment.Action> actions, int[] levels) {
   }
}
