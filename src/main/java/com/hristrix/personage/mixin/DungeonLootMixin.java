package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.Gameplay;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(LootTable.class)
abstract class DungeonLootMixin {
   @WrapMethod(method = "getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;JLjava/util/function/Consumer;)V")
   private void rp$dungeon(LootParams loot, long seed, Consumer<ItemStack> sink, Operation<Void> original) {
      Vec3 origin = (Vec3)loot.contextMap().get(LootContextParams.ORIGIN);
      if (origin != null && Gameplay.isDungeon(loot.getLevel(), BlockPos.containing(origin))) {
         original.call(new Object[]{loot, seed, (Consumer<ItemStack>)stack -> {
            if (!stack.is(Items.GLOWSTONE_DUST)) {
               sink.accept(stack);
            }
         }});
      } else {
         original.call(new Object[]{loot, seed, sink});
      }
   }
}
