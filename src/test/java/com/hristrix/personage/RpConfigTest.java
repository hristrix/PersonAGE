package com.hristrix.personage;

import com.hristrix.personage.data.RpConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import net.fabricmc.loader.api.FabricLoader;
import org.junit.jupiter.api.Test;

class RpConfigTest {
   @Test
   void defaultsAreTheOriginalValues() {
      RpConfig config = new RpConfig();
      assertEquals(3, config.xpMultiplier());
      assertEquals(ZoneId.of("Europe/Sofia"), config.zone());
      assertEquals(4, config.dayResetHour());
      assertEquals(90, config.playtimeRewardIntervalSeconds());
      assertEquals(19, config.playtimeReward());
      assertEquals(40000L, config.idleAfterMillis());
      assertEquals(30, config.starterBonusMaxLevel());
      assertEquals(2400, config.questReward());
      assertEquals(7200000L, config.specSwitchCooldownMillis());
      assertEquals(5, config.cityBaseCapacity());
      assertEquals(400.0, config.cityInviteRangeSquared());
      assertEquals(120000L, config.consulTransferMillis());
      assertEquals(86400000L, config.consulElectionMillis());
      assertEquals(15000L, config.combatTagMillis());
      assertEquals(36000000L, config.spawnSearchRadiusSquared());
      assertEquals("bg_bg", config.serverLanguage());
      RpConfig.Shared shared = config.shared();
      assertEquals(new RpConfig.Shared(3, 28, 160, 200, 175, 3, 20, "Europe/Sofia"), shared);
      assertTrue(shared.validName("Иван Тестов"));
      assertTrue(shared.validName("Ана"));
      assertFalse(shared.validName("Ан"));
      assertFalse(shared.validName("И".repeat(29)));
      assertFalse(shared.validName("1van"));
      assertTrue(shared.validHeight(160) && shared.validHeight(200));
      assertFalse(shared.validHeight(159) || shared.validHeight(201));
   }

   @Test
   void renderedFileParsesBackToTheDefaults() {
      String text = new RpConfig().render();
      assertTrue(text.startsWith("//"), "the file documents itself with comments");
      RpConfig parsed = RpConfig.parse(text);
      assertEquals(new RpConfig().shared(), parsed.shared());
      assertEquals(text, parsed.render());
   }

   @Test
   void editedValuesAreUsedAndMissingOnesDefault() {
      RpConfig parsed = RpConfig.parse("""
         // comment
         { "xpMultiplier": 5, "timeZone": "UTC", "characterMaxHeight": 220, "serverLanguage": "en_us" }
         """);
      assertEquals(5, parsed.xpMultiplier());
      assertEquals(ZoneId.of("UTC"), parsed.zone());
      assertEquals(220, parsed.shared().maxHeight());
      assertEquals(160, parsed.shared().minHeight());
      assertEquals("en_us", parsed.serverLanguage());
   }

   @Test
   void invalidFilesAreRejected() {
      assertThrows(IllegalArgumentException.class, () -> RpConfig.parse("{\"xpMultipler\": 3}"), "a typo is reported");
      assertThrows(IllegalArgumentException.class, () -> RpConfig.parse("{\"dayResetHour\": 24}"));
      assertThrows(IllegalArgumentException.class, () -> RpConfig.parse("{\"characterMinHeight\": 210}"), "min above max");
      assertThrows(IllegalArgumentException.class, () -> RpConfig.parse("{\"timeZone\": \"Mars/Olympus\"}"));
      assertThrows(IllegalArgumentException.class, () -> RpConfig.parse("{\"serverLanguage\": \"de_de\"}"), "no PersonAGE de_de file");
      assertThrows(RuntimeException.class, () -> RpConfig.parse("[1, 2]"));
   }

   @Test
   void loadCreatesTheFileOnce() throws Exception {
      Path file = FabricLoader.getInstance().getConfigDir().resolve(RpConfig.FILE_NAME);
      Files.deleteIfExists(file);
      try {
         RpConfig.load();
         assertTrue(Files.exists(file));
         Files.writeString(file, Files.readString(file, StandardCharsets.UTF_8).replace("\"xpMultiplier\": 3", "\"xpMultiplier\": 4"));
         assertEquals(4, RpConfig.load().xpMultiplier());
         assertEquals(4, RpConfig.get().xpMultiplier());
      } finally {
         Files.deleteIfExists(file);
         RpConfig.use(new RpConfig());
      }
   }
}
