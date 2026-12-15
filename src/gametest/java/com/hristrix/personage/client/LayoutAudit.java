package com.hristrix.personage.client;

import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.city.CityWire;
import com.hristrix.personage.client.screen.CharacterScreen;
import com.hristrix.personage.client.screen.CityPanel;
import com.hristrix.personage.client.screen.StatsScreen;
import com.hristrix.personage.network.RpNetwork;
import com.hristrix.personage.quest.QuestCatalog;
import com.hristrix.personage.text.RpText;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;

/**
 * Opens every PersonAGE screen, tab and city page with normal and worst-case data (longest names, long quest
 * titles, every class, full lists, long messages) and collects the layout problems the screens report.
 */
final class LayoutAudit {
   static final String LONG_NAME = "Александър Константинов-Пет";
   static final String LONG_CITY = "Велико Търново над Янтра Дун";
   static final String LONG_TEXT = "Това е много дълго съобщение от сървъра, което проверява дали текстът се побира без да покрива бутоните и полетата на екрана.";
   static final UUID CURRENT = UUID.nameUUIDFromBytes("current".getBytes());
   static final UUID CLOSED = UUID.nameUUIDFromBytes("closed".getBytes());

   private LayoutAudit() {
   }

   /** Every screen at the current window size; returns "where: problem" lines. */
   static List<String> run(Minecraft client) {
      List<String> issues = new ArrayList<>();
      RpNetwork.View real = RpClient.view;
      try {
         characters(client, issues);
         if (real != null) {
            stats(client, real, issues);
            city(client, real, issues);
         }
      } finally {
         RpClient.view = real;
         client.gui.setScreen(null);
      }
      return issues;
   }

   private static void collect(List<String> issues, String where, List<String> found) {
      found.forEach(issue -> issues.add(where + ": " + issue));
   }

   private static void characters(Minecraft client, List<String> issues) {
      CharacterScreen screen = new CharacterScreen(false);
      client.gui.setScreen(screen);
      for (int page = 0; page <= 2; page++) {
         for (boolean second : new boolean[]{false, true}) {
            for (String message : new String[]{"", LONG_TEXT}) {
               screen.showForAudit(page, second, message);
               collect(issues, "character page " + page + (second ? " second" : "") + (message.isEmpty() ? "" : " +message"), screen.layoutIssues());
            }
         }
      }
      CharacterScreen replacement = new CharacterScreen(true);
      client.gui.setScreen(replacement);
      for (String message : new String[]{"", LONG_TEXT}) {
         replacement.showForAudit(1, true, message);
         collect(issues, "second-class screen" + (message.isEmpty() ? "" : " +message"), replacement.layoutIssues());
      }
   }

   private static void stats(Minecraft client, RpNetwork.View real, List<String> issues) {
      List<RpNetwork.View> views = new ArrayList<>();
      views.add(real);
      views.add(with(real, LONG_NAME, real.primary(), "", true));
      for (Profession job : Profession.values()) {
         Profession second = job == Profession.BARD ? Profession.MINER : Profession.BARD;
         views.add(with(real, LONG_NAME, job.name(), second.name(), true));
      }
      for (RpNetwork.View view : views) {
         RpClient.view = view;
         StatsScreen screen = new StatsScreen();
         client.gui.setScreen(screen);
         String who = view.primary() + "/" + (view.secondary().isBlank() ? "-" : view.secondary()) + (view == real ? " (real)" : "");
         screen.showTab(0);
         collect(issues, "stats " + who + " combat", screen.layoutIssues());
         screen.showTab(1);
         for (boolean tree : view.secondary().isBlank() ? new boolean[]{false} : new boolean[]{false, true}) {
            screen.showJournal(false, tree);
            collect(issues, "stats " + who + " skills " + (tree ? "second" : "main"), screen.layoutIssues());
         }
         screen.showTab(3);
         for (boolean quests : new boolean[]{false, true}) {
            screen.showJournal(quests, false);
            collect(issues, "stats " + who + " journal " + (quests ? "quests" : "xp"), screen.layoutIssues());
         }
      }
   }

   /** A copy of {@code v} with another name and classes, optionally with longer quest and XP rows. */
   static RpNetwork.View with(RpNetwork.View v, String name, String primary, String secondary, boolean stress) {
      List<QuestCatalog.Entry> quests = new ArrayList<>(v.quests());
      List<Experience.XpRow> rows = new ArrayList<>();
      for (Experience.XpRow row : v.xpRows()) {
         rows.add(stress ? new Experience.XpRow(row.source(), row.label(), 99999, 99999, 99999, 9999) : row);
      }
      if (stress) {
         quests.add(0, new QuestCatalog.Entry("audit-1", RpText.literal(LONG_TEXT), primary, 9999, 9999, true, false, RpText.literal(LONG_TEXT), "WIT 50", 99999));
         quests.add(1, new QuestCatalog.Entry("audit-2", RpText.literal(LONG_CITY), primary, 0, 9999, false, true, null, null, 0));
      }
      return new RpNetwork.View(
         name, v.height(), primary, secondary, v.xp(), v.level(), v.xpHere(), v.xpNext(), v.mainPoints(), v.tradePoints(), v.stats(), v.baseStats(),
         rows, quests, v.questsCompleted(), v.playtimeSeconds(), v.afk(), v.city(), v.members(), v.invitations(), v.names(), v.message(), v.horns(),
         stress ? LONG_CITY : v.dungeon(), v.totems(), v.customRules(), v.uncappedXp(), v.xpMultiplier(), v.skills(), v.combatTimers(), v.secondSkills(),
         v.activeSpec(), v.specSwitchUntil(), v.cityLimit(), v.settings()
      );
   }

