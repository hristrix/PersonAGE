package com.hristrix.personage.data;

import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.Progression;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.city.CityModel;
import com.hristrix.personage.gameplay.Gameplay;
import com.hristrix.personage.integration.DungeonBridge;
import com.hristrix.personage.integration.RpService;
import com.hristrix.personage.quest.QuestCatalog;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;

public final class RpData {
   public static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   static final int VILLAGE_LIMIT = 10;
   public int schema = 2;
   public Map<UUID, RpData.Hero> heroes = new LinkedHashMap<>();
   List<RpData.Hero> archive = new ArrayList<>();
   public Map<UUID, RpData.Account> accounts = new HashMap<>();
   public Map<UUID, RpData.Village> villages = new LinkedHashMap<>();
   public Map<UUID, RpData.Village> archivedVillages = new LinkedHashMap<>();
   public Map<UUID, List<String>> cityNotices = new HashMap<>();
   public Map<String, RpData.Zone> zones = new LinkedHashMap<>();
   public Map<String, Set<Long>> placedOre = new HashMap<>();
   public Map<UUID, UUID> villagerCities = new HashMap<>();
   public Map<String, UUID> machines = new HashMap<>();
   public Map<UUID, UUID> merchantSummons = new HashMap<>();
   public Set<UUID> ravagerSummons = new HashSet<>();
   public Set<UUID> oozingSummons = new HashSet<>();
   public Map<UUID, UUID> cartographerHorses = new HashMap<>();
   public Map<String, RpData.Zone> buildSites = new LinkedHashMap<>();
   public Map<String, Set<Long>> builtPositions = new HashMap<>();
   public Map<String, RpData.Zone> landmarks = new LinkedHashMap<>();
   public Map<UUID, Set<String>> discoveries = new HashMap<>();
   public Map<UUID, DungeonBridge.Run> xpRuns = new HashMap<>();
   public Map<String, Gameplay.Encounter> encounters = new HashMap<>();
   public Set<String> redeemedBrews = new HashSet<>();
   final transient Set<String> dirtyReasons = new HashSet<>();
   public transient RpService api;
   public final transient Map<String, QuestCatalog.Quest> extensionQuests = new LinkedHashMap<>();
   private transient Path path;

   public static RpData open(Path path) throws IOException {
      RpData data;
      try {
         if (!Files.exists(path)) {
            data = new RpData();
         } else {
            JsonObject saved = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            boolean legacy = !saved.has("schema") || saved.get("schema").getAsInt() < 2;
            if (legacy) {
               Path backup = path.resolveSibling("characters.pre-0.2.json");
               if (!Files.exists(backup)) {
                  Files.copy(path, backup);
               }

               if (saved.has("heroes")) {
                  saved.getAsJsonObject("heroes").entrySet().forEach(entry -> migrateHero(((JsonElement)entry.getValue()).getAsJsonObject()));
               }

               if (saved.has("archive")) {
                  saved.getAsJsonArray("archive").forEach(entry -> migrateHero(entry.getAsJsonObject()));
               }

               saved.addProperty("schema", 2);
            }

            if (saved.has("heroes")) {
               saved.getAsJsonObject("heroes").entrySet().forEach(entry -> migrateTrees(((JsonElement)entry.getValue()).getAsJsonObject()));
            }

            if (saved.has("archive")) {
               saved.getAsJsonArray("archive").forEach(entry -> migrateTrees(entry.getAsJsonObject()));
            }

            data = (RpData)JSON.fromJson(saved, RpData.class);
            if (legacy) {
               data.villages.values().forEach(city -> {
                  if (city.mayor != null && data.heroes.values().stream().noneMatch(hero -> city.mayor.equals(hero.id) && hero.primary == Profession.NOBLE)) {
                     city.mayor = null;
                     city.votes.clear();
                  }
               });
               data.mark("0.2 migration");
            }
         }
      } catch (JsonParseException var5) {
         throw new IOException("Invalid RP save: " + path, var5);
      }

      if (data == null) {
         throw new IOException("Empty RP save: " + path);
      } else {
         data.path = path;
         CityModel.migrate(data, System.currentTimeMillis());
         return data;
      }
   }

