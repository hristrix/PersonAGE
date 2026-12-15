package com.hristrix.personage.integration;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Experience;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.api.DungeonXpApi;
import com.hristrix.personage.api.DungeonXpApi.AwardStatus;
import com.hristrix.personage.api.DungeonXpApi.Completion;
import com.hristrix.personage.api.DungeonXpApi.Receipt;
import com.hristrix.personage.api.DungeonXpApi.Registration;
import com.hristrix.personage.api.DungeonXpApi.Status;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.BooleanSupplier;
import net.minecraft.resources.Identifier;

public final class DungeonBridge implements DungeonXpApi {
   private final BooleanSupplier serverThread;
   private final RpData data;

   DungeonBridge(BooleanSupplier serverThread, RpData data) {
      this.serverThread = serverThread;
      this.data = Objects.requireNonNull(data);
   }

   public Registration register(UUID runId, Identifier dungeonId, int tier, Set<UUID> accounts) {
      this.onServerThread();
      if (runId != null
         && dungeonId != null
         && tier >= 1
         && tier <= 10
         && accounts != null
         && !accounts.isEmpty()
         && !accounts.stream().anyMatch(Objects::isNull)) {
         DungeonBridge.Run existing = this.data.xpRuns.get(runId);
         if (existing == null) {
            DungeonBridge.Run run = new DungeonBridge.Run();
            run.dungeon = dungeonId.toString();
            run.tier = tier;
            run.roster = new LinkedHashMap<>();

            for (UUID account : accounts) {
               RpData.Hero hero = this.data.heroes.get(account);
               if (hero == null) {
                  return new Registration(Status.INVALID, Map.of());
               }

               run.roster.put(account, hero.id);
            }

            this.data.xpRuns.put(runId, run);
            if (!this.persist()) {
               this.data.xpRuns.remove(runId);
               return new Registration(Status.RETRYABLE_FAILURE, Map.of());
            } else {
               return new Registration(Status.REGISTERED, Map.copyOf(run.roster));
            }
         } else {
            boolean same = existing.tier == tier && existing.dungeon.equals(dungeonId.toString()) && existing.roster.keySet().equals(accounts);
            return new Registration(same ? existing.status : Status.CONFLICT, same ? Map.copyOf(existing.roster) : Map.of());
         }
      } else {
         return new Registration(Status.INVALID, Map.of());
      }
   }

   public Completion complete(UUID runId, Set<UUID> characters) {
      this.onServerThread();
      DungeonBridge.Run run = this.data.xpRuns.get(runId);
      if (run == null) {
         return new Completion(Status.UNKNOWN_RUN, Map.of());
      } else if (characters != null && run.roster.values().containsAll(characters)) {
         if (run.status == Status.COMPLETED) {
            if (!run.completed.equals(characters)) {
               return new Completion(Status.CONFLICT, Map.of());
            } else {
               LinkedHashMap<UUID, Receipt> original = new LinkedHashMap<>();
               run.receipts
                  .forEach(
                     (herox, receipt) -> original.put(
                        herox,
                        new Receipt(receipt.status() == AwardStatus.QUEUED ? AwardStatus.ALREADY_QUEUED : receipt.status(), receipt.reward(), receipt.queued())
                     )
                  );
               return new Completion(Status.COMPLETED, Map.copyOf(original));
            }
         } else if (run.status != Status.REGISTERED) {
            return new Completion(Status.CONFLICT, Map.of());
         } else {
            LinkedHashMap<UUID, Integer> prior = new LinkedHashMap<>();
            LinkedHashMap<UUID, Integer> priorEarned = new LinkedHashMap<>();
            int reward = run.tier * 1000;
            if (this.data.api != null) {
               reward = this.data.api.reward(null, Experience.Source.DUNGEON, "tier", run.dungeon, run.tier, reward);
            }

            int displayedReward = Experience.scaledAward(reward);

            for (Entry<UUID, UUID> entry : run.roster.entrySet()) {
               UUID account = entry.getKey();
               UUID character = entry.getValue();
               if (characters.contains(character)) {
                  RpData.Hero hero = this.data.heroes.get(account);
                  if (hero != null && hero.id.equals(character)) {
                     Experience.Day day = Experience.day(this.data, account);
                     prior.put(account, hero.experience.pending.getOrDefault(Experience.Source.DUNGEON, 0));
                     priorEarned.put(account, day.earned.getOrDefault(Experience.Source.DUNGEON, 0));
                     int queued = Experience.queue(hero, day, Experience.Source.DUNGEON, reward);
                     run.receipts.put(character, new Receipt(queued > 0 ? AwardStatus.QUEUED : AwardStatus.AT_LEVEL_CAP, displayedReward, queued));
                  } else {
                     run.receipts.put(character, new Receipt(AwardStatus.CHARACTER_INACTIVE, displayedReward, 0));
                  }
               }
            }

            run.completed = Set.copyOf(characters);
            run.status = Status.COMPLETED;
            if (!this.persist()) {
               prior.forEach((accountx, amount) -> restore(this.data.heroes.get(accountx).experience.pending, amount));
               priorEarned.forEach((accountx, amount) -> restore(Experience.day(this.data, accountx).earned, amount));
               run.status = Status.REGISTERED;
               run.completed = null;
               run.receipts.clear();
               return new Completion(Status.RETRYABLE_FAILURE, Map.of());
            } else {
               return new Completion(Status.COMPLETED, Map.copyOf(run.receipts));
            }
         }
      } else {
         return new Completion(Status.INVALID, Map.of());
      }
   }

   public Status abort(UUID runId, String reason) {
      this.onServerThread();
      DungeonBridge.Run run = this.data.xpRuns.get(runId);
      if (run == null) {
         return Status.UNKNOWN_RUN;
      } else if (run.status == Status.ABORTED) {
         return Status.ABORTED;
      } else if (run.status != Status.REGISTERED) {
         return Status.CONFLICT;
      } else {
         run.reason = reason == null ? "" : reason.substring(0, Math.min(256, reason.length()));
         run.status = Status.ABORTED;
         if (this.persist()) {
            return Status.ABORTED;
         } else {
            run.reason = null;
            run.status = Status.REGISTERED;
            return Status.RETRYABLE_FAILURE;
         }
      }
   }

   private boolean persist() {
      this.data.mark("dungeon API");

      try {
         this.data.save();
         return true;
      } catch (IOException var2) {
         RpMod.LOG.error("Unable to persist dungeon XP transaction", var2);
         return false;
      }
   }

   private static void restore(Map<Experience.Source, Integer> target, int amount) {
      if (amount == 0) {
         target.remove(Experience.Source.DUNGEON);
      } else {
         target.put(Experience.Source.DUNGEON, amount);
      }
   }

   private void onServerThread() {
      if (!this.serverThread.getAsBoolean()) {
         throw new IllegalStateException("Dungeon XP API must run on the Minecraft server thread");
      }
   }

   public static final class Run {
      String dungeon;
      int tier;
      Map<UUID, UUID> roster;
      Status status = Status.REGISTERED;
      Set<UUID> completed;
      Map<UUID, Receipt> receipts = new LinkedHashMap<>();
      String reason;
   }
}
