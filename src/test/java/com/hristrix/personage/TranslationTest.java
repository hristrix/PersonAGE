package com.hristrix.personage;

import com.hristrix.personage.ability.Horns;
import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.command.RpCommands;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.Equipment;
import com.hristrix.personage.quest.QuestCatalog;
import com.hristrix.personage.text.RpText;
import com.hristrix.personage.text.ServerLang;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.minecraft.locale.Language;
import org.junit.jupiter.api.Test;

/** The Bulgarian and English language files must cover every text the mod can show. */
class TranslationTest {
   private static final Pattern KEY = Pattern.compile("\"((?:personage|key\\.personage|instrument\\.personage)\\.[a-z0-9_.]*[a-z0-9_])\"");
   private static final Pattern FORMAT = Pattern.compile("%(?:(\\d+)\\$)?([A-Za-z%]|$)");

   private static Map<String, String> lang(String code) throws IOException {
      Map<String, String> entries = new LinkedHashMap<>();
      try (InputStream stream = TranslationTest.class.getResourceAsStream("/assets/personage/lang/" + code + ".json")) {
         assertNotNull(stream, code + ".json is packaged");
         Language.loadFromJson(stream, entries::put);
      }

      return entries;
   }

   @Test
   void languageFilesMatch() throws IOException {
      Map<String, String> bg = lang("bg_bg");
      Map<String, String> en = lang("en_us");
      assertEquals(new TreeSet<>(bg.keySet()), new TreeSet<>(en.keySet()), "bg_bg and en_us have the same keys");
      assertTrue(bg.size() > 700, "all texts are translated, got " + bg.size());

      for (String key : bg.keySet()) {
         assertFalse(bg.get(key).isBlank() || en.get(key).isBlank(), key + " is empty");
         assertEquals(placeholders(bg.get(key)), placeholders(en.get(key)), key + " has the same placeholders in both languages");
      }

      System.out.println("[personage-test] " + bg.size() + " keys in bg_bg and en_us");
   }

   /** Fails on a lone %, which Minecraft cannot format: a literal percent sign is written %%. */
   private static List<String> placeholders(String value) {
      List<String> found = new ArrayList<>();
      Matcher matcher = FORMAT.matcher(value);
      int end = 0;

      while (matcher.find()) {
         assertFalse(value.substring(end, matcher.start()).contains("%"), "lone % in " + value);
         String spec = matcher.group();
         assertTrue(spec.equals("%s") || spec.equals("%%") || spec.matches("%\\d+\\$s"), "unsupported " + spec + " in " + value);
         if (!spec.equals("%%")) {
            found.add(spec);
         }

         end = matcher.end();
      }

      assertFalse(value.substring(end).contains("%"), "lone % in " + value);
      return found;
   }

   @Test
   void everyKeyInTheCodeExists() throws IOException {
      Map<String, String> en = lang("en_us");
      Path sources = Path.of(System.getProperty("personage.sources"));
      List<String> missing = new ArrayList<>();
      int checked = 0;

      try (Stream<Path> files = Files.walk(sources)) {
         for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
            Matcher matcher = KEY.matcher(Files.readString(file, StandardCharsets.UTF_8));

            while (matcher.find()) {
               checked++;
               if (!en.containsKey(matcher.group(1))) {
                  missing.add(sources.relativize(file) + ": " + matcher.group(1));
               }
            }
         }
      }

