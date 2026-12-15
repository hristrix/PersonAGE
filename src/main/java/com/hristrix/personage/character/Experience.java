package com.hristrix.personage.character;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.integration.RpService;
import com.hristrix.personage.text.RpText;
import java.io.IOException;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

public final class Experience {
   static final boolean UNCAPPED_XP = true;
   static final int QUEST_LIMIT = 5;
   static final int DAILY_BASE = 22040;
   static final int DAILY_STARTER = 18895;
   static final int PLAY_LIMIT = 14400;
   private static final Map<UUID, Experience.Presence> PRESENCE = new HashMap<>();

   private Experience() {
   }

   public static Experience.Day day(RpData data, UUID account) {
      Experience.Day day = data.account(account).xpDay;
      day.at(System.currentTimeMillis());
      return day;
   }

   public static int queue(RpData.Hero hero, Experience.Day day, Experience.Source source, int requested) {
      return queue(hero, day, source, requested, 0);
   }

   public static int scaledAward(int amount) {
      return Math.clamp((long)amount * RpConfig.get().xpMultiplier(), 0, Integer.MAX_VALUE);
   }

   private static int queue(RpData.Hero hero, Experience.Day day, Experience.Source source, int requested, int limit) {
      int effectiveXp = hero.xp + hero.experience.queued();
      int room = hero.experience.room(hero.xp);
      int already = day.earned.getOrDefault(source, 0);
      int allowed = limit == 0 ? room : Math.min(room, Math.max(0, limit - already));
      int base = Math.clamp((long)scaledAward(requested), 0, allowed);
      if (base == 0) {
         return 0;
      } else {
         day.earned.merge(source, base, Integer::sum);
         int bonus = 0;
         int starterCap = Progression.threshold(RpConfig.get().starterBonusMaxLevel());
         if (source != Experience.Source.DUNGEON && effectiveXp + base < starterCap) {
            day.starterBase += base;
            int entitlement = (int)(day.starterBase * 18895L / 22040L);
            bonus = Math.min(entitlement - day.starterEarned, starterCap - effectiveXp - base);
            if (bonus > 0) {
               day.starterEarned += bonus;
               hero.experience.starter.merge(source, bonus, Integer::sum);
            }
         }

         hero.experience.pending.merge(source, base + bonus, Integer::sum);
         return base;
      }
   }

   public static int limit(RpData data, Experience.Source source) {
      return 0;
   }

   public static int reward(ServerPlayer player, Experience.Source source, String activity, String detail, int amount) {
      RpService api = RpMod.data(player).api;
      return api == null ? amount : api.reward(player, source, activity, detail, 0, amount);
   }

   public static int earn(ServerPlayer player, Experience.Source source, int amount) {
      RpData.Hero hero = RpMod.hero(player);
      return hero != null && !player.isCreative() && !player.isSpectator() ? enqueue(RpMod.data(player), player.getUUID(), hero, source, amount) : 0;
   }

   public static int enqueue(RpData data, UUID account, RpData.Hero hero, Experience.Source source, int amount) {
      int base = queue(hero, day(data, account), source, amount, limit(data, source));
      if (base != 0) {
         data.mark("pending " + source);
      }

      return base;
   }