   private static void migrateTrees(JsonObject hero) {
      for (String field : List.of("primary", "secondary")) {
         if (hero.has(field) && !hero.get(field).isJsonNull()) {
            String value = hero.get(field).getAsString();
            if (value.equals("BUILDER")) {
               hero.addProperty(field, "MINER");
            }

            if (field.equals("secondary") && value.equals("BARD")) {
               hero.remove(field);
            }
         }
      }

      if (hero.has("points")) {
         for (String stat : List.of("SMI", "ENC", "ALC", "ENE")) {
            hero.getAsJsonObject("points").remove(stat);
         }
      }

      if (hero.has("quests")) {
         JsonObject quests = hero.getAsJsonObject("quests");

         for (String fieldx : List.of("offered", "accepted", "acceptedGoals")) {
            if (quests.has(fieldx)) {
               String encoded = quests.get(fieldx).toString().replace("\"BUILDER-", "\"MINER-");
               quests.add(fieldx, JsonParser.parseString(encoded));
            }
         }
      }
   }

   private static void migrateHero(JsonObject hero) {
      String primary = hero.get("primary").getAsString();
      String secondary = hero.has("secondary") && !hero.get("secondary").isJsonNull() ? hero.get("secondary").getAsString() : "";
      String next = migrateClass(primary);
      hero.addProperty("primary", next.isEmpty() ? "CARTOGRAPHER" : next);
      if (primary.equals("ARCHER")) {
         hero.addProperty("ranged", true);
      }

      String second = migrateClass(secondary);
      if (!second.isEmpty() && !second.equals("NOBLE") && !second.equals("BARD") && !second.equals(hero.get("primary").getAsString())) {
         hero.addProperty("secondary", second);
      } else {
         hero.remove("secondary");
      }
   }

   private static String migrateClass(String role) {
      return switch (role) {
         case "BUILDER", "ENGINEER" -> "MINER";
         case "ARCHER" -> "WARRIOR";
         case "FISHER" -> "";
         default -> role;
      };
   }

   public void mark(String reason) {
      this.dirtyReasons.add(reason);
   }

