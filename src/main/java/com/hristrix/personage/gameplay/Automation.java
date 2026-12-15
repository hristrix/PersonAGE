package com.hristrix.personage.gameplay;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.data.RpData;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;

public final class Automation {
   private static final ThreadLocal<Map<Integer, String>> BREW_STAMPS = ThreadLocal.withInitial(HashMap::new);

   private static ItemStack brewResult(ServerLevel world, ItemStack input, ItemStack reagent) {
      BrewingInput recipeInput = new BrewingInput(input, reagent);
      return world.recipeAccess().getRecipeFor(RecipeType.BREWING, recipeInput, world)
         .map(recipe -> recipe.value().assemble(recipeInput)).orElse(ItemStack.EMPTY);
   }

   private Automation() {
   }

   private static String key(ServerLevel world, BlockPos pos) {
      return world.dimension().identifier() + "/" + pos.asLong();
   }

   static boolean claim(ServerPlayer player, BlockPos pos) {
      RpData data = RpMod.data(player);
      String key = key(player.level(), pos);
      RpData.Hero hero = RpMod.hero(player);
      UUID existing = data.machines.get(key);
      if (existing != null && !existing.equals(hero.id) && data.heroes.values().stream().anyMatch(current -> current.id.equals(existing))) {
         player.sendOverlayMessage(Component.translatable("personage.machine.other_operator"));
         return false;
      } else {
         if (!hero.id.equals(data.machines.put(key, hero.id))) {
            data.mark("machine operator");
         }

         return true;
      }
   }

   public static ServerPlayer operator(ServerLevel world, BlockPos pos) {
      RpData data = RpMod.data(world.getServer());
      if (data == null) {
         return null;
      } else {
         UUID id = data.machines.get(key(world, pos));
         if (id == null) {
            return null;
         } else {
            for (ServerPlayer player : world.players()) {
               RpData.Hero hero = RpMod.hero(player);
               if (hero != null && id.equals(hero.id)) {
                  return player;
               }
            }

            return null;
         }
      }
   }

   public static void forget(ServerLevel world, BlockPos pos) {
      RpData data = RpMod.data(world.getServer());
      if (data != null && data.machines.remove(key(world, pos)) != null) {
         data.mark("removed machine");
      }
   }

   public static boolean brew(ServerLevel world, BlockPos pos, BrewingStandBlockEntity stand) {
      ItemStack ingredient = stand.getItem(3);
      if (ingredient.isEmpty()) {
         return true;
      } else {
         ServerPlayer owner = operator(world, pos);

         for (int slot = 0; slot < 3; slot++) {
            ItemStack input = stand.getItem(slot);
            if (!input.isEmpty()) {
               if (input.getCount() > 1) {
                  return false;
               }

               
               if (!brewResult(world, input, ingredient).isEmpty()) {
                  ItemStack output = brewResult(world, input, ingredient);
                  if (owner == null || !SkillTrees.canBrew(RpMod.hero(owner), output)) {
                     return false;
                  }
               }
            }
         }

         return true;
      }
   }

