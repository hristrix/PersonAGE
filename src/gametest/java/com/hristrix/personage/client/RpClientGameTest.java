package com.hristrix.personage.client;

import com.hristrix.personage.client.screen.CharacterScreen;
import com.hristrix.personage.client.screen.StatsScreen;
import com.hristrix.personage.client.ui.CityColorWheel;
import com.hristrix.personage.GameTestProbe;
import com.mojang.blaze3d.platform.InputConstants;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Drives the real RP UI with mouse and keyboard events in a singleplayer world. */
public class RpClientGameTest implements FabricClientGameTest {
   private final List<String> failures = new ArrayList<>();
   private int shot;

   @Override
   public void runTest(ClientGameTestContext context) {
      // The singleplayer flow runs in Bulgarian and clicks the original 1.9.2 labels, so it also
      // proves bg_bg.json reproduces the old UI text. The dedicated-server flow runs in English.
      this.language(context, "bg_bg");
      this.check("bg_bg dossier title", "PersonAGE · Досие", context.computeOnClient(c -> Component.translatable("personage.dossier.title").getString()));
      this.check("bg_bg literal percent", true, context.computeOnClient(c -> Component.translatable("personage.skill.warrior.0.4").getString().endsWith("+1/2/3/4/5% щети.")));
      Path save;
      try (TestSingleplayerContext world = context.worldBuilder().create()) {
         world.getConnection().waitForChunksRender();
         save = world.getServer().computeOnServer(GameTestProbe::saveFile);

         // New players get the character screen automatically.
         context.waitFor(client -> client.gui.screen() instanceof CharacterScreen, 1200);
         this.shot(context, "identity-initial");

         // Name: mouse focus + Cyrillic typing.
         this.click(context, "RP име");
         context.getInput().typeChars("Иван Тестов");
         this.check("name field", "Иван Тестов", this.fieldValue(context, "RP име"));
         // Control: vanilla EditBox paste, to tell harness/clipboard problems from NumericEditBox ones.
         this.paste(context, "Петър");
         this.check("vanilla name field paste", "Петър", this.fieldValue(context, "RP име"));
         this.paste(context, "Иван Тестов");
         this.check("vanilla name field paste back", "Иван Тестов", this.fieldValue(context, "RP име"));

         // Height: digits only, at most 3 (1.9.2 filter "[0-9]{0,3}").
         this.click(context, "Ръст");
         this.selectAll(context);
         context.getInput().typeChars("1a8x05");
         this.check("height typed '1a8x05' over selection", "180", this.fieldValue(context, "Ръст"));
         this.paste(context, "17z");
         this.check("height paste '17z' rejected", "180", this.fieldValue(context, "Ръст"));
         this.paste(context, "172");
         this.check("height paste '172' replaces selection", "172", this.fieldValue(context, "Ръст"));
         context.getInput().pressKey(InputConstants.KEY_BACKSPACE);
         context.getInput().typeChars("9");
         this.check("height backspace + '9'", "179", this.fieldValue(context, "Ръст"));
         this.check("height responder", "179", this.privateField(context, "heightCm"));
         this.shot(context, "identity-filled");

         this.click(context, "Напред ›");
         this.check("page after identity", "1", this.privateField(context, "page"));
         this.click(context, "Аристократ");
         this.check("primary class", "NOBLE", this.privateField(context, "primary"));
         this.shot(context, "classes-noble");
         this.click(context, "Напред ›");
         this.check("page after classes", "2", this.privateField(context, "page"));
         this.shot(context, "start-zone");
         this.click(context, "Създай персонаж");

         int waited = context.waitFor(client -> !(client.gui.screen() instanceof CharacterScreen), 1200);
         log("character screen closed after " + waited + " ticks");
         world.getConnection().waitForChunksRender();
         String heroes = world.getServer().computeOnServer(GameTestProbe::heroes);
         log("server heroes: " + heroes);
         this.check("server hero", true, heroes.contains("Иван Тестов|179|NOBLE|MINER"));
         // Successful creation opens the dossier. Close it before testing the in-world key binding.
         context.waitFor(client -> client.gui.screen() instanceof StatsScreen, 200);
         context.getInput().pressKey(InputConstants.KEY_ESCAPE);
         context.waitFor(client -> client.gui.screen() == null, 100);
         this.shot(context, "in-world-after-create");

         // K opens the RP menu.
         context.getInput().pressKey(InputConstants.KEY_K);
         context.waitFor(client -> client.gui.screen() instanceof StatsScreen, 200);
         this.check("K opens StatsScreen", true, context.computeOnClient(c -> c.gui.screen() instanceof StatsScreen));
         this.shot(context, "stats-combat");
         this.tabKeys(context);
         for (String tab : List.of("Умения", "Дневник")) {
            this.click(context, tab);
            this.shot(context, "stats-" + tab);
         }
         if (this.tryClick(context, "Куестове")) {
            this.shot(context, "stats-quests");
         }

         // City: found a city with the default colour (gold), then the 5-digit poll field.
         this.click(context, "Град");
         this.shot(context, "city-none");
         this.click(context, "Създай свое село");
         this.click(context, "Име на града");
         context.getInput().typeChars("Пловдив");
         this.cityColors(context);
         this.shot(context, "city-found-form");
         this.click(context, "Основи село");
         for (int i = 0; i < 20 && !world.getServer().computeOnServer(GameTestProbe::villages).contains("Пловдив"); i++) {
            context.waitTicks(10);
         }
         String villages = world.getServer().computeOnServer(GameTestProbe::villages);
         log("server villages: " + villages);
         this.check("city founded with legacy colour name", true, villages.contains("Пловдив|gold|members=1"));
         context.waitTicks(20);
         this.shot(context, "city-founded");

         this.click(context, "Гласувания");
         this.shot(context, "city-votes");
         if (this.tryClick(context, "Допитване до гражданите")) {
            context.waitTicks(5);
            this.click(context, "Минути");
            this.selectAll(context);
            context.getInput().typeChars("12a34567");
            this.check("poll minutes '[0-9]{0,5}'", "12345", this.fieldValue(context, "Минути"));
            this.shot(context, "city-poll-form");
         } else {
            this.failures.add("poll button 'Допитване до гражданите' not found");
         }


         context.getInput().pressKey(InputConstants.KEY_ESCAPE);
         context.waitFor(client -> client.gui.screen() == null, 100);
         world.getServer().runCommand("give @a personage:copper_hammer");
         world.getServer().runCommand("give @a minecraft:goat_horn[minecraft:instrument=\"personage:merchant_vex\"]");
         context.waitTicks(10);
         this.shot(context, "hud-hotbar");
         this.audit(context, "bg", true);
      }

      // Leaving the world saves the RP store.
      try {
         String json = Files.readString(save);
         log("characters.json bytes=" + json.length());
         this.check("characters.json written on world close", true, json.contains("Иван Тестов") && json.contains("Пловдив"));
      } catch (Exception e) {
         this.failures.add("characters.json not readable: " + e);
      }

      this.language(context, "en_us");
      this.check("en_us dossier title", "PersonAGE · Dossier", context.computeOnClient(c -> Component.translatable("personage.dossier.title").getString()));

      // Multiplayer: client and dedicated server talk over a real network connection.
      try (TestDedicatedServerContext server = context.worldBuilder().createServer();
           TestDedicatedServerConnection connection = server.connect()) {
         connection.waitForChunksRender();
         int ticks = context.waitFor(client -> client.gui.screen() instanceof CharacterScreen, 1200);
         log("dedicated: character screen after " + ticks + " ticks");
         this.shot(context, "dedicated-identity");
         this.click(context, "RP name");
         context.getInput().typeChars("Мария");
         this.click(context, "Next ›");
         this.click(context, "Next ›");
         this.shot(context, "dedicated-start-zone-en");
         this.click(context, "Create character");
         context.waitFor(client -> !(client.gui.screen() instanceof CharacterScreen), 1200);
         String heroes = server.computeOnServer(GameTestProbe::heroes);
         log("dedicated heroes: " + heroes);
         this.check("dedicated server hero", true, heroes.contains("Мария|175|WARRIOR|MINER"));
         context.waitFor(client -> client.gui.screen() instanceof StatsScreen, 100);
         this.shot(context, "dedicated-stats");
         if (!(context.computeOnClient(c -> c.gui.screen()) instanceof StatsScreen)) {
            context.getInput().pressKey(InputConstants.KEY_K);
            context.waitFor(client -> client.gui.screen() instanceof StatsScreen, 200);
         }

         this.allocations(context);

         this.click(context, "Skills");
         this.shot(context, "dedicated-skills-en");
         this.click(context, "Journal");
         this.tryClick(context, "Quests");
         this.shot(context, "dedicated-quests-en");
         this.click(context, "City");
         this.shot(context, "dedicated-city-en");
         this.audit(context, "en", true);
      }

      log("failures: " + this.failures.size());
      this.failures.forEach(f -> log("FAIL " + f));
      if (!this.failures.isEmpty()) {
         throw new AssertionError(String.join("\n", this.failures));
      }
   }

