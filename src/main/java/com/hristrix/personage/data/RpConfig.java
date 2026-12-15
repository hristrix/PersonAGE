package com.hristrix.personage.data;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Progression;
import com.hristrix.personage.text.ServerLang;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Server settings read from {@code config/personage-server.json}. The file is created with today's values
 * the first time a world starts, so an untouched install behaves exactly like 1.9.2.
 */
public final class RpConfig {
   public static final String FILE_NAME = "personage-server.json";

   private static volatile RpConfig current = new RpConfig();

   int xpMultiplier = 3;
   String timeZone = "Europe/Sofia";
   int dayResetHour = 4;
   int playtimeRewardIntervalSeconds = 90;
   int playtimeReward = 19;
   int idleAfterSeconds = 40;
   int starterBonusMaxLevel = 30;
   int questReward = 2400;
   int characterNameMinLength = 3;
   int characterNameMaxLength = 28;
   int characterMinHeight = 160;
   int characterMaxHeight = 200;
   int characterDefaultHeight = 175;
   int specSwitchCooldownMinutes = 120;
   int cityBaseCapacity = 5;
   int cityInviteRange = 20;
   int consulTransferSeconds = 120;
   int consulElectionHours = 24;
   int combatTagSeconds = 15;
   int spawnSearchRadius = 6000;
   String serverLanguage = "bg_bg";

   private transient ZoneId zone = ZoneId.of(this.timeZone);

   private static final String[][] DOCS = {
      {"xpMultiplier", "Every RP XP reward is multiplied by this (quest rewards included)."},
      {"timeZone", "Time zone that decides when a new RP day starts (IANA name, for example Europe/Sofia)."},
      {"dayResetHour", "Hour of the day (0-23, in timeZone) when daily quests, marks and playtime reset."},
      {"playtimeRewardIntervalSeconds", "Seconds of active play between two playtime XP rewards."},
      {"playtimeReward", "Base playtime XP per interval, before xpMultiplier."},
      {"idleAfterSeconds", "A player with no action for this many seconds counts as AFK and earns no playtime."},
      {"starterBonusMaxLevel", "Characters below this RP level get the starter XP bonus."},
      {"questReward", "Base XP for a built-in daily quest, before xpMultiplier. Quests from add-ons keep their own reward."},
      {"characterNameMinLength", "Shortest allowed RP name (letters, spaces, apostrophes and hyphens)."},
      {"characterNameMaxLength", "Longest allowed RP name."},
      {"characterMinHeight", "Lowest character height in cm (visual only)."},
      {"characterMaxHeight", "Highest character height in cm (visual only, at most 999)."},
      {"characterDefaultHeight", "Height pre-filled on the character screen."},
      {"specSwitchCooldownMinutes", "Minutes a player must wait between two talent spec switches."},
      {"cityBaseCapacity", "City member limit before the consul's Aristocrat talent bonus."},
      {"cityInviteRange", "How close, in blocks, a consul must stand to a player to invite them."},
      {"consulTransferSeconds", "Seconds a player has to accept an offered consul post."},
      {"consulElectionHours", "Length of a consul election in hours."},
      {"combatTagSeconds", "Seconds a player stays in combat after dealing or taking a hit."},
      {"spawnSearchRadius", "Maximum distance, in blocks, from a start zone's centre when searching for a safe spawn."},
      {"serverLanguage", "Language for text the server writes itself: the API's quest labels and the message shown to players who join without the mod. Players always see the mod in their own game language."}
   };

   public static RpConfig get() {
      return current;
   }

   public static void use(RpConfig config) {
      current = config;
      ServerLang.use(config.serverLanguage);
   }

   /** Loads the config file, creating it with defaults when it is missing. A broken file stops the server instead of silently using defaults. */
   public static RpConfig load() {
      Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
      RpConfig config;
      try {
         if (Files.exists(path)) {
            config = parse(Files.readString(path, StandardCharsets.UTF_8));
            RpMod.LOG.info("Loaded {}", path);
         } else {
            config = new RpConfig();
            Files.createDirectories(path.getParent());
            Files.writeString(path, config.render(), StandardCharsets.UTF_8);
            RpMod.LOG.info("Created {} with default settings", path);
         }
      } catch (IOException e) {
         throw new IllegalStateException("Unable to read " + path, e);
      } catch (IllegalArgumentException | JsonParseException e) {
         throw new IllegalStateException("Invalid " + path + ": " + e.getMessage(), e);
      }

      use(config);
      return config;
   }

   public static RpConfig parse(String text) {
      JsonReader reader = new JsonReader(new StringReader(text));
      reader.setStrictness(Strictness.LENIENT);
      JsonElement tree = com.google.gson.JsonParser.parseReader(reader);
      if (!tree.isJsonObject()) {
         throw new IllegalArgumentException("expected a JSON object");
      }

      JsonObject object = tree.getAsJsonObject();
      List<String> known = new ArrayList<>();
      for (String[] doc : DOCS) {
         known.add(doc[0]);
      }

      for (String key : object.keySet()) {
         if (!known.contains(key)) {
            throw new IllegalArgumentException("unknown setting '" + key + "'");
         }
      }

      RpConfig config = new Gson().fromJson(object, RpConfig.class);
      config.validate();
      return config;
   }