   public static boolean craft(ServerLevel world, BlockPos pos) {
      ServerPlayer owner = operator(world, pos);
      if (owner != null && Gameplay.require(owner, Profession.MINER, null, 0, false)) {
         if (world.getBlockEntity(pos) instanceof CrafterBlockEntity crafter) {
            CraftingInput var5 = crafter.asCraftInput();
            return CrafterBlock.getPotentialResults(world, var5)
               .map(recipe -> Menus.recipe(owner, ((CraftingRecipe)recipe.value()).assemble(var5)))
               .orElse(true);
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static boolean dispense(ServerLevel world, BlockPos pos) {
      ServerPlayer owner = operator(world, pos);
      if (owner != null && Gameplay.require(owner, Profession.MINER, null, 0, false)) {
         if (!(world.getBlockEntity(pos) instanceof DispenserBlockEntity dispenser)) {
            return false;
         } else {
            for (int var6 = 0; var6 < dispenser.getContainerSize(); var6++) {
               ItemStack item = dispenser.getItem(var6);
               if (!item.isEmpty()) {
                  if (item.has(DataComponents.EQUIPPABLE) || item.has(DataComponents.POTION_CONTENTS)) {
                     return false;
                  }

                  if (!Gameplay.allow(owner, Gameplay.equipmentRule(owner, item, Equipment.Action.USE, false), false)) {
                     return false;
                  }

                  if (Equipment.path(item).endsWith("_banner") && !Gameplay.require(owner, Profession.CARTOGRAPHER, null, 0, false)) {
                     return false;
                  }

                  if (item.is(Items.SHEARS) && !Gameplay.require(owner, Profession.FARMER, null, 0, false)) {
                     return false;
                  }
               }
            }

            return true;
         }
      } else {
         return false;
      }
   }

   public static void stampBrew(ServerLevel world, BlockPos pos, List<ItemStack> inventory) {
      ServerPlayer player = operator(world, pos);
      if (player != null && !player.isCreative() && !player.isSpectator()) {
         ItemStack ingredient = inventory.get(3);
         

         for (int slot = 0; slot < 3; slot++) {
            ItemStack input = inventory.get(slot);
            if (!input.isEmpty() && !brewResult(world, input, ingredient).isEmpty()) {
               ItemStack brewed = brewResult(world, input, ingredient);
               if (!ItemStack.isSameItemSameComponents(input, brewed)) {
                  BREW_STAMPS.get().put(slot, RpMod.hero(player).id + "/" + UUID.randomUUID());
               }
            }
         }
      }
   }

   public static void startBrewStamp(ServerLevel world, BlockPos pos, List<ItemStack> inventory) {
      BREW_STAMPS.get().clear();
      stampBrew(world, pos, inventory);
   }

   public static boolean saveIngredient(ServerLevel world, BlockPos pos, ItemStack ingredient) {
      ServerPlayer owner = operator(world, pos);
      return owner != null
         && !owner.isCreative()
         && (ingredient.getItem().getCraftingRemainder() == null)
         && owner.getRandom().nextInt(100) < 5 * SkillTrees.step(SkillTrees.rank(RpMod.hero(owner), Profession.ALCHEMIST, 1), 31, 4);
   }

   public static void finishBrewStamp(ServerLevel world, BlockPos pos, List<ItemStack> inventory) {
      ServerPlayer owner = operator(world, pos);
      if (owner != null && BREW_STAMPS.get().size() == 3 && SkillTrees.rank(RpMod.hero(owner), Profession.ALCHEMIST, 1) == 35) {
         ItemStack middle = inventory.get(1);
         if (middle.getCount() == 1) {
            middle.set(DataComponents.MAX_STACK_SIZE, 2);
            middle.setCount(2);
         }
      }

      BREW_STAMPS.get().forEach((slot, stamp) -> {
         ItemStack item = inventory.get(slot);
         CompoundTag custom = ((CustomData)item.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)).copyTag();
         custom.putString("personageBrew", stamp);
         item.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
      });
      BREW_STAMPS.remove();
   }

   public static void takeBrew(ServerPlayer player, ItemStack stack) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && !player.isCreative() && !player.isSpectator() && hero.has(Profession.ALCHEMIST)) {
         CustomData component = (CustomData)stack.get(DataComponents.CUSTOM_DATA);
         if (component != null) {
            CompoundTag custom = component.copyTag();
            String stamp = custom.getString("personageBrew").orElse("");
            if (stamp.startsWith(hero.id + "/")) {
               RpData data = RpMod.data(player);
               if (data.redeemedBrews.add(stamp)) {
                  custom.remove("personageBrew");
                  if (custom.isEmpty()) {
                     stack.remove(DataComponents.CUSTOM_DATA);
                  } else {
                     stack.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
                  }

                  data.mark("brewed potion claimed");
                  XpActions.brewed(player, stack);
               }
            }
         }
      }
   }
}
