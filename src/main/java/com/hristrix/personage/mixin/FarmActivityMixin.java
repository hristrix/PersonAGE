package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.character.Experience;
import com.hristrix.personage.gameplay.XpActions;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(ServerPlayerGameMode.class)
abstract class FarmActivityMixin {
   @WrapMethod(method = "useItemOn")
   private InteractionResult personage$observe(
      ServerPlayer player, Level world, ItemStack held, InteractionHand hand, BlockHitResult hit, Operation<InteractionResult> original
   ) {
      BlockPos adjacent = hit.getBlockPos().relative(hit.getDirection());
      BlockState previous = world.getBlockState(adjacent);
      BlockPos target = hit.getBlockPos();
      BlockState before = world.getBlockState(target);
      int count = held.getCount();
      boolean boneMeal = held.is(Items.BONE_MEAL);
      InteractionResult result = (InteractionResult)original.call(new Object[]{player, world, held, hand, hit});
      if (boneMeal && result.consumesAction() && held.getCount() < count && StatPassives.saveBoneMeal(player)) {
         held.grow(1);
      }

      if (!result.consumesAction()) {
         return result;
      } else {
         BlockState planted = world.getBlockState(adjacent);
         if (previous == planted
            || !(planted.getBlock() instanceof CropBlock)
               && !planted.is(Blocks.PUMPKIN_STEM)
               && !planted.is(Blocks.MELON_STEM)
               && !planted.is(Blocks.NETHER_WART)) {
            if (before != world.getBlockState(target)) {
               Experience.touch(player);
            }
         } else {
            XpActions.farm(player, "plant", world.dimension().identifier() + "/" + adjacent.asLong());
         }

         return result;
      }
   }
}
