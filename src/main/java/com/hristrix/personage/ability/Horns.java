package com.hristrix.personage.ability;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.Gameplay;
import com.hristrix.personage.gameplay.XpActions;
import com.hristrix.personage.text.RpText;
import com.hristrix.personage.mixin.EntityFlagsAccess;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SynchedEntityData.DataValue;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.InstrumentComponent;

public final class Horns {
   private static final Map<MinecraftServer, Map<UUID, Horns.Pending>> PENDING = new WeakHashMap<>();
   private static final Map<MinecraftServer, Map<UUID, MobEffectInstance>> ABSORPTION = new WeakHashMap<>();
   private static final Map<MinecraftServer, List<Horns.Mark>> MARKS = new WeakHashMap<>();

   private Horns() {
   }

   public static InteractionResult activate(ServerPlayer player, ItemStack stack) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && hero.has(Profession.BARD)) {
         Horns.Horn horn = identify(player, stack);
         if (horn != null && !player.getCooldowns().isOnCooldown(stack)) {
            RpData data = RpMod.data(player);
            RpData.Account account = data.account(player.getUUID());
            long now = System.currentTimeMillis();
            long available = Math.max(account.hornGlobal, account.hornCooldowns.getOrDefault(horn.id, 0L));
            if (available > now) {
               player.sendOverlayMessage(Component.translatable("personage.horn.ready_in", (available - now + 999L) / 1000L));
               return InteractionResult.FAIL;
            } else {
               account.hornGlobal = now + globalCooldown(hero);
               account.hornCooldowns.put(horn.id, now + 1000L * adjustedCooldown(horn, hero.activeSkills()[1]));
               data.mark("horn cooldown");
               MinecraftServer server = RpMod.server(player);
               if (horn.cast == 0) {
                  perform(player, horn);
               } else {
                  PENDING.computeIfAbsent(server, ignore -> new HashMap<>()).put(player.getUUID(), new Horns.Pending(horn, server.getTickCount() + horn.cast));
                  player.sendOverlayMessage(Component.translatable("personage.horn.playing", horn.title()));
               }

               RpMod.sync(player, RpText.EMPTY);
               return InteractionResult.PASS;
            }
         } else {
            return InteractionResult.PASS;
         }
      } else {
         return InteractionResult.PASS;
      }
   }

   static long globalCooldown(RpData.Hero hero) {
      return 10000L - 500L * Math.clamp((long)(hero.activeSkills()[1] - 5), 0, 5);
   }

   public static int adjustedCooldown(Horns.Horn horn, int lane) {
      return (int)Math.ceil(horn.cooldown * (1.0 - 0.05 * Math.clamp((long)(lane - 10), 0, 5)));
   }

   public static String hornId(ItemStack stack, Provider registries) {
      if (registries == null) {
         return "";
      } else {
         InstrumentComponent instrument = (InstrumentComponent)stack.get(DataComponents.INSTRUMENT);
         return instrument == null
            ? ""
            : instrument.instrument().unwrapKey().map(key -> key.identifier().getPath().replaceFirst("_goat_horn$", "")).orElse("");
      }
   }

   public static List<String> tooltip(String id, int lane) {
      for (Horns.Horn horn : Horns.Horn.values()) {
         if (horn.id.equals(id)) {
            return List.of(
               Component.translatable("personage.horn.effect." + horn.id).getString(),
               Component.translatable("personage.horn.radius", horn.radius + 2 * Math.clamp((long)(lane - 15), 0, 4)).getString(),
               Component.translatable("personage.horn.cooldown", adjustedCooldown(horn, lane)).getString()
            );
         }
      }

      return List.of();
   }

   static Horns.Horn identify(ServerPlayer player, ItemStack stack) {
      InstrumentComponent instrument = (InstrumentComponent)stack.get(DataComponents.INSTRUMENT);
      if (instrument == null) {
         return null;
      } else {
         String id = instrument.instrument().unwrapKey().map(key -> key.identifier().getPath()).orElse("");

         for (Horns.Horn horn : Horns.Horn.values()) {
            if (id.equals(horn.id + "_goat_horn")) {
               return horn;
            }
         }

         return null;
      }
   }

   public static void interrupt(ServerPlayer player) {
      Map<UUID, Horns.Pending> pending = PENDING.get(RpMod.server(player));
      if (pending != null && pending.remove(player.getUUID()) != null) {
         player.sendOverlayMessage(Component.translatable("personage.horn.interrupted"));
      }
   }

   public static void tick(MinecraftServer server) {
      updateMarks(server);
      Map<UUID, MobEffectInstance> absorption = ABSORPTION.get(server);
      if (absorption != null && !absorption.isEmpty()) {
         absorption.entrySet().removeIf(entryx -> {
            ServerPlayer playerx = server.getPlayerList().getPlayer((UUID)entryx.getKey());
            if (playerx == null) {
               return true;
            } else if (playerx.getEffect(MobEffects.ABSORPTION) == entryx.getValue()) {
               return false;
            } else {
               StatPassives.modifier(playerx, Attributes.MAX_ABSORPTION, "bard_absorption", 0.0);
               playerx.setAbsorptionAmount(playerx.getAbsorptionAmount());
               return true;
            }
         });
      }

      Map<UUID, Horns.Pending> pending = PENDING.get(server);
      if (pending != null) {
         Iterator<Entry<UUID, Horns.Pending>> entries = pending.entrySet().iterator();

         while (entries.hasNext()) {
            Entry<UUID, Horns.Pending> entry = entries.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            Horns.Pending cast = entry.getValue();
            if (player == null
               || !player.isAlive()
               || RpMod.hero(player) == null
               || !player.isUsingItem()
               || identify(player, player.getUseItem()) != cast.horn) {
               entries.remove();
            } else if (server.getTickCount() >= cast.finishTick) {
               entries.remove();
               perform(player, cast.horn);
            }
         }
      }
   }

   private static void perform(ServerPlayer bard, Horns.Horn horn) {
      RpData.Hero bardHero = RpMod.hero(bard);
      int durationRank = SkillTrees.step(SkillTrees.rank(bardHero, Profession.BARD, 0), 6, 5);
      int powerRank = Math.min(5, SkillTrees.rank(bardHero, Profession.BARD, 0));
      int radius = horn.radius + 2 * Math.clamp((long)(bardHero.activeSkills()[1] - 15), 0, 4);
      boolean healer = bardHero.activeSkills()[1] == 20;
      boolean marshal = bardHero.activeSkills()[2] == 1;
      double duration = 1.0 + durationRank * 0.25;
      long now = System.currentTimeMillis();
      boolean effective = false;

      for (ServerPlayer target : RpMod.server(bard).getPlayerList().getPlayers()) {
         if (target.isAlive() && !target.isSpectator() && target.level() == bard.level() && !(bard.distanceToSqr(target) > radius * radius)) {
            RpData.Hero targetHero = RpMod.hero(target);
            if (targetHero != null) {
               boolean villageAlly = bardHero.village != null && bardHero.village.equals(targetHero.village);
               if (target == bard || villageAlly || bard.isAlliedTo(target) || Gameplay.sameExpedition(bard, target)) {
                  switch (horn) {
                     case SING:
                     case DREAM:
                        RpData.Account account = RpMod.data(target).account(target.getUUID());
                        if (account.lastHeal <= now - 20000L && !(target.getHealth() >= target.getMaxHealth())) {
                           float before = target.getHealth();
                           boolean pvp = CombatPassives.tagged(target);
                           double power = 1.0 + powerRank * 0.05 * (pvp ? 0.5 : 1.0);
                           if (target.getHealth() < target.getMaxHealth() * 0.3) {
                              power += SkillTrees.step(SkillTrees.rank(bardHero, Profession.BARD, 0), 11, 5) * 0.1 * (pvp ? 0.5 : 1.0);
                           }

                           target.heal((float)((horn == Horns.Horn.SING ? 2 : 6) * power + (healer ? (pvp ? 1 : 2) : 0)));
                           account.lastHeal = now;
                           RpMod.data(target).mark("bard heal");
                           effective |= target.getHealth() > before;
                           Gameplay.recordHeal(bard, target, target.getHealth() - before);
                        }
                        break;
                     case SEEK:
                        effective |= buff(target, MobEffects.SPEED, 160, duration, marshal ? 1 : 0, marshal);
                        break;
                     case PONDER:
                        effective |= buff(target, MobEffects.STRENGTH, 120, duration, marshal ? 1 : 0, marshal);
                        break;
                     case FEEL:
                        if (!target.hasEffect(MobEffects.ABSORPTION)) {
                           boolean applied = buff(target, MobEffects.ABSORPTION, 240, duration, healer ? 1 : 0, healer);
                           if (applied && powerRank > 0) {
                              float extra = target.getAbsorptionAmount() * powerRank * 0.05F * (CombatPassives.tagged(target) ? 0.5F : 1.0F);
                              StatPassives.modifier(target, Attributes.MAX_ABSORPTION, "bard_absorption", extra);
                              target.setAbsorptionAmount(target.getAbsorptionAmount() + extra);
                              ABSORPTION.computeIfAbsent(RpMod.server(bard), ignored -> new HashMap<>())
                                 .put(target.getUUID(), target.getEffect(MobEffects.ABSORPTION));
                           }

                           effective |= applied;
                        }
                        break;
                     case CALL:
                        if (target != bard) {
                           markBard(bard, target);
                           effective = true;
                        }
                        break;
                     case ADMIRE:
                        effective |= buff(target, MobEffects.RESISTANCE, 80, duration, healer ? 1 : 0, healer);
                        break;
                     case YEARN:
                        effective |= target.removeEffect(MobEffects.SLOWNESS);
                        effective |= buff(target, MobEffects.SPEED, 80, duration, marshal ? 2 : 1, marshal);
                  }
               }
            }
         }
      }

      if (effective) {
         XpActions.horn(bard, horn.id);
         int speed = SkillTrees.step(SkillTrees.rank(bardHero, Profession.BARD, 1), 16, 5);
         if (speed > 0 && CombatPassives.ready(bard, "bard_speed", 25)) {
            CombatPassives.effect(bard, MobEffects.SPEED, speed * 20, 0);
         }
      }

      bard.sendOverlayMessage(Component.translatable(effective ? "personage.horn.played" : "personage.horn.no_effect", horn.title()));
   }

   private static void markBard(ServerPlayer bard, ServerPlayer ally) {
      List<Horns.Mark> marks = MARKS.computeIfAbsent(RpMod.server(bard), ignored -> new ArrayList<>());
      marks.removeIf(mark -> mark.bard.equals(bard.getUUID()) && mark.ally.equals(ally.getUUID()));
      marks.add(new Horns.Mark(bard.getUUID(), ally.getUUID(), System.currentTimeMillis() + 10000L));
      sendGlow(bard, ally, true);
   }

   private static void updateMarks(MinecraftServer server) {
      List<Horns.Mark> marks = MARKS.get(server);
      if (marks != null && server.getTickCount() % 5 == 0) {
         long now = System.currentTimeMillis();
         marks.removeIf(mark -> {
            ServerPlayer bard = server.getPlayerList().getPlayer(mark.bard);
            ServerPlayer ally = server.getPlayerList().getPlayer(mark.ally);
            if (bard != null && ally != null && bard.level() == ally.level()) {
               boolean showing = now < mark.expires && bard.isAlive() && ally.isAlive();
               sendGlow(bard, ally, showing);
               return !showing;
            } else {
               return true;
            }
         });
      }
   }

   private static void sendGlow(ServerPlayer bard, ServerPlayer ally, boolean glowing) {
      EntityDataAccessor<Byte> flags = EntityFlagsAccess.rp$flags();
      byte value = (Byte)bard.getEntityData().get(flags);
      byte updated = glowing ? (byte)(value | 64) : value;
      ally.connection.send(new ClientboundSetEntityDataPacket(bard.getId(), List.of(DataValue.create(flags, updated))));
   }

   private static boolean buff(ServerPlayer target, Holder<MobEffect> effect, int base, double duration, int amplifier, boolean improved) {
      int pvp = (int)(base * (1.0 + (duration - 1.0) * 0.5));
      return CombatPassives.support(target, effect, (int)(base * duration), improved ? Math.min(pvp, 80) : pvp, amplifier);
   }

   public static enum Horn {
      SING("sing", 11, 30, 0, 8),
      SEEK("seek", 16, 35, 0, 10),
      PONDER("ponder", 22, 45, 0, 8),
      FEEL("feel", 26, 60, 0, 8),
      CALL("call", 32, 45, 0, 64),
      ADMIRE("admire", 38, 75, 0, 6),
      YEARN("yearn", 45, 90, 0, 8),
      DREAM("dream", 55, 120, 60, 6);

      public final String id;
      final int wit;
      final int cooldown;
      final int cast;
      final int radius;

      Component title() {
         return Component.translatable("instrument.minecraft." + this.id + "_goat_horn");
      }

      private Horn(String id, int wit, int cooldown, int cast, int radius) {
         this.id = id;
         this.wit = wit;
         this.cooldown = cooldown;
         this.cast = cast;
         this.radius = radius;
      }
   }

   private record Mark(UUID bard, UUID ally, long expires) {
   }

   private record Pending(Horns.Horn horn, int finishTick) {
   }
}