   public void save() throws IOException {
      if (!this.dirtyReasons.isEmpty()) {
         Files.createDirectories(this.path.getParent());
         Path temporary = this.path.resolveSibling(this.path.getFileName() + ".tmp");
         Files.writeString(temporary, JSON.toJson(this));
         Files.move(temporary, this.path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
         this.dirtyReasons.clear();
      }
   }

   public RpData.Account account(UUID id) {
      return this.accounts.computeIfAbsent(id, ignored -> new RpData.Account());
   }

   public RpData.Village village(RpData.Hero hero) {
      return hero == null ? null : this.villages.get(hero.village);
   }

   public RpData.Hero heroByName(String value) {
      return this.heroes.values().stream().filter(hero -> hero.name.equalsIgnoreCase(value)).findFirst().orElse(null);
   }

   public boolean join(RpData.Hero hero, RpData.Village village) {
      if (hero.village == null && !village.disbanded && village.invitations.contains(hero.id) && village.members.size() < SkillTrees.cityLimit(this, village)) {
         CityModel.closeInvitation(this, village, hero.id, "accepted");
         village.members.add(hero.id);
         hero.village = village.id;
         CityModel.advance(this, village, System.currentTimeMillis());
         this.mark("village");
         return true;
      } else {
         return false;
      }
   }

   void leave(RpData.Hero hero) {
      CityModel.leave(this, hero, System.currentTimeMillis());
   }

   public boolean adminRetire(UUID player) {
      boolean hadHero = this.heroes.containsKey(player);
      this.retire(player);
      this.account(player).xpDay = new Experience.Day();
      this.mark("admin XP quota reset");
      return hadHero;
   }

   public void retire(UUID player) {
      RpData.Hero hero = this.heroes.remove(player);
      if (hero != null) {
         hero.formerVillage = hero.village;
         this.leave(hero);
         this.villages.values().forEach(village -> CityModel.closeInvitation(this, village, hero.id, "invalid"));
         this.cityNotices.remove(hero.id);
         this.archive.add(hero);
         this.mark("permadeath");
      }
   }

   public static final class Account {
      public Experience.Day xpDay = new Experience.Day();
      public Map<String, Long> hornCooldowns = new HashMap<>();
      public long hornGlobal;
      public Map<String, Long> skillCooldowns = new HashMap<>();
      public long lastHeal;
      public long appleUntil;
      public long emergencyUntil;
   }

   public static final class Hero {
      public UUID id = UUID.randomUUID();
      public String name;
      public int height;
      public int[] skills = new int[6];
      public int[] secondSkills = new int[6];
      public int activeSpec;
      public long specSwitchUntil;
      public boolean warriorInvisibility = true;
      boolean nobleThorns = true;
      public Profession primary;
      public Profession secondary;
      public boolean ranged;
      public int xp;
      public Experience.Ledger experience = new Experience.Ledger();
      public Map<String, Set<Long>> nobleVisitedChunks = new HashMap<>();
      public QuestCatalog.Board quests = new QuestCatalog.Board();
      public EnumMap<Profession.Stat, Integer> points = new EnumMap<>(Profession.Stat.class);
      public int bonusMainStatPoints;
      public UUID village;
      UUID formerVillage;

      private Hero() {
      }

      public Hero(String name, int height, Profession primary, Profession secondary) {
         this.name = name;
         this.height = height;
         this.primary = primary;
         this.secondary = secondary;
      }

      public int[] activeSkills() {
         return this.activeSpec == 1 ? this.secondSkills : this.skills;
      }

      public int level() {
         return Progression.level(this.xp);
      }

      public int base(Profession.Stat stat) {
         return this.primary.base(stat, this.ranged);
      }

      public int stat(Profession.Stat stat) {
         return this.base(stat) + this.points.getOrDefault(stat, 0);
      }

      public int mainStatBudget() {
         return this.level() + this.bonusMainStatPoints;
      }

      public int freePoints(boolean main) {
         return !main
            ? this.level() - SkillTrees.spent(this.activeSkills())
            : this.mainStatBudget() - this.points.entrySet().stream().filter(entry -> entry.getKey().main() == main).mapToInt(Entry::getValue).sum();
      }

      public boolean has(Profession role) {
         return this.primary == role || this.secondary == role;
      }
   }

   public static final class Village {
      public UUID id = UUID.randomUUID();
      public String name;
      public String color;
      public UUID mayor;
      public boolean disbanded;
      public Set<UUID> members = new HashSet<>();
      public Set<UUID> invitations = new HashSet<>();
      public Map<UUID, UUID> votes = new HashMap<>();
      public LinkedHashMap<UUID, CityModel.Invitation> invitationHistory = new LinkedHashMap<>();
      public CityModel.Transfer transfer;
      public long electionDeadline;
      public UUID electionExcluded;
      public CityModel.Poll activePoll;
      public List<CityModel.Poll> pollHistory = new ArrayList<>();
   }

   public record Zone(String name, String dimension, int x1, int y1, int z1, int x2, int y2, int z2, boolean hardcore, boolean totems) {
      public boolean contains(String dimension, BlockPos pos) {
         return this.dimension.equals(dimension)
            && pos.getX() >= this.x1
            && pos.getX() <= this.x2
            && pos.getY() >= this.y1
            && pos.getY() <= this.y2
            && pos.getZ() >= this.z1
            && pos.getZ() <= this.z2;
      }
   }
}
