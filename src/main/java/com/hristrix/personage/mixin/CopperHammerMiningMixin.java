package com.hristrix.personage.mixin;

import com.hristrix.personage.gameplay.HammerItems;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayerGameMode.class)
abstract class CopperHammerMiningMixin {
   @Shadow
   @Final
   protected ServerPlayer player;
   @Unique
   private boolean personage$hammerSweep;
   @Unique
   private BlockPos personage$hammerTarget;
   @Unique
   private Direction personage$hammerSide;

   @Shadow
   public abstract boolean destroyBlock(BlockPos var1);

   @Inject(method = "handleBlockBreakAction", at = @At("HEAD"))
   private void personage$rememberFace(BlockPos pos, Action action, Direction side, int height, int sequence, CallbackInfo callback) {
      if (action == Action.START_DESTROY_BLOCK) {
         this.personage$hammerTarget = HammerItems.isCopper(this.player.getMainHandItem()) ? pos.immutable() : null;
         this.personage$hammerSide = side;
      } else if (action == Action.ABORT_DESTROY_BLOCK && pos.equals(this.personage$hammerTarget)) {
         this.personage$hammerTarget = null;
      }
   }

   @WrapMethod(method = "destroyBlock")
   private boolean personage$mineCopperArea(BlockPos pos, Operation<Boolean> original) {
      ItemStack tool = this.player.getMainHandItem();
      if (!this.personage$hammerSweep && HammerItems.isCopper(tool) && !this.player.isShiftKeyDown() && !this.player.isCreative()) {
         ServerLevel world = this.player.level();
         BlockState center = world.getBlockState(pos);
         if (center.is(BlockTags.MINEABLE_WITH_PICKAXE) && tool.isCorrectToolForDrops(center)) {
            Axis normal;
            if (pos.equals(this.personage$hammerTarget)) {
               normal = this.personage$hammerSide.getAxis();
               this.personage$hammerTarget = null;
            } else {
               HitResult target = this.player.pick(this.player.blockInteractionRange(), 1.0F, false);
               if (!(target instanceof BlockHitResult hit) || target.getType() != Type.BLOCK || !hit.getBlockPos().equals(pos)) {
                  return (Boolean)original.call(new Object[]{pos});
               }

               normal = hit.getDirection().getAxis();
            }

            if (!(Boolean)original.call(new Object[]{pos})) {
               return false;
            } else {
               this.personage$hammerSweep = true;

               try {
                  for (int a = -1; a <= 1; a++) {
                     for (int b = -1; b <= 1; b++) {
                        if (a != 0 || b != 0) {
                           if (this.player.getMainHandItem() != tool || tool.isEmpty()) {
                              return true;
                           }

                           BlockPos next = normal == Axis.X ? pos.offset(0, a, b) : (normal == Axis.Y ? pos.offset(a, 0, b) : pos.offset(a, b, 0));
                           if (this.player.isWithinBlockInteractionRange(next, 0.0)
                              && world.mayInteract(this.player, next)
                              && world.getWorldBorder().isWithinBounds(next)) {
                              BlockState state = world.getBlockState(next);
                              if (!state.hasBlockEntity()
                                 && state.is(BlockTags.MINEABLE_WITH_PICKAXE)
                                 && tool.isCorrectToolForDrops(state)
                                 && !(state.getDestroySpeed(world, next) < 0.0F)) {
                                 this.destroyBlock(next);
                              }
                           }
                        }
                     }
                  }
               } finally {
                  this.personage$hammerSweep = false;
               }

               return true;
            }
         } else {
            return (Boolean)original.call(new Object[]{pos});
         }
      } else {
         return (Boolean)original.call(new Object[]{pos});
      }
   }
}
