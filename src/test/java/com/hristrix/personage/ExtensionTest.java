package com.hristrix.personage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.personage.ExampleContent;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.hristrix.personage.api.RpApi;
import com.hristrix.personage.api.content.CharacterClass;
import com.hristrix.personage.api.content.QuestDefinition;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.content.ContentLoader;
import com.hristrix.personage.content.QuestPackLoader;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.quest.QuestCatalog;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Loads the example add-on in {@code com.example.personage} the way the game does. */
class ExtensionTest {
   private static final Identifier QUEST = Identifier.fromNamespaceAndPath("example", "thin_the_horde");

   @BeforeAll
   static void load() {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      ContentLoader.load();
   }

   @AfterEach
   void removeDataPackQuests() {
      QuestCatalog.replaceDataPackQuests(List.of());
   }

   private static Profession ranger() {
      return Profession.byId(ExampleContent.RANGER);
   }

   private static RpData.Hero hero(Profession primary, Profession secondary) {
      return new RpData.Hero("Test Hero", 175, primary, secondary);
   }

   private static List<QuestCatalog.Entry> offers(RpData.Hero hero) {
      RpData data = new RpData();
      data.heroes.put(UUID.randomUUID(), hero);
      return QuestCatalog.view(data, QuestCatalog.board(data, hero, 1L));
   }

   @Test
   void addOnClassIsRegistered() {
      Profession ranger = ranger();
      assertNotNull(ranger);
      assertEquals(11, Profession.values().length);
      assertEquals("example:ranger", ranger.name());
      assertFalse(ranger.builtIn());
      assertEquals(11, ranger.base(Profession.Stat.AGI));
      assertEquals(5, ranger.base(Profession.Stat.WIT));
      assertEquals(3, ranger.base(Profession.Stat.STR));
      assertTrue(Profession.WARRIOR.acceptsSecondary(ranger));
      assertTrue(ranger.acceptsSecondary(Profession.MINER));
      assertFalse(ranger.acceptsSecondary(Profession.NOBLE));
   }

   @Test
   void builtInClassesKeepTheirSavedNamesAndIds() {
      assertSame(Profession.WARRIOR, Profession.byName("WARRIOR"));
      assertSame(Profession.NOBLE, Profession.byId(Identifier.parse("personage:noble")));
      assertEquals(Identifier.parse("personage:miner"), Profession.MINER.id());
      assertEquals("\"SMITH\"", RpData.JSON.toJson(Profession.SMITH));
      assertNull(Profession.byId(Identifier.parse("example:unknown")));
   }

   @Test
   void skillTreeHasTheBuiltInShape() {
      String[][] rows = SkillTrees.rows("example:ranger");
      assertEquals(2, rows.length);
      assertEquals("skill.example.hunter", rows[0][1]);
      assertEquals("skill.example.scout", rows[1][1]);
      assertEquals("class.example.ranger.description", rows[0][3]);
      assertEquals("skill.example.tracking", rows[0][4]);
      assertEquals("skill.example.hunter.5", rows[0][11]);
      assertEquals("skill.example.scout.1", rows[1][7]);
      assertEquals(2, SkillTrees.rows("WARRIOR").length);
   }

   @Test
   void savedCharacterKeepsItsAddOnClass(@TempDir Path dir) throws Exception {
      Path file = dir.resolve("personage/characters.json");
      UUID account = UUID.randomUUID();
      RpData data = RpData.open(file);
      data.heroes.put(account, hero(ranger(), Profession.WARRIOR));
      data.mark("test");
      data.save();
      RpData loaded = RpData.open(file);
      assertSame(ranger(), loaded.heroes.get(account).primary);
      assertSame(Profession.WARRIOR, loaded.heroes.get(account).secondary);

      // The add-on was removed: the character must still load, and must not lose the class when it is saved.
      Files.writeString(file, Files.readString(file).replace("example:ranger", "gone:druid"));
      RpData without = RpData.open(file);
      RpData.Hero orphan = without.heroes.get(account);
      assertEquals("gone:druid", orphan.primary.name());
      assertFalse(orphan.primary.builtIn());
      assertEquals(3, orphan.stat(Profession.Stat.STR));
      assertTrue(QuestCatalog.board(without, orphan, 1L).offered.size() <= 10);
      without.mark("test");
      without.save();
      assertTrue(Files.readString(file).contains("\"gone:druid\""));
   }