   private static void city(Minecraft client, RpNetwork.View real, List<String> issues) {
      StatsScreen screen = new StatsScreen();
      client.gui.setScreen(screen);
      screen.showTab(2);
      CityPanel panel = screen.cityPanel();
      List<Case> cases = new ArrayList<>();
      cases.add(new Case("no city", () -> city(false, false, null, null, 0L, true), List.of("HOME", "FOUND")));
      cases.add(new Case("member", () -> city(true, false, null, null, 0L, true), List.of("HOME", "VOTES", "RESULTS", "ARCHIVE", "ELECTION", "CONFIRM")));
      cases.add(new Case("consul", () -> city(true, true, null, null, 0L, true), CityPanel.pages()));
      cases.add(new Case("consul, empty lists", () -> city(true, true, null, null, 0L, false), CityPanel.pages()));
      cases.add(new Case("consul, transfer offered", () -> city(true, true, null, null, System.currentTimeMillis() + 90_000L, true), List.of("TRANSFER")));
      cases.add(new Case("invitation letter", () -> city(false, false, letter(), null, 0L, true), List.of("HOME")));
      cases.add(new Case("transfer letter", () -> city(true, false, null, letter(), 0L, true), List.of("HOME")));
      for (Case c : cases) {
         for (String page : c.pages()) {
            for (UUID poll : page.equals("RESULTS") ? new UUID[]{CURRENT, CLOSED} : new UUID[]{null}) {
               panel.receiveForAudit(c.view().get());
               panel.showForAudit(page, poll, LONG_TEXT);
               collect(issues, "city " + c.name() + " " + page + (poll == null ? "" : poll.equals(CURRENT) ? " active" : " closed"), screen.layoutIssues());
            }
         }
      }
      panel.receiveForAudit(null);
   }

   static CityWire.Letter letter() {
      return new CityWire.Letter(LONG_CITY, "dark_aqua", LONG_NAME, UUID.randomUUID(), UUID.randomUUID(), System.currentTimeMillis() + 100_000L);
   }

   static CityWire.View city(boolean member, boolean steward, CityWire.Letter invitation, CityWire.Letter transfer, long transferPending, boolean full) {
      List<CityWire.Person> members = new ArrayList<>();
      List<CityWire.Person> nearby = new ArrayList<>();
      List<CityWire.Person> successors = new ArrayList<>();
      List<CityWire.Entry> pending = new ArrayList<>();
      List<CityWire.Entry> history = new ArrayList<>();
      List<CityWire.Ballot> archived = new ArrayList<>();
      long now = System.currentTimeMillis();
      if (full) {
         for (int i = 0; i < 9; i++) {
            members.add(new CityWire.Person(UUID.randomUUID(), LONG_NAME, "LongAccountName" + i, i % 2 == 0, i == 0));
            successors.add(new CityWire.Person(UUID.randomUUID(), LONG_NAME, "LongAccountName" + i, true, false));
            pending.add(new CityWire.Entry(UUID.randomUUID(), LONG_NAME, now, "pending"));
         }
         for (int i = 0; i < CityWire.PAGE_SIZE; i++) {
            nearby.add(new CityWire.Person(UUID.randomUUID(), LONG_NAME, "LongAccountName" + i, true, false));
            history.add(new CityWire.Entry(UUID.randomUUID(), LONG_NAME, now, "capacity"));
            archived.add(ballot(i == 0 ? CLOSED : UUID.randomUUID(), 4, "finished"));
         }
      }
      List<CityWire.Choice> candidates = new ArrayList<>();
      for (int i = 0; i < 9; i++) {
         candidates.add(new CityWire.Choice(UUID.randomUUID(), LONG_NAME, i * 3));
      }
      CityWire.Ballot election = full ? new CityWire.Ballot(UUID.randomUUID(), RpText.literal(LONG_TEXT), candidates, 1, now + 3_600_000L, 0L, "active") : null;
      CityWire.Ballot current = full ? ballot(CURRENT, 4, "active") : null;
      return new CityWire.View(
         member ? LONG_CITY : "", "dark_aqua", member ? LONG_NAME : "—", steward, !member, 99, 99, 99, 99, 3, invitation, transfer, transferPending,
         members, nearby, full ? 12 : 0, successors, pending, history, full ? 12 : 0, election, current, archived, full ? 11 : 0, 0, null, false
      );
   }

   private static CityWire.Ballot ballot(UUID id, int options, String status) {
      List<CityWire.Choice> choices = new ArrayList<>();
      for (int i = 0; i < options; i++) {
         choices.add(new CityWire.Choice(UUID.randomUUID(), "Отговор " + (i + 1) + ": " + LONG_TEXT.substring(0, 44), 1000 * (i + 1)));
      }
      long now = System.currentTimeMillis();
      return new CityWire.Ballot(id, RpText.literal(LONG_TEXT), choices, 2, now + 7_200_000L, status.equals("active") ? 0L : now, status);
   }

   private record Case(String name, Supplier<CityWire.View> view, List<String> pages) {
   }
}
