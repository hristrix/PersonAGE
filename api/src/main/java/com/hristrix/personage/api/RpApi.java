package com.hristrix.personage.api;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public interface RpApi {
   String PROVIDER_ENTRYPOINT = "personage:api";
   int VERSION = 1;

   static Optional<RpApi> find(MinecraftServer server, int expectedMajor) {
      Objects.requireNonNull(server, "server");
      if (!server.isSameThread()) {
         throw new IllegalStateException("Use the Minecraft server thread");
      } else if (expectedMajor != 1) {
         return Optional.empty();
      } else {
         for (RpApi.Provider provider : FabricLoader.getInstance().getEntrypoints("personage:api", RpApi.Provider.class)) {
            Optional<RpApi> api = provider.connect(server, expectedMajor);
            if (api.isPresent()) {
               return api;
            }
         }

         return Optional.empty();
      }
   }

   static RpApi get(MinecraftServer server, int expectedMajor) {
      return find(server, expectedMajor)
         .orElseThrow(() -> new IllegalStateException("PersonAGE API " + expectedMajor + " has no active provider for this server"));
   }

   Optional<RpApi.Character> character(UUID var1);

   Optional<RpApi.Town> town(UUID var1);

   List<RpApi.Town> towns();

   boolean foundTown(ServerPlayer var1, String var2, String var3);

   boolean inviteToTown(ServerPlayer var1, ServerPlayer var2);

   boolean acceptTownInvite(ServerPlayer var1, String var2);

   boolean transferConsul(ServerPlayer var1, String var2);

   boolean voteForConsul(ServerPlayer var1, String var2);

   boolean kickFromTown(ServerPlayer var1, String var2);

   boolean leaveTown(ServerPlayer var1);

   Map<RpApi.XpSource, RpApi.Xp> xp(UUID var1);

   int levelThreshold(int var1);

   int enqueueXp(ServerPlayer var1, RpApi.XpSource var2, int var3);

   int claimXp(ServerPlayer var1, RpApi.XpSource var2);

   boolean spendPoint(ServerPlayer var1, RpApi.Stat var2);

   default boolean grantMainStatPoint(ServerPlayer player) {
      return false;
   }

   default boolean refundMainStatPoints(ServerPlayer player) {
      return false;
   }

   List<RpApi.Zone> zones(RpApi.ZoneKind var1);

   void putZone(RpApi.Zone var1);

   boolean removeZone(RpApi.ZoneKind var1, String var2);

   void registerRules(Identifier var1, RpApi.Rules var2);

   void registerQuest(RpApi.CustomQuest var1);

   List<RpApi.QuestProgress> quests(UUID var1);

   boolean selectQuest(ServerPlayer var1, String var2, boolean var3);

   void progressQuest(ServerPlayer var1, Identifier var2, int var3);

   DungeonXpApi dungeons();

   /** Id of the main class, for example {@code personage:warrior}. Unlike {@link Character#primary} it also covers add-on classes. */
   default Optional<Identifier> primaryClass(UUID accountId) {
      return Optional.empty();
   }

   default Optional<Identifier> secondaryClass(UUID accountId) {
      return Optional.empty();
   }

   /**
    * Rank in the active skill tree of a class, or 0 if the player does not have the class or has not entered the path.
    *
    * @param lane 0 for the shared skills, 1 for the upper path, 2 for the lower path
    * @see com.hristrix.personage.api.content.SkillTree
    */
   default int skillRank(ServerPlayer player, Identifier characterClass, int lane) {
      return 0;
   }

   /** {@code primary} and {@code secondary} are {@code null} for add-on classes; use {@link RpApi#primaryClass}. */
   public record Character(
      UUID accountId,
      UUID id,
      String name,
      int height,
      RpApi.Role primary,
      RpApi.Role secondary,
      boolean ranged,
      int xp,
      int level,
      int mainPoints,
      int tradePoints,
      Map<RpApi.Stat, Integer> stats,
      UUID townId
   ) {
      public Character(
         UUID accountId,
         UUID id,
         String name,
         int height,
         RpApi.Role primary,
         RpApi.Role secondary,
         boolean ranged,
         int xp,
         int level,
         int mainPoints,
         int tradePoints,
         Map<RpApi.Stat, Integer> stats,
         UUID townId
      ) {
         stats = Map.copyOf(stats);
         this.accountId = accountId;
         this.id = id;
         this.name = name;
         this.height = height;
         this.primary = primary;
         this.secondary = secondary;
         this.ranged = ranged;
         this.xp = xp;
         this.level = level;
         this.mainPoints = mainPoints;
         this.tradePoints = tradePoints;
         this.stats = stats;
         this.townId = townId;
      }
   }

   public record CustomQuest(Identifier id, RpApi.Role role, Identifier objective, String label, int goal, int reward) {
   }

   public static enum Decision {
      DEFAULT,
      ALLOW,
      DENY;
   }

   public static enum ItemAction {
      MELEE,
      MINE,
      RANGED,
      ROCKET,
      RIPTIDE,
      ARMOR,
      USE,
      FISH,
      TOTEM;
   }

   public record ItemCheck(ServerPlayer player, Identifier item, RpApi.ItemAction action, boolean area) {
   }

   public record PermissionCheck(ServerPlayer player, RpApi.Requirement requirement) {
   }

   public interface Provider {
      Optional<RpApi> connect(MinecraftServer var1, int var2);
   }

   public record QuestProgress(String id, String label, int progress, int goal, boolean accepted, boolean complete) {
   }

   public record Requirement(RpApi.Role role, RpApi.Stat stat, int points) {
   }

   public record Reward(ServerPlayer player, RpApi.XpSource source, String activity, String detail, int tier) {
   }

   public static enum Role {
      WARRIOR,
      SMITH,
      BUILDER,
      FARMER,
      ENCHANTER,
      ALCHEMIST,
      CARTOGRAPHER,
      MERCHANT,
      NOBLE,
      BARD;
   }

   public interface Rules {
      default int dailyXpCap(RpApi.XpSource source, int current) {
         return current;
      }

      default int reward(RpApi.Reward event, int current) {
         return current;
      }

      default RpApi.Requirement itemRequirement(RpApi.ItemCheck event, RpApi.Requirement current) {
         return current;
      }

      default RpApi.Decision permission(RpApi.PermissionCheck event) {
         return RpApi.Decision.DEFAULT;
      }
   }

   public static enum Stat {
      STR,
      AGI,
      VIT,
      WIT,
      SMI,
      ENC,
      ALC,
      ENE;
   }

   public record Town(UUID id, String name, String color, UUID consulId, Set<UUID> members) {
      public Town(UUID id, String name, String color, UUID consulId, Set<UUID> members) {
         members = Set.copyOf(members);
         this.id = id;
         this.name = name;
         this.color = color;
         this.consulId = consulId;
         this.members = members;
      }
   }

   public record Xp(int earnedToday, int dailyCap, int pending, int pendingStarterBonus) {
   }

   public static enum XpSource {
      QUEST,
      JOB,
      MINING,
      PLAYTIME,
      DUNGEON;
   }

   public record Zone(
      RpApi.ZoneKind kind, String name, Identifier dimension, int x1, int y1, int z1, int x2, int y2, int z2, boolean hardcore, boolean totems
   ) {
   }

   public static enum ZoneKind {
      DUNGEON,
      BUILD_SITE,
      LANDMARK;
   }
}