   /** Window sizes for the layout audit; the GUI sizes are 320×240 (the smallest Minecraft allows), 427×240, 550×310 and 533×300. */
   private static final int[][] SIZES = {{640, 480}, {854, 480}, {1100, 620}, {1600, 900}};

   /**
    * Every screen, tab and city page at every size must have no overlapping text, icons or controls and nothing
    * outside its frame. Screenshots of the main pages are kept for a visual check.
    */
   private void audit(ClientGameTestContext context, String language, boolean gallery) {
      for (int[] size : SIZES) {
         context.getInput().resizeWindow(size[0], size[1]);
         context.waitTicks(5);
         String gui = context.computeOnClient(c -> c.getWindow().getGuiScaledWidth() + "x" + c.getWindow().getGuiScaledHeight());
         List<String> issues = context.computeOnClient(LayoutAudit::run);
         log("layout " + language + " " + gui + ": " + issues.size() + " problems");
         for (int i = 0; i < issues.size(); i++) {
            if (i < 40) {
               log("  " + issues.get(i));
            }
            this.failures.add("layout " + language + " " + gui + " " + issues.get(i));
         }
         if (gallery && (size[0] == 640 || size[0] == 1100)) {
            this.gallery(context, language + "-" + gui);
         }
      }
      context.getInput().resizeWindow(854, 480);
      context.waitTicks(5);
   }

