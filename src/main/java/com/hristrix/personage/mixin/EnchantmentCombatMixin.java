package com.hristrix.personage.mixin;

import com.hristrix.personage.ability.StatPassives;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentTarget;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EnchantmentHelper.class)
abstract class EnchantmentCombatMixin {
   @WrapMethod(method = "modifyKnockback")
   private static float rp$cavalry(ServerLevel world, ItemStack weapon, Entity target, DamageSource source, float base, Operation<Float> original) {
      if (source.getEntity() instanceof ServerPlayer player) {
         if (source.getDirectEntity() instanceof AbstractArrow && weapon.is(Items.BOW)) {
            weapon = StatPassives.combatEnchant(player, weapon, Enchantments.PUNCH, StatPassives.cavalryKnockback(player, true));
         } else if (source.is(DamageTypes.PLAYER_ATTACK) && !weapon.isEmpty()) {
            weapon = StatPassives.combatEnchant(player, weapon, Enchantments.KNOCKBACK, StatPassives.cavalryKnockback(player, false));
         }
      }

      return (Float)original.call(new Object[]{world, weapon, target, source, base});
   }

   @WrapMethod(method = "processProjectileSpread")
   private static float rp$spread(ServerLevel world, ItemStack weapon, Entity user, float spread, Operation<Float> original) {
      if (user instanceof ServerPlayer player && weapon.is(Items.CROSSBOW) && StatPassives.warriorMultishot(player)) {
         weapon = StatPassives.combatEnchant(player, weapon, Enchantments.MULTISHOT, 1);
      }

      return (Float)original.call(new Object[]{world, weapon, user, spread});
   }

   @WrapOperation(
      method = "lambda$doPostAttackEffectsWithItemSourceOnBreak$0",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/world/item/enchantment/Enchantment;doPostAttack(Lnet/minecraft/server/level/ServerLevel;ILnet/minecraft/world/item/enchantment/EnchantedItemInUse;Lnet/minecraft/world/item/enchantment/EnchantmentTarget;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;)V"
      )
   )
   private static void rp$thornsOnce(
      Enchantment enchantment,
      ServerLevel world,
      int level,
      EnchantedItemInUse context,
      EnchantmentTarget type,
      Entity target,
      DamageSource damage,
      Operation<Void> original
   ) {
      if (!(
         target instanceof ServerPlayer player
            && StatPassives.smithThorns(player) > 0
            && enchantment == world.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.THORNS).value()
      )) {
         original.call(new Object[]{enchantment, world, level, context, type, target, damage});
      }
   }

   @WrapMethod(
      method = "doPostAttackEffectsWithItemSourceOnBreak(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/item/ItemStack;Ljava/util/function/Consumer;)V"
   )
   private static void rp$combinedThorns(
      ServerLevel world, Entity target, DamageSource damage, ItemStack weapon, Consumer<ItemStack> onBreak, Operation<Void> original
   ) {
      original.call(new Object[]{world, target, damage, weapon, onBreak});
      if (target instanceof ServerPlayer player && !damage.is(DamageTypes.THORNS) && damage.getEntity() != null) {
         StatPassives.applySmithThorns(world, player, damage);
      }
   }
}