   private void validate() {
      range("xpMultiplier", this.xpMultiplier, 0, 1000);
      range("dayResetHour", this.dayResetHour, 0, 23);
      range("playtimeRewardIntervalSeconds", this.playtimeRewardIntervalSeconds, 1, 86400);
      range("playtimeReward", this.playtimeReward, 0, 100000);
      range("idleAfterSeconds", this.idleAfterSeconds, 1, 86400);
      range("starterBonusMaxLevel", this.starterBonusMaxLevel, 1, Progression.MAX_LEVEL);
      range("questReward", this.questReward, 0, Progression.threshold(Progression.MAX_LEVEL));
      range("characterNameMinLength", this.characterNameMinLength, 1, 64);
      range("characterNameMaxLength", this.characterNameMaxLength, this.characterNameMinLength, 64);
      range("characterMinHeight", this.characterMinHeight, 1, 999);
      range("characterMaxHeight", this.characterMaxHeight, this.characterMinHeight, 999);
      range("characterDefaultHeight", this.characterDefaultHeight, this.characterMinHeight, this.characterMaxHeight);
      range("specSwitchCooldownMinutes", this.specSwitchCooldownMinutes, 0, 525600);
      range("cityBaseCapacity", this.cityBaseCapacity, 1, 1000);
      range("cityInviteRange", this.cityInviteRange, 1, 1024);
      range("consulTransferSeconds", this.consulTransferSeconds, 10, 86400);
      range("consulElectionHours", this.consulElectionHours, 1, 720);
      range("combatTagSeconds", this.combatTagSeconds, 0, 3600);
      range("spawnSearchRadius", this.spawnSearchRadius, 16, 30000000);
      if (this.timeZone == null || this.serverLanguage == null) {
         throw new IllegalArgumentException("timeZone and serverLanguage must be set");
      }

      try {
         this.zone = ZoneId.of(this.timeZone);
      } catch (DateTimeException e) {
         throw new IllegalArgumentException("unknown timeZone '" + this.timeZone + "'");
      }

      if (!this.serverLanguage.matches("[a-z]{2,3}_[a-z]{2,3}") || !ServerLang.exists(this.serverLanguage)) {
         throw new IllegalArgumentException("serverLanguage '" + this.serverLanguage + "' has no PersonAGE language file");
      }
   }

   private static void range(String name, int value, int min, int max) {
      if (value < min || value > max) {
         throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ", got " + value);
      }
   }

   public String render() {
      JsonObject values = new Gson().toJsonTree(this).getAsJsonObject();
      StringBuilder out = new StringBuilder("// PersonAGE server settings. Restart the server after editing.\n")
         .append("// Lines starting with // are comments. The defaults are the values of the original 1.9.2 mod.\n{\n");
      for (int i = 0; i < DOCS.length; i++) {
         out.append("  // ").append(DOCS[i][1]).append('\n')
            .append("  \"").append(DOCS[i][0]).append("\": ").append(values.get(DOCS[i][0]))
            .append(i + 1 < DOCS.length ? ",\n" : "\n");
      }

      return out.append("}\n").toString();
   }

   public int xpMultiplier() {
      return this.xpMultiplier;
   }

   public ZoneId zone() {
      return this.zone;
   }

   public int dayResetHour() {
      return this.dayResetHour;
   }

   public int playtimeRewardIntervalSeconds() {
      return this.playtimeRewardIntervalSeconds;
   }

   public int playtimeReward() {
      return this.playtimeReward;
   }

   public long idleAfterMillis() {
      return this.idleAfterSeconds * 1000L;
   }

   public int starterBonusMaxLevel() {
      return this.starterBonusMaxLevel;
   }

   public int questReward() {
      return this.questReward;
   }

   public long specSwitchCooldownMillis() {
      return this.specSwitchCooldownMinutes * 60000L;
   }

   public int cityBaseCapacity() {
      return this.cityBaseCapacity;
   }

   public int cityInviteRange() {
      return this.cityInviteRange;
   }

   public double cityInviteRangeSquared() {
      return (double)this.cityInviteRange * this.cityInviteRange;
   }

   public long consulTransferMillis() {
      return this.consulTransferSeconds * 1000L;
   }

   public long consulElectionMillis() {
      return this.consulElectionHours * 3600000L;
   }

   public long combatTagMillis() {
      return this.combatTagSeconds * 1000L;
   }

   public long spawnSearchRadiusSquared() {
      return (long)this.spawnSearchRadius * this.spawnSearchRadius;
   }

   public String serverLanguage() {
      return this.serverLanguage;
   }

   public RpConfig.Shared shared() {
      return new RpConfig.Shared(
         this.characterNameMinLength,
         this.characterNameMaxLength,
         this.characterMinHeight,
         this.characterMaxHeight,
         this.characterDefaultHeight,
         this.xpMultiplier,
         this.cityInviteRange,
         this.timeZone
      );
   }

   /** The settings the client needs for its screens; sent with every state update. */
   public record Shared(int nameMin, int nameMax, int minHeight, int maxHeight, int defaultHeight, int xpMultiplier, int inviteRange, String timeZone) {
      public static final RpConfig.Shared DEFAULTS = new RpConfig().shared();

      public ZoneId zone() {
         try {
            return ZoneId.of(this.timeZone);
         } catch (DateTimeException | NullPointerException var2) {
            return DEFAULTS.zone();
         }
      }

      public boolean validName(String name) {
         return name != null && name.matches("[\\p{L}][\\p{L} '\\-]{" + (this.nameMin - 1) + "," + (this.nameMax - 1) + "}");
      }

      public boolean validHeight(int height) {
         return height >= this.minHeight && height <= this.maxHeight;
      }
   }
}
