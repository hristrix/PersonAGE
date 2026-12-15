package com.hristrix.personage;

import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.Progression;
import com.hristrix.personage.data.RpData;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** World data lives in <world>/personage/characters.json; these tests only ever touch temporary directories. */
class RpDataPersistenceTest {
   @TempDir
   Path world;

   @BeforeAll
   static void bootstrap() {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   private Path save() {
      return this.world.resolve("personage/characters.json");
   }

   @Test
   void missingSaveStartsEmptyAndIsNotWrittenUntilChanged() throws IOException {
      RpData data = RpData.open(this.save());
      assertEquals(2, data.schema);
      assertTrue(data.heroes.isEmpty());
      data.save();
      assertFalse(Files.exists(this.save()), "an unchanged store must not create a file");
   }

   @Test
   void heroesVillagesAndZonesSurviveARoundTrip() throws IOException {
      RpData data = RpData.open(this.save());
      UUID player = UUID.randomUUID();
      RpData.Hero hero = new RpData.Hero("Ивана", 172, Profession.MINER, Profession.ALCHEMIST);
      hero.xp = 1234;
      hero.ranged = true;
      hero.skills[2] = 3;
      hero.points.put(Profession.Stat.VIT, 4);
      data.heroes.put(player, hero);

      RpData.Village village = new RpData.Village();
      village.name = "Пловдив";
      village.color = "dark_aqua";
      village.members.add(hero.id);
      hero.village = village.id;
      data.villages.put(village.id, village);

      data.zones.put("arena", new RpData.Zone("arena", "minecraft:overworld", -5, 60, -5, 5, 80, 5, true, false));
      data.placedOre.put("minecraft:overworld", Set.of(BlockPos.asLong(1, 64, 2)));
      data.mark("test");
      data.save();

      assertTrue(Files.exists(this.save()));
      assertFalse(Files.exists(this.save().resolveSibling("characters.json.tmp")), "temporary file must be moved into place");
      String json = Files.readString(this.save(), StandardCharsets.UTF_8);
      assertTrue(json.contains("Ивана") && json.contains("Пловдив"), "Cyrillic must be stored as UTF-8, not escaped or mangled");

      RpData reopened = RpData.open(this.save());
      RpData.Hero loaded = reopened.heroes.get(player);
      assertEquals("Ивана", loaded.name);
      assertEquals(172, loaded.height);
      assertEquals(Profession.MINER, loaded.primary);
      assertEquals(Profession.ALCHEMIST, loaded.secondary);
      assertEquals(1234, loaded.xp);
      assertTrue(loaded.ranged);
      assertEquals(3, loaded.skills[2]);
      assertEquals(4, loaded.points.get(Profession.Stat.VIT));
      assertEquals(hero.level(), loaded.level());

      RpData.Village city = reopened.village(loaded);
      assertEquals("Пловдив", city.name);
      assertEquals("dark_aqua", city.color);
      assertTrue(city.members.contains(hero.id));

      RpData.Zone zone = reopened.zones.get("arena");
      assertTrue(zone.contains("minecraft:overworld", new BlockPos(0, 70, 0)));
      assertFalse(zone.contains("minecraft:the_nether", new BlockPos(0, 70, 0)));
      assertTrue(reopened.placedOre.get("minecraft:overworld").contains(BlockPos.asLong(1, 64, 2)));
   }

   @Test
   void legacySchemaIsBackedUpAndMigrated() throws IOException {
      UUID archer = UUID.randomUUID();
      UUID fisher = UUID.randomUUID();
      String legacy = """
         {
           "heroes": {
             "%s": {"id": "%s", "name": "Стрелец", "height": 180, "primary": "ARCHER", "secondary": "BUILDER", "xp": 50,
                    "points": {"STR": 1, "SMI": 2}, "quests": {"offered": ["BUILDER-1"], "accepted": [], "acceptedGoals": {}}},
             "%s": {"id": "%s", "name": "Рибар", "height": 170, "primary": "FISHER", "secondary": "BARD", "xp": 0}
           }
         }
         """.formatted(archer, archer, fisher, fisher);
      Files.createDirectories(this.save().getParent());
      Files.writeString(this.save(), legacy, StandardCharsets.UTF_8);

      RpData data = RpData.open(this.save());

      Path backup = this.save().resolveSibling("characters.pre-0.2.json");
      assertTrue(Files.exists(backup), "legacy saves must be backed up before migration");
      assertEquals(legacy, Files.readString(backup, StandardCharsets.UTF_8));

      RpData.Hero first = data.heroes.get(archer);
      assertEquals(Profession.WARRIOR, first.primary);
      assertTrue(first.ranged);
      assertEquals(Profession.MINER, first.secondary);
      assertEquals(1, first.points.get(Profession.Stat.STR), "surviving stats must be kept");

      RpData.Hero second = data.heroes.get(fisher);
      assertEquals(Profession.CARTOGRAPHER, second.primary);
      assertNull(second.secondary, "BARD is not a valid secondary class");

      data.save();
      JsonObject written = JsonParser.parseString(Files.readString(this.save(), StandardCharsets.UTF_8)).getAsJsonObject();
      assertEquals(2, written.get("schema").getAsInt());
      JsonObject points = written.getAsJsonObject("heroes").getAsJsonObject(archer.toString()).getAsJsonObject("points");
      assertFalse(points.has("SMI"), "removed stats must be dropped");
      String quests = written.getAsJsonObject("heroes").getAsJsonObject(archer.toString()).get("quests").toString();
      assertFalse(quests.contains("BUILDER-"), "builder quests must be renamed: " + quests);
   }

   @Test
   void corruptSaveIsReportedInsteadOfOverwritten() throws IOException {
      Files.createDirectories(this.save().getParent());
      Files.writeString(this.save(), "{ not json", StandardCharsets.UTF_8);
      assertThrows(IOException.class, () -> RpData.open(this.save()));
      assertEquals("{ not json", Files.readString(this.save(), StandardCharsets.UTF_8));
   }

   @Test
   void progressionLevelsAreConsistentWithThresholds() {
      // Golden values from the 1.9.2 curve: level 2 costs 160 XP, level 3 a further 190 (160*1.18 rounded to 10).
      assertEquals(0, Progression.threshold(1));
      assertEquals(160, Progression.threshold(2));
      assertEquals(350, Progression.threshold(3));
      assertEquals(Progression.MAX_LEVEL, Progression.level(Integer.MAX_VALUE));

      int previous = 0;
      for (int level = 1; level <= Progression.MAX_LEVEL; level++) {
         int threshold = Progression.threshold(level);
         assertTrue(threshold >= previous, "thresholds must not decrease at level " + level);
         assertTrue(Progression.level(threshold) >= level, "reaching the threshold must grant level " + level);
         if (threshold > 0) {
            assertTrue(Progression.level(threshold - 1) < level, "one XP short must stay below level " + level);
         }
         previous = threshold;
      }
   }
}