      assertTrue(checked > 400, "found the keys in the sources, got " + checked);
      assertEquals(List.of(), missing, "keys used in code but missing from the language files");
   }

   @Test
   void builtKeysExist() throws IOException {
      Map<String, String> en = lang("en_us");
      List<RpText> texts = new ArrayList<>();
      for (Profession profession : Arrays.stream(Profession.values()).filter(Profession::builtIn).toList()) {
         texts.add(profession.text());
      }

      for (Profession.Stat stat : Profession.Stat.values()) {
         texts.add(stat.shortText());
      }
      for (Equipment.Action action : Equipment.Action.values()) {
         texts.add(action.text());
      }
      for (com.hristrix.personage.api.DungeonXpApi.Status status : com.hristrix.personage.api.DungeonXpApi.Status.values()) {
         texts.add(RpText.tr("personage.dungeon.status." + status.name().toLowerCase(java.util.Locale.ROOT)));
      }
      for (com.hristrix.personage.api.DungeonXpApi.AwardStatus status : com.hristrix.personage.api.DungeonXpApi.AwardStatus.values()) {
         texts.add(RpText.tr("personage.dungeon.award." + status.name().toLowerCase(java.util.Locale.ROOT)));
      }
      for (String direction : List.of("n", "ne", "e", "se", "s", "sw", "w", "nw")) {
         texts.add(RpText.tr("personage.direction." + direction));
      }

      for (Experience.Source source : Experience.Source.values()) {
         texts.add(source.text());
      }

      for (Horns.Horn horn : Horns.Horn.values()) {
         texts.add(RpText.tr("personage.horn.effect." + horn.id));
         assertTrue(Language.getInstance().has("instrument.minecraft." + horn.id + "_goat_horn"), "vanilla horn name " + horn.id);
      }
      assertTrue(Language.getInstance().has("entity.minecraft.ravager"));
      assertTrue(Language.getInstance().has("entity.minecraft.vex"));

      for (String color : RpCommands.COLORS) {
         texts.add(RpText.tr("personage.color." + color));
      }

      for (String status : List.of("pending", "accepted", "declined", "cancelled", "capacity", "finished", "early", "disbanded", "void")) {
         texts.add(RpText.tr("personage.city.ui.status." + status));
      }

      QuestCatalog.builtInTexts().forEach(texts::add);
      assertTrue(texts.size() > 200);
      for (RpText text : texts) {
         assertKeys(text, en);
      }
   }

   private static void assertKeys(RpText text, Map<String, String> lang) {
      if (text.key() != null) {
         assertTrue(lang.containsKey(text.key()), "missing " + text.key());
      }

      if (text.args() != null) {
         text.args().forEach(arg -> assertKeys(arg, lang));
      }
   }

   @Test
   void skillTreeUsesKeys() throws IOException {
      Map<String, String> en = lang("en_us");
      String[][] rows;
      try (InputStream stream = TranslationTest.class.getResourceAsStream("/personage-skill-trees.json")) {
         rows = RpData.JSON.fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), String[][].class);
      }

      assertEquals(20, rows.length);
      for (int i = 0; i < rows.length; i++) {
         if (i % 2 == 0) {
            assertNotNull(Profession.byName(rows[i][0]), "row " + i + " starts with a class name");
            assertEquals(2, SkillTrees.rows(rows[i][0]).length);
         }

         for (int j = 1; j < rows[i].length; j++) {
            assertTrue(rows[i][j] == null || en.containsKey(rows[i][j]), "missing skill text " + rows[i][j]);
         }
      }
   }

   @Test
   void serverLanguageResolvesLikeTheOriginal() {
      ServerLang.use("bg_bg");
      try {
         // Texts exactly as 1.9.2 built them by concatenation.
         assertEquals("Покана от Пловдив. Отвори K → Град.", RpText.tr("personage.city.notice.invited", "Пловдив", RpText.menuKey()).server());
         assertEquals("Новият консул на Пловдив е Иван.", RpText.tr("personage.city.notice.new_consul", "Пловдив", "Иван").server());
         assertEquals(
            "Изкопавай естествени блокове въглищна руда с подходяща кирка. Всеки блок носи 1 прогрес.",
            RpText.tr("personage.quest.help.ore", RpText.tr("personage.quest.help.ore.material.coal")).server()
         );
         assertEquals("Ритъм\nПри напълно зареден удар или попадение от ≥12 блока: +1/2/3/4/5% щети.", RpText.tr("personage.skill.warrior.0.4").server());
         assertEquals("Отбележи принос срещу различни враждебни мобове", RpText.tr("personage.quest.warrior.0").server());
         assertEquals("Ivan · консул", RpText.tr("personage.city.member_consul", "Ivan").server());
         assertEquals("Add-on quest", RpText.literal("Add-on quest").server());
         assertEquals("no.such.key", RpText.tr("no.such.key").server());
         ServerLang.use("en_us");
         assertEquals("Invitation from Plovdiv. Open K → City.", RpText.tr("personage.city.notice.invited", "Plovdiv", RpText.menuKey()).server());
      } finally {
         ServerLang.use(RpConfig.get().serverLanguage());
      }
   }

   @Test
   void formatHandlesPositionsAndPercent() {
      StringBuilder out = new StringBuilder();
      ServerLang.format("%2$s, %1$s: 50%% %s", List.of("a", "b"), out);
      assertEquals("b, a: 50% a", out.toString());
   }

   @Test
   void questRequirementsKeepTranslationKeysAcrossTheWire() throws IOException {
      QuestCatalog.Board board = new QuestCatalog.Board();
      board.offered.add("WARRIOR-2-0");
      QuestCatalog.Entry entry = QuestCatalog.view(new RpData(), board).getFirst();
      QuestCatalog.Entry received = RpData.JSON.fromJson(RpData.JSON.toJson(entry), QuestCatalog.Entry.class);
      RpText requirement = RpText.decode(received.requirement());
      assertEquals("personage.stat.requirement", requirement.key());
      assertEquals("8", requirement.args().getFirst().text());
      assertEquals(Profession.Stat.AGI.shortText(), requirement.args().get(1));
      assertKeys(requirement, lang("en_us"));
      assertEquals(RpText.literal("8 AGI"), RpText.decode("8 AGI"), "legacy plain requirements remain readable");
   }

   @Test
   void equipmentActionsResolveInBothLanguages() {
      try {
         ServerLang.use("en_us");
         assertEquals("Mining", Equipment.Action.MINE.text().server());
         assertEquals("Ranged", Equipment.Action.RANGED.text().server());
         ServerLang.use("bg_bg");
         assertEquals("Копаене", Equipment.Action.MINE.text().server());
         assertEquals("Далечен бой", Equipment.Action.RANGED.text().server());
      } finally {
         ServerLang.use(RpConfig.get().serverLanguage());
      }
   }

   @Test
   void storedNoticesSurviveAndLegacyTextStays() {
      RpText notice = RpText.tr("personage.city.notice.new_consul", "Пловдив", RpText.literal("Иван"));
      assertEquals(notice, RpText.decode(notice.encode()));
      assertEquals(RpText.literal("Град Пловдив беше разпуснат."), RpText.decode("Град Пловдив беше разпуснат."));
      assertEquals(RpText.literal("personage-text:{broken"), RpText.decode("personage-text:{broken"));
   }
}