   @Test
   void addOnQuestIsOfferedToItsClass() {
      QuestCatalog.Entry quest = offers(hero(ranger(), null)).stream().filter(entry -> entry.id().equals("example:clear_the_road")).findFirst().orElseThrow();
      assertEquals("quest.example.clear_the_road", quest.label().key());
      assertEquals("quest.example.clear_the_road.description", quest.instructions().key());
      assertEquals(15, quest.goal());
      assertTrue(offers(hero(Profession.WARRIOR, null)).stream().noneMatch(entry -> entry.id().startsWith("example:")));
   }

   @Test
   void dataPackQuestIsReadAndRespectsTheLevel() throws Exception {
      QuestDefinition quest;
      try (InputStreamReader reader = new InputStreamReader(
         ExtensionTest.class.getResourceAsStream("/data/example/personage/quests/thin_the_horde.json"), StandardCharsets.UTF_8
      )) {
         quest = QuestPackLoader.parse(QUEST, JsonParser.parseReader(reader).getAsJsonObject());
      }
      assertEquals(20, quest.goal());
      assertEquals("minecraft:zombie", quest.detail());
      QuestCatalog.replaceDataPackQuests(List.of(quest));

      RpData data = new RpData();
      RpData.Hero beginner = hero(Profession.WARRIOR, null);
      RpData.Hero veteran = hero(Profession.WARRIOR, null);
      veteran.xp = 1_000_000;
      boolean offered = false;
      for (long day = 1; day <= 60; day++) {
         assertFalse(QuestCatalog.board(data, beginner, day).offered.contains(QUEST.toString()), "below the minimum level");
         offered |= QuestCatalog.board(data, veteran, day).offered.contains(QUEST.toString());
      }
      assertTrue(offered, "offered within 60 days");
   }

   @Test
   void invalidContentIsRejectedWithAReason() {
      JsonObject json = JsonParser.parseString(
         "{\"class\":\"personage:wizard\",\"title\":\"T\",\"objective\":\"personage:kill\",\"goal\":1,\"reward\":1}"
      ).getAsJsonObject();
      assertTrue(rejection(json).contains("unknown class personage:wizard"));
      json.addProperty("class", "personage:warrior");
      QuestCatalog.check(QuestPackLoader.parse(QUEST, json));
      json.addProperty("objective", "personage:dance");
      assertTrue(rejection(json).contains("unknown objective personage:dance"));
      json.addProperty("objective", "example:my_own");
      QuestCatalog.check(QuestPackLoader.parse(QUEST, json));
      json.addProperty("goal", 0);
      assertTrue(rejection(json).contains("goal"));

      CharacterClass copy = CharacterClass.builder(ExampleContent.RANGER).stats(RpApi.Stat.AGI, RpApi.Stat.WIT).skills(ranger().skills()).build();
      assertThrows(IllegalArgumentException.class, () -> Profession.register(copy), "duplicate id");
      assertThrows(
         IllegalArgumentException.class,
         () -> CharacterClass.builder(QUEST).stats(RpApi.Stat.AGI, RpApi.Stat.AGI).skills(ranger().skills()).build(),
         "the same stat twice"
      );
   }

   private static String rejection(JsonObject json) {
      return assertThrows(IllegalArgumentException.class, () -> QuestCatalog.check(QuestPackLoader.parse(QUEST, json))).getMessage();
   }
}