   private void gallery(ClientGameTestContext context, String tag) {
      for (int page = 0; page <= 2; page++) {
         int shown = page;
         context.runOnClient(c -> {
            CharacterScreen screen = new CharacterScreen(false);
            c.gui.setScreen(screen);
            screen.showForAudit(shown, shown == 1, "");
         });
         this.shot(context, tag + "-character-" + page);
      }
      String[] tabs = {"combat", "skills", "xp", "quests"};
      for (int i = 0; i < tabs.length; i++) {
         int tab = i;
         context.runOnClient(c -> {
            StatsScreen screen = new StatsScreen();
            c.gui.setScreen(screen);
            screen.showTab(tab < 2 ? tab : 3);
            screen.showJournal(tab == 3, false);
         });
         this.shot(context, tag + "-stats-" + tabs[i]);
      }
      String[][] pages = {{"HOME", "consul"}, {"PEOPLE", "consul"}, {"RESULTS", "consul"}, {"POLL", "consul"}, {"CONFIRM", "consul"}, {"HOME", "letter"}};
      for (String[] page : pages) {
         context.runOnClient(c -> {
            StatsScreen screen = new StatsScreen();
            c.gui.setScreen(screen);
            screen.showTab(2);
            boolean letter = page[1].equals("letter");
            screen.cityPanel().receiveForAudit(LayoutAudit.city(!letter, !letter, letter ? LayoutAudit.letter() : null, null, 0L, true));
            screen.cityPanel().showForAudit(page[0], LayoutAudit.CURRENT, page[0].equals("HOME") ? "" : LayoutAudit.LONG_TEXT);
         });
         this.shot(context, tag + "-city-" + page[0].toLowerCase() + "-" + page[1]);
      }
      context.runOnClient(c -> {
         if (c.gui.screen() instanceof StatsScreen screen) {
            screen.cityPanel().receiveForAudit(null);
         }
         c.gui.setScreen(null);
      });
      context.waitTicks(2);
   }