   public static int claim(ServerPlayer player, Experience.Source source) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero == null) {
         return 0;
      } else {
         Experience.Ledger ledger = hero.experience;
         int amount = ledger.pending.getOrDefault(source, 0);
         int starter = ledger.starter.getOrDefault(source, 0);
         if (amount <= 0) {
            return 0;
         } else {
            RpData data = RpMod.data(player);
            int beforeXp = hero.xp;
            int beforeLevel = hero.level();
            int granted = Math.min(amount, Progression.threshold(50) - beforeXp);
            ledger.pending.remove(source);
            ledger.starter.remove(source);
            hero.xp += granted;
            data.mark("claimed " + source);

            try {
               data.save();
            } catch (IOException var11) {
               hero.xp = beforeXp;
               ledger.pending.put(source, amount);
               if (starter > 0) {
                  ledger.starter.put(source, starter);
               }

               RpMod.LOG.error("Unable to persist XP claim", var11);
               RpMod.sync(player, RpText.tr("personage.xp.save_failed"));
               return 0;
            }

            RpText text = hero.level() > beforeLevel
               ? RpText.tr("personage.xp.claimed_level", granted, source.text(), hero.level())
               : RpText.tr("personage.xp.claimed", granted, source.text());
            player.sendSystemMessage(text.component());
            RpMod.sync(player, text);
            return granted;
         }
      }
   }

   public static void touch(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && !player.isCreative() && !player.isSpectator()) {
         long now = System.currentTimeMillis();
         Experience.Presence last = PRESENCE.get(player.getUUID());
         long check = last != null && last.character.equals(hero.id) ? last.lastCheck : now;
         PRESENCE.put(player.getUUID(), new Experience.Presence(hero.id, now, check));
      }
   }

   public static boolean active(ServerPlayer player, long now) {
      Experience.Presence presence = PRESENCE.get(player.getUUID());
      RpData.Hero hero = RpMod.hero(player);
      return presence != null
         && hero != null
         && presence.character.equals(hero.id)
         && !player.isCreative()
         && !player.isSpectator()
         && player.isAlive()
         && now - presence.lastAction < RpConfig.get().idleAfterMillis();
   }

   public static void tick(ServerPlayer player) {
      long now = System.currentTimeMillis();
      if (active(player, now)) {
         Experience.Presence presence = PRESENCE.get(player.getUUID());
         if (now - presence.lastCheck >= 1000L) {
            PRESENCE.put(player.getUUID(), new Experience.Presence(presence.character, presence.lastAction, now));
            RpData data = RpMod.data(player);
            Experience.Day day = day(data, player.getUUID());
            day.activeSeconds++;
            data.mark("active playtime");
            if (day.activeSeconds % RpConfig.get().playtimeRewardIntervalSeconds() == 0) {
               earn(player, Experience.Source.PLAYTIME, reward(player, Experience.Source.PLAYTIME, "time", "", RpConfig.get().playtimeReward()));
            }
         }
      }
   }

   public static void disconnect(UUID account) {
      PRESENCE.remove(account);
   }

   public static final class Day {
      public long date = Long.MIN_VALUE;
      public EnumMap<Experience.Source, Integer> earned = new EnumMap<>(Experience.Source.class);
      int starterBase;
      int starterEarned;
      public int questsCompleted;
      public int activeSeconds;
      int emeraldRefunds;
      public Set<String> marks = new HashSet<>();

      void at(long now) {
         ZonedDateTime local = Instant.ofEpochMilli(now).atZone(RpConfig.get().zone());
         long key = local.toLocalDate().minusDays(local.getHour() < RpConfig.get().dayResetHour() ? 1L : 0L).toEpochDay();
         if (this.date < key) {
            this.date = key;
            this.earned.clear();
            this.marks.clear();
            this.starterBase = 0;
            this.starterEarned = 0;
            this.questsCompleted = 0;
            this.activeSeconds = 0;
            this.emeraldRefunds = 0;
         }
      }
   }

   public static final class Ledger {
      public EnumMap<Experience.Source, Integer> pending = new EnumMap<>(Experience.Source.class);
      public EnumMap<Experience.Source, Integer> starter = new EnumMap<>(Experience.Source.class);

      int queued() {
         return this.pending.values().stream().mapToInt(Integer::intValue).sum();
      }

      public int room(int xp) {
         return Math.max(0, Progression.threshold(50) - xp - this.queued());
      }
   }

   private record Presence(UUID character, long lastAction, long lastCheck) {
   }

   public static enum Source {
      QUEST("Quest", 12000),
      JOB("Job", 4000),
      MINING("Mining", 3000),
      PLAYTIME("Playtime", 3040),
      DUNGEON("Dungeon", 0);

      public final String label;
      public final int limit;

      private Source(String label, int limit) {
         this.label = label;
         this.limit = limit;
      }

      public RpText text() {
         return RpText.tr("personage.xp_source." + this.name().toLowerCase(java.util.Locale.ROOT));
      }
   }

   public record XpRow(String source, RpText label, int earned, int limit, int pending, int starterPending) {
   }
}
