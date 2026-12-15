package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Block.class)
abstract class FortuneLootMixin {
   @WrapMethod(
      method = "getDrops(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/BlockEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemInstance;)Ljava/util/List;"
   )
   private static List<ItemStack> personage$fortune(
      BlockState state, ServerLevel world, BlockPos pos, BlockEntity block, Entity breaker, ItemInstance tool, Operation<List<ItemStack>> original
   ) {
      // Vanilla only passes ItemStacks here (Block.dropResources); other mods may pass an immutable template.
      ItemStack stack = tool instanceof ItemStack held ? held : tool instanceof ItemStackTemplate template ? template.create() : null;
      ItemInstance lootTool = breaker instanceof ServerPlayer player && stack != null ? StatPassives.miningLootTool(world, state, player, stack) : tool;
      List<ItemStack> result = (List<ItemStack>)original.call(new Object[]{state, world, pos, block, breaker, lootTool});
      return breaker instanceof ServerPlayer playerx
         ? StatPassives.cropLoot(playerx, state, StatPassives.emeraldLoot(playerx, world, pos, state, result))
         : result;
   }
}
