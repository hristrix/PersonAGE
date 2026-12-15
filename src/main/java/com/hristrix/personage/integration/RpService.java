package com.hristrix.personage.integration;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.character.Progression;
import com.hristrix.personage.command.RpCommands;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.Equipment;
import com.hristrix.personage.quest.QuestCatalog;
import com.hristrix.personage.text.RpText;
import com.hristrix.personage.api.DungeonXpApi;
import com.hristrix.personage.api.RpApi;
import com.hristrix.personage.api.RpApi.Character;
import com.hristrix.personage.api.RpApi.CustomQuest;
import com.hristrix.personage.api.RpApi.Decision;
import com.hristrix.personage.api.RpApi.ItemAction;
import com.hristrix.personage.api.RpApi.ItemCheck;
import com.hristrix.personage.api.RpApi.PermissionCheck;
import com.hristrix.personage.api.RpApi.QuestProgress;
import com.hristrix.personage.api.RpApi.Requirement;
import com.hristrix.personage.api.RpApi.Reward;
import com.hristrix.personage.api.RpApi.Role;
import com.hristrix.personage.api.RpApi.Rules;
import com.hristrix.personage.api.RpApi.Stat;
import com.hristrix.personage.api.RpApi.Town;
import com.hristrix.personage.api.RpApi.Xp;
import com.hristrix.personage.api.RpApi.XpSource;
import com.hristrix.personage.api.RpApi.Zone;
import com.hristrix.personage.api.RpApi.ZoneKind;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.function.BiFunction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class RpService implements RpApi {
   private final MinecraftServer server;
   private final RpData data;
   private final DungeonXpApi dungeon;
   private final Map<Identifier, Rules> policies = new LinkedHashMap<>();
   private boolean evaluating;

   public RpService(MinecraftServer server, RpData data) {
      this.server = server;
      this.data = data;
      this.dungeon = new DungeonBridge(() -> {
         this.mutate();
         return true;
      }, data);
   }

   private void check() {
      if (!this.server.isSameThread() || RpMod.data(this.server) != this.data) {
         throw new IllegalStateException("RP API requires an active world on its owning server thread");
      }
   }

   private void mutate() {
      this.check();
      if (this.evaluating) {
         throw new IllegalStateException("RP policies must not modify state while a rule is being evaluated");
      }
   }

   private void player(ServerPlayer player) {
      this.mutate();
      if (RpMod.server(player) != this.server || this.server.getPlayerList().getPlayer(player.getUUID()) != player) {
         throw new IllegalArgumentException("Expected an online player from this server");
      }
   }

   public Optional<Character> character(UUID accountId) {
      this.check();
      RpData.Hero hero = this.data.heroes.get(accountId);
      if (hero == null) {
         return Optional.empty();
      } else {
         EnumMap<Stat, Integer> stats = new EnumMap<>(Stat.class);

         for (Stat stat : Stat.values()) {
            stats.put(stat, stat.ordinal() < 4 ? hero.stat(Profession.Stat.valueOf(stat.name())) : 0);
         }

         return Optional.of(
            new Character(
               accountId,
               hero.id,
               hero.name,
               hero.height,
               role(hero.primary),
               role(hero.secondary),
               hero.ranged,
               hero.xp,
               hero.level(),
               hero.freePoints(true),
               hero.freePoints(false),
               stats,
               hero.village
            )
         );
      }
   }

   public Optional<Town> town(UUID townId) {
      this.check();
      RpData.Village town = this.data.villages.get(townId);
      return town != null && !town.disbanded ? Optional.of(snapshot(town)) : Optional.empty();
   }

   public List<Town> towns() {
      this.check();
      return this.data.villages.values().stream().filter(city -> !city.disbanded).map(RpService::snapshot).toList();
   }

   public boolean foundTown(ServerPlayer player, String name, String color) {
      this.player(player);
      return RpCommands.found(player, name, color) != 0;
   }

   public boolean inviteToTown(ServerPlayer consul, ServerPlayer target) {
      this.player(consul);
      this.player(target);
      return RpCommands.invite(consul, target) != 0;
   }

   public boolean acceptTownInvite(ServerPlayer player, String townName) {
      this.player(player);
      return RpCommands.accept(player, townName) != 0;
   }

   public boolean transferConsul(ServerPlayer consul, String characterName) {
      this.player(consul);
      return RpCommands.nominate(consul, characterName, true) != 0;
   }

   public boolean voteForConsul(ServerPlayer player, String characterName) {
      this.player(player);
      return RpCommands.nominate(player, characterName, false) != 0;
   }

   public boolean kickFromTown(ServerPlayer consul, String characterName) {
      this.player(consul);
      return RpCommands.kick(consul, characterName) != 0;
   }

   public boolean leaveTown(ServerPlayer player) {
      this.player(player);
      return RpCommands.leave(player) != 0;
   }

   private static Town snapshot(RpData.Village town) {
      return new Town(town.id, town.name, town.color, town.mayor, town.members);
   }

   public Map<XpSource, Xp> xp(UUID accountId) {
      this.check();
      RpData.Hero hero = this.data.heroes.get(accountId);
      if (hero == null) {
         return Map.of();
      } else {
         Experience.Day day = Experience.day(this.data, accountId);
         EnumMap<XpSource, Xp> result = new EnumMap<>(XpSource.class);

         for (Experience.Source source : Experience.Source.values()) {
            result.put(
               XpSource.valueOf(source.name()),
               new Xp(
                  day.earned.getOrDefault(source, 0),
                  Experience.limit(this.data, source),
                  hero.experience.pending.getOrDefault(source, 0),
                  hero.experience.starter.getOrDefault(source, 0)
               )
            );
         }

         return Map.copyOf(result);
      }
   }

   public int levelThreshold(int level) {
      this.check();
      return Progression.threshold(level);
   }

   public int enqueueXp(ServerPlayer player, XpSource source, int baseAmount) {
      this.player(player);
      if (source != XpSource.JOB && source != XpSource.MINING && source != XpSource.PLAYTIME) {
         throw new IllegalArgumentException("Use custom quests or DungeonXpApi for this source");
      } else if (baseAmount < 0) {
         throw new IllegalArgumentException("XP must be non-negative");
      } else {
         return Experience.earn(player, Experience.Source.valueOf(source.name()), baseAmount);
      }
   }

   public int claimXp(ServerPlayer player, XpSource source) {
      this.player(player);
      return Experience.claim(player, Experience.Source.valueOf(source.name()));
   }

   public boolean spendPoint(ServerPlayer player, Stat stat) {
      this.player(player);
      return stat.ordinal() < 4 && RpMod.point(player, Profession.Stat.valueOf(stat.name()));
   }

   public boolean grantMainStatPoint(ServerPlayer player) {
      this.player(player);
      RpData.Hero hero = this.data.heroes.get(player.getUUID());
      if (hero != null && hero.mainStatBudget() < 50 * Profession.Stat.values().length) {
         hero.bonusMainStatPoints++;
         if (!this.saveStatChange()) {
            hero.bonusMainStatPoints--;
            return false;
         } else {
            RpMod.sync(player, RpText.EMPTY);
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean refundMainStatPoints(ServerPlayer player) {
      this.player(player);
      RpData.Hero hero = this.data.heroes.get(player.getUUID());
      if (hero != null && !hero.points.values().stream().noneMatch(value -> value > 0)) {
         EnumMap<Profession.Stat, Integer> previous = hero.points;
         hero.points = new EnumMap<>(Profession.Stat.class);
         if (!this.saveStatChange()) {
            hero.points = previous;
            return false;
         } else {
            RpMod.sync(player, RpText.EMPTY);
            return true;
         }
      } else {
         return false;
      }
   }

   private boolean saveStatChange() {
      this.data.mark("main stat budget");

      try {
         this.data.save();
         return true;
      } catch (IOException var2) {
         RpMod.LOG.error("Could not save main stat change", var2);
         return false;
      }
   }

   public List<Zone> zones(ZoneKind kind) {
      this.check();
      return this.zoneMap(kind)
         .values()
         .stream()
         .map(
            zone -> new Zone(
               kind,
               zone.name(),
               Identifier.parse(zone.dimension()),
               zone.x1(),
               zone.y1(),
               zone.z1(),
               zone.x2(),
               zone.y2(),
               zone.z2(),
               zone.hardcore(),
               zone.totems()
            )
         )
         .toList();
   }

   public void putZone(Zone zone) {
      this.mutate();
      String name = Objects.requireNonNull(zone.name());
      if (!name.isBlank() && name.length() <= 128 && zone.x1() <= zone.x2() && zone.y1() <= zone.y2() && zone.z1() <= zone.z2()) {
         Map<String, RpData.Zone> zones = this.zoneMap(zone.kind());
         RpData.Zone previous = zones.put(
            name,
            new RpData.Zone(name, zone.dimension().toString(), zone.x1(), zone.y1(), zone.z1(), zone.x2(), zone.y2(), zone.z2(), zone.hardcore(), zone.totems())
         );
         this.saveZone(zones, name, previous);
      } else {
         throw new IllegalArgumentException("Expected a zone name and ordered inclusive bounds");
      }
   }

   public boolean removeZone(ZoneKind kind, String name) {
      this.mutate();
      Map<String, RpData.Zone> zones = this.zoneMap(kind);
      RpData.Zone previous = zones.remove(name);
      if (previous == null) {
         return false;
      } else {
         this.saveZone(zones, name, previous);
         return true;
      }
   }

   private Map<String, RpData.Zone> zoneMap(ZoneKind kind) {
      return switch (kind) {
         case DUNGEON -> this.data.zones;
         case BUILD_SITE -> this.data.buildSites;
         case LANDMARK -> this.data.landmarks;
         default -> throw new MatchException(null, null);
      };
   }

   private void saveZone(Map<String, RpData.Zone> zones, String name, RpData.Zone previous) {
      this.data.mark("API zone");

      try {
         this.data.save();
      } catch (IOException var5) {
         if (previous == null) {
            zones.remove(name);
         } else {
            zones.put(name, previous);
         }

         throw new UncheckedIOException(var5);
      }
   }

   public void registerRules(Identifier id, Rules rules) {
      this.mutate();
      if (this.policies.putIfAbsent(Objects.requireNonNull(id), Objects.requireNonNull(rules)) != null) {
         throw new IllegalArgumentException("Duplicate RP policy " + id);
      }
   }

   public void registerQuest(CustomQuest quest) {
      this.mutate();
      QuestCatalog.register(this.data, quest);
   }

   public List<QuestProgress> quests(UUID accountId) {
      this.check();
      RpData.Hero hero = this.data.heroes.get(accountId);
      if (hero == null) {
         return List.of();
      } else {
         QuestCatalog.Board board = QuestCatalog.board(this.data, hero, Experience.day(this.data, accountId).date);
         return QuestCatalog.view(this.data, board)
            .stream()
            .map(entry -> new QuestProgress(entry.id(), entry.label().server(), entry.progress(), entry.goal(), entry.accepted(), entry.complete()))
            .toList();
      }
   }

   public boolean selectQuest(ServerPlayer player, String questId, boolean accept) {
      this.player(player);
      return QuestCatalog.select(player, questId, accept);
   }

   public void progressQuest(ServerPlayer player, Identifier objective, int amount) {
      this.player(player);
      if (amount <= 0) {
         throw new IllegalArgumentException("Quest progress must be positive");
      } else {
         QuestCatalog.signal(player, QuestCatalog.Activity.CUSTOM, objective.toString(), amount);
      }
   }

   public DungeonXpApi dungeons() {
      this.check();
      return this.dungeon;
   }

   public boolean hasPolicies() {
      return !this.policies.isEmpty();
   }

   int cap(Experience.Source source) {
      return this.evaluate(
         source.limit, (rules, value) -> Math.clamp((long)rules.dailyXpCap(XpSource.valueOf(source.name()), value), 0, Progression.threshold(50))
      );
   }

   public int reward(ServerPlayer player, Experience.Source source, String activity, String detail, int tier, int amount) {
      if (this.policies.isEmpty()) {
         return amount;
      } else {
         Reward event = new Reward(player, XpSource.valueOf(source.name()), activity, detail, tier);
         return this.evaluate(
            amount, (rules, value) -> Math.clamp((long)rules.reward(event, value), source == Experience.Source.DUNGEON ? 1 : 0, Progression.threshold(50))
         );
      }
   }

   public Equipment.Rule equipment(ServerPlayer player, ItemStack stack, Equipment.Action action, boolean area, Equipment.Rule base) {
      if (!this.policies.isEmpty() && !stack.isEmpty()) {
         ItemCheck event = new ItemCheck(player, Identifier.parse(Equipment.id(stack)), ItemAction.valueOf(action.name()), area);
         Requirement start = base == null ? null : requirement(base.role(), base.stat(), base.threshold());
         Requirement result = this.evaluate(start, (rules, value) -> rules.itemRequirement(event, value));
         return result == null
            ? null
            : new Equipment.Rule(
               result.stat() != null && result.stat().ordinal() < 4 ? Profession.Stat.valueOf(result.stat().name()) : null,
               Math.max(0, result.points()),
               result.role() == null ? null : Profession.valueOf(result.role().name().equals("BUILDER") ? "MINER" : result.role().name())
            );
      } else {
         return base;
      }
   }

   public Decision permission(ServerPlayer player, Profession role, Profession.Stat stat, int points) {
      if (this.policies.isEmpty()) {
         return Decision.DEFAULT;
      } else {
         PermissionCheck event = new PermissionCheck(player, requirement(role, stat, points));
         return this.evaluate(Decision.DEFAULT, (rules, value) -> {
            if (value == Decision.DENY) {
               return value;
            } else {
               Decision next = Objects.requireNonNull(rules.permission(event));
               return next == Decision.DEFAULT ? value : next;
            }
         });
      }
   }

   private <T> T evaluate(T base, BiFunction<Rules, T, T> operation) {
      if (!this.evaluating && !this.policies.isEmpty()) {
         this.evaluating = true;

         Object var12;
         try {
            T result = base;

            for (Entry<Identifier, Rules> policy : this.policies.entrySet()) {
               try {
                  result = operation.apply(policy.getValue(), result);
               } catch (RuntimeException var10) {
                  RpMod.LOG.error("RP API policy {} failed", policy.getKey(), var10);
               }
            }

            var12 = result;
         } finally {
            this.evaluating = false;
         }

         return (T)var12;
      } else {
         return base;
      }
   }

   private static Requirement requirement(Profession role, Profession.Stat stat, int points) {
      return new Requirement(role(role), stat == null ? null : Stat.valueOf(stat.name()), points);
   }

   @Override
   public Optional<Identifier> primaryClass(UUID accountId) {
      this.check();
      RpData.Hero hero = this.data.heroes.get(accountId);
      return hero == null ? Optional.empty() : Optional.of(hero.primary.id());
   }

   @Override
   public Optional<Identifier> secondaryClass(UUID accountId) {
      this.check();
      RpData.Hero hero = this.data.heroes.get(accountId);
      return hero == null || hero.secondary == null ? Optional.empty() : Optional.of(hero.secondary.id());
   }

   @Override
   public int skillRank(ServerPlayer player, Identifier characterClass, int lane) {
      this.check();
      if (lane < 0 || lane > 2) {
         throw new IllegalArgumentException("Skill lane must be 0, 1 or 2, got " + lane);
      }
      Profession role = Profession.byId(characterClass);
      return role == null ? 0 : SkillTrees.rank(RpMod.hero(player), role, lane);
   }

   /** The API's fixed roles only cover built-in classes. */
   private static Role role(Profession role) {
      return role == null || !role.builtIn() ? null : (role == Profession.MINER ? Role.valueOf("BUILDER") : Role.valueOf(role.name()));
   }
}