   private void language(ClientGameTestContext context, String code) {
      context.runOnClient(client -> {
         client.options.languageCode = code;
         client.getLanguageManager().setSelected(code);
      });
      context.computeOnClient(Minecraft::reloadResourcePacks);
      context.waitFor(client -> client.getLanguageManager().getSelected().equals(code) && client.gui.overlay() == null, 1200);
      context.waitTicks(5);
      log("language " + code);
   }

   private static void log(String message) {
      System.out.println("[RPGT] " + message);
   }

   private void check(String what, Object expected, Object actual) {
      boolean ok = String.valueOf(expected).equals(String.valueOf(actual));
      log((ok ? "ok   " : "FAIL ") + what + ": expected=" + expected + " actual=" + actual);
      if (!ok) {
         this.failures.add(what + ": expected " + expected + " but was " + actual);
      }
   }

   private void shot(ClientGameTestContext context, String name) {
      // Capture the mod, without unrelated chat-verification/tutorial toast overlays.
      context.runOnClient(client -> client.gui.toastManager().clear());
      context.getInput().setCursorPos(0, 0);
      context.waitTicks(3);
      Path path = context.takeScreenshot(String.format("%02d-%s", ++this.shot, name));
      log("screenshot " + path);
   }

   /** Real input and a real server: the visual redesign must preserve draft and commit behavior. */
   private void allocations(ClientGameTestContext context) {
      this.click(context, "Combat profile");
      String stats = this.privateField(context, "statDraft");
      this.click(context, "+");
      this.check("stat allocation changes draft", false, stats.equals(this.privateField(context, "statDraft")));
      this.click(context, "−");
      this.check("stat refund restores draft", stats, this.privateField(context, "statDraft"));

      this.click(context, "Skills");
      int initial = context.computeOnClient(c -> RpClient.view.skills()[0]);
      String skills = this.privateField(context, "skillDrafts");
      String first = this.firstSkill(context);
      this.click(context, first);
      this.check("skill click changes draft", false, skills.equals(this.privateField(context, "skillDrafts")));
      this.check("skill draft not sent early", initial, context.computeOnClient(c -> RpClient.view.skills()[0]));
      String invested = this.privateField(context, "skillDrafts");
      this.click(context, this.firstSkill(context));
      this.check("left-click with no free points preserves draft", invested, this.privateField(context, "skillDrafts"));
      context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
      context.waitTicks(3);
      this.check("right-click refunds draft", skills, this.privateField(context, "skillDrafts"));

      context.getInput().scroll(1);
      context.waitTicks(3);
      this.check("wheel invests skill", false, skills.equals(this.privateField(context, "skillDrafts")));
      context.getInput().scroll(-1);
      context.waitTicks(3);
      this.check("wheel refunds draft", skills, this.privateField(context, "skillDrafts"));

      String refunded = this.firstSkill(context);
      context.runOnClient(c -> c.gui.screen().setFocused(find(c, refunded)));
      context.getInput().pressKey(InputConstants.KEY_RETURN);
      context.waitTicks(3);
      this.check("keyboard invests skill", false, skills.equals(this.privateField(context, "skillDrafts")));
      context.getInput().pressKey(InputConstants.KEY_K);
      context.waitFor(c -> c.gui.screen() == null && RpClient.view.skills()[0] == initial + 1, 200);
      this.check("K commits skill to server", initial + 1, context.computeOnClient(c -> RpClient.view.skills()[0]));
      context.getInput().pressKey(InputConstants.KEY_K);
      context.waitFor(c -> c.gui.screen() instanceof StatsScreen, 200);
      this.click(context, "Skills");
      String committed = this.privateField(context, "skillDrafts");
      this.click(context, this.firstSkill(context)); // No free points: left-click must not allocate.
      context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
      context.waitTicks(3);
      this.check("committed skills cannot be refunded", committed, this.privateField(context, "skillDrafts"));

      context.getInput().resizeWindow(1100, 620);
      context.waitTicks(3);
      this.click(context, "Combat profile");
      int initialStat = context.computeOnClient(c -> RpClient.view.stats().get("STR"));
      this.click(context, "+");
      this.click(context, context.computeOnClient(c -> Component.translatable("personage.ledger.save_close").getString()));
      context.waitFor(c -> c.gui.screen() == null && RpClient.view.stats().get("STR") == initialStat + 1, 200);
      this.check("footer commits stat to server", initialStat + 1, context.computeOnClient(c -> RpClient.view.stats().get("STR")));
      context.getInput().pressKey(InputConstants.KEY_K);
      context.waitFor(c -> c.gui.screen() instanceof StatsScreen, 200);
   }

