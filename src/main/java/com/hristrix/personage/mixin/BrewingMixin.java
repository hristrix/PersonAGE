package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.gameplay.Automation;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BrewingStandBlockEntity.class)
abstract class BrewingMixin {
    @Unique
    private static List<ItemStack> rp$inventory(BrewingStandBlockEntity stand) {
        return IntStream.range(0, stand.getContainerSize()).mapToObj(stand::getItem).toList();
    }

    @Inject(method = "serverTick", at = @At("HEAD"), cancellable = true)
    private static void personage$allow(ServerLevel world, BlockPos pos, BlockState state, BrewingStandBlockEntity stand, CallbackInfo callback) {
        if (!Automation.brew(world, pos, stand)) callback.cancel();
    }

    @ModifyConstant(method = "serverTick", constant = @Constant(floatValue = 400.0F))
    private static float rp$duration(float base, ServerLevel world, BlockPos pos, BlockState state, BrewingStandBlockEntity stand) {
        return StatPassives.brewingTicks(world, pos, (int)base);
    }

    @Inject(method = "doBrew", at = @At("HEAD"))
    private static void personage$before(ServerLevel world, BlockPos pos, BrewingStandBlockEntity stand, CallbackInfo callback) {
        Automation.startBrewStamp(world, pos, rp$inventory(stand));
    }

    @WrapOperation(method = "doBrew", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;shrink(I)V"))
    private static void rp$save(ItemStack ingredient, int amount, Operation<Void> original, ServerLevel world, BlockPos pos, BrewingStandBlockEntity stand) {
        if (!Automation.saveIngredient(world, pos, ingredient)) original.call(ingredient, amount);
    }

    @Inject(method = "doBrew", at = @At("RETURN"))
    private static void personage$after(ServerLevel world, BlockPos pos, BrewingStandBlockEntity stand, CallbackInfo callback) {
        Automation.finishBrewStamp(world, pos, rp$inventory(stand));
    }
}