package com.hristrix.personage.api;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;

public interface DungeonXpApi {
   int VERSION = 1;

   static DungeonXpApi get(MinecraftServer server, int expectedMajor) {
      if (expectedMajor != 1) {
         throw new IllegalArgumentException("Expected dungeon XP API " + expectedMajor + ", available 1");
      } else {
         return RpApi.get(server, 1).dungeons();
      }
   }

   DungeonXpApi.Registration register(UUID var1, Identifier var2, int var3, Set<UUID> var4);

   DungeonXpApi.Completion complete(UUID var1, Set<UUID> var2);

   DungeonXpApi.Status abort(UUID var1, String var2);

   public static enum AwardStatus {
      QUEUED,
      ALREADY_QUEUED,
      CHARACTER_INACTIVE,
      AT_LEVEL_CAP;
   }

   public record Completion(DungeonXpApi.Status status, Map<UUID, DungeonXpApi.Receipt> receiptsByCharacter) {
   }

   public record Receipt(DungeonXpApi.AwardStatus status, int reward, int queued) {
   }

   public record Registration(DungeonXpApi.Status status, Map<UUID, UUID> charactersByAccount) {
   }

   public static enum Status {
      REGISTERED,
      COMPLETED,
      ABORTED,
      INVALID,
      CONFLICT,
      UNKNOWN_RUN,
      RETRYABLE_FAILURE;
   }
}