   /** Exercise every sector, then keyboard wraparound; finish on the founding flow's gold colour. */
   private void cityColors(ClientGameTestContext context) {
      for (int i = 0; i < CityColorWheel.COLORS.length; i++) {
         final int index = i;
         double[] pos = context.computeOnClient(client -> {
            CityColorWheel wheel = colorWheel(client);
            double scale = (double)client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth();
            double angle = index * Math.PI / 8.0;
            return new double[]{
               (wheel.getX() + wheel.getWidth() * (0.5 + Math.sin(angle) * 0.38)) * scale,
               (wheel.getY() + wheel.getHeight() * (0.5 - Math.cos(angle) * 0.38)) * scale
            };
         });
         context.getInput().setCursorPos(pos[0], pos[1]);
         context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
         this.check("city colour sector " + i, true, context.computeOnClient(c -> colorWheel(c).getMessage().getString()
            .equals(Component.translatable("personage.city.color_wheel", CityColorWheel.name(index)).getString())));
      }
      context.runOnClient(c -> c.gui.screen().setFocused(colorWheel(c)));
      context.getInput().pressKey(InputConstants.KEY_RIGHT);
      this.checkCityColor(context, 0, "city colour right wraps");
      context.getInput().pressKey(InputConstants.KEY_LEFT);
      this.checkCityColor(context, 15, "city colour left wraps");
      for (int i = 0; i < 3; i++) {
         context.getInput().pressKey(InputConstants.KEY_RIGHT);
      }
      this.checkCityColor(context, 2, "city colour restored to gold");
   }

   private void checkCityColor(ClientGameTestContext context, int index, String what) {
      this.check(what, true, context.computeOnClient(c -> colorWheel(c).getMessage().getString()
         .equals(Component.translatable("personage.city.color_wheel", CityColorWheel.name(index)).getString())));
   }

   private static CityColorWheel colorWheel(Minecraft client) {
      return client.gui.screen().children().stream().filter(CityColorWheel.class::isInstance)
         .map(CityColorWheel.class::cast).findFirst().orElseThrow();
   }

   private String firstSkill(ClientGameTestContext context) {
      return context.computeOnClient(c -> {
         String description = Component.translatable("personage.skill.warrior.0.4").getString();
         return c.gui.screen().children().stream().filter(child -> child instanceof AbstractWidget)
            .map(child -> ((AbstractWidget)child).getMessage().getString())
            .filter(label -> label.startsWith(description)).findFirst().orElseThrow();
      });
   }

   private void selectAll(ClientGameTestContext context) {
      this.shortcut(context, InputConstants.KEY_A);
   }

   /**
    * The 26.3 test harness always sends KeyEvents with modifiers = 0, so Ctrl shortcuts never reach widgets
    * through TestInput. Deliver a real Ctrl+key KeyEvent through the screen, which routes it to the focused widget.
    * Minecraft matches shortcuts by the Latin key code ('a', 'v'); taking it from the active keyboard layout
    * would give 'а' on a Cyrillic layout, so the code is derived from the letter instead.
    */
   private void shortcut(ClientGameTestContext context, int key) {
      int latin = 'a' + (key - InputConstants.KEY_A);
      context.runOnClient(client -> client.gui.screen().keyPressed(new KeyEvent(key, latin, InputConstants.MOD_CONTROL)));
      context.waitTick();
   }

   private void paste(ClientGameTestContext context, String text) {
      // Another program can hold the Windows clipboard for a moment; retry instead of pasting stale text.
      String held = null;
      for (int attempt = 0; attempt < 40 && !text.equals(held); attempt++) {
         context.runOnClient(client -> client.keyboardHandler.setClipboard(text));
         context.waitTicks(attempt == 0 ? 1 : 5);
         held = context.computeOnClient(client -> client.keyboardHandler.getClipboard());
      }

      log("clipboard now: " + held);
      if (!text.equals(held)) {
         this.failures.add("system clipboard unavailable, could not paste '" + text + "'");
      }
      this.selectAll(context);
      log("selected: '" + context.computeOnClient(client -> client.gui.screen() != null && client.gui.screen().getFocused() instanceof EditBox box ? box.getHighlighted() + "' focused=" + box.getMessage().getString() : "<no focused EditBox>"));
      this.shortcut(context, InputConstants.KEY_V);
   }

   private void click(ClientGameTestContext context, String label) {
      if (!this.tryClick(context, label)) {
         String screen = context.computeOnClient(c -> c.gui.screen() == null ? "none" : c.gui.screen().getClass().getSimpleName());
         this.failures.add("no visible widget '" + label + "' on " + screen);
         log("FAIL no widget '" + label + "' on " + screen);
      }
   }

   /** A real mouse click at the widget's centre, converted from GUI to window coordinates. */
   private boolean tryClick(ClientGameTestContext context, String label) {
      double[] pos = context.computeOnClient(client -> {
         AbstractWidget widget = find(client, label);
         if (widget == null) {
            return null;
         }
         double scale = (double)client.getWindow().getScreenWidth() / client.getWindow().getGuiScaledWidth();
         return new double[]{(widget.getX() + widget.getWidth() / 2.0) * scale, (widget.getY() + widget.getHeight() / 2.0) * scale};
      });
      if (pos == null) {
         return false;
      }
      context.getInput().setCursorPos(pos[0], pos[1]);
      context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
      context.waitTicks(3);
      log("clicked '" + label + "'");
      return true;
   }

   private static AbstractWidget find(Minecraft client, String label) {
      Screen screen = client.gui.screen();
      if (screen == null) {
         return null;
      }
      for (GuiEventListener child : screen.children()) {
         if (child instanceof AbstractWidget widget && widget.visible) {
            String text = widget.getMessage().getString();
            if (text.equals(label) || text.equals("◆ " + label)) {
               return widget;
            }
         }
      }
      return null;
   }

   private String fieldValue(ClientGameTestContext context, String label) {
      return context.computeOnClient(client -> find(client, label) instanceof EditBox box ? box.getValue() : "<no field " + label + ">");
   }

   private String privateField(ClientGameTestContext context, String name) {
      return context.computeOnClient(client -> {
         Screen screen = client.gui.screen();
         if (!(screen instanceof CharacterScreen) && !(screen instanceof StatsScreen)) {
            return "<screen " + (screen == null ? "none" : screen.getClass().getSimpleName()) + ">";
         }
         try {
            Field field = screen.getClass().getDeclaredField(name);
            field.setAccessible(true);
            Object value = field.get(screen);
            return value instanceof int[][] matrix ? java.util.Arrays.deepToString(matrix) : String.valueOf(value);
         } catch (ReflectiveOperationException e) {
            return "<" + e + ">";
         }
      });
   }

   /** With the menu open on Combat: a tab key switches, closes on the second press and opens the menu in the world. */
   private void tabKeys(ClientGameTestContext context) {
      KeyMapping journal = RpKeys.tabs().get(StatsScreen.JOURNAL);
      context.runOnClient(c -> bind(journal, InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_J)));
      context.getInput().pressKey(InputConstants.KEY_J);
      context.waitTicks(3);
      this.check("tab key switches tab", StatsScreen.JOURNAL.toString(), this.privateField(context, "page"));
      context.getInput().pressKey(InputConstants.KEY_J);
      context.waitFor(c -> c.gui.screen() == null, 100);
      context.getInput().pressKey(InputConstants.KEY_J);
      context.waitFor(c -> c.gui.screen() instanceof StatsScreen, 100);
      this.check("tab key opens its tab", StatsScreen.JOURNAL.toString(), this.privateField(context, "page"));
      context.runOnClient(c -> bind(journal, InputConstants.UNKNOWN));
   }

   private static void bind(KeyMapping key, InputConstants.Key input) {
      key.setKey(input);
      KeyMapping.resetMapping();
   }
}
