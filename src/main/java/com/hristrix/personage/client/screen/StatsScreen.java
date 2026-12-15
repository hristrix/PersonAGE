package com.hristrix.personage.client.screen;

import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.city.CityWire;
import com.hristrix.personage.RpMod;
import com.hristrix.personage.api.client.MenuTab;
import com.hristrix.personage.client.RpClient;
import com.hristrix.personage.client.RpKeys;
import com.hristrix.personage.client.ui.Cut;
import com.hristrix.personage.client.ui.Flow;
import com.hristrix.personage.client.ui.Rect;
import com.hristrix.personage.client.ui.MenuTabs;
import com.hristrix.personage.client.ui.RpButton;
import com.hristrix.personage.client.ui.UiCanvas;
import com.hristrix.personage.client.ui.RpTheme;
import com.hristrix.personage.client.ui.SkillIcons;
import com.hristrix.personage.client.ui.Ui;
import com.hristrix.personage.network.RpNetwork;
import com.hristrix.personage.quest.QuestCatalog;
import com.hristrix.personage.text.RpText;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.Button.CreateNarration;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The RP menu. Layout: character header with the XP meter, a tab column on the left (icons only on narrow
 * windows) and the selected tab's content on the right.
 */
public final class StatsScreen extends Screen {
   public static final Identifier COMBAT = tabId("combat");
   public static final Identifier SKILLS = tabId("skills");
   public static final Identifier CITY = tabId("city");
   public static final Identifier JOURNAL = tabId("journal");
   private static final Item[] STAT_ICONS = new Item[]{Items.IRON_SWORD, Items.BOW, Items.IRON_CHESTPLATE, Items.TOTEM_OF_UNDYING};
   private static final String[] STAT_LABEL = new String[]{"personage.stat.str", "personage.stat.agi", "personage.stat.vit", "personage.stat.wit"};
   private static final int MAX_WIDTH = 540;
   private static final int MAX_HEIGHT = 300;
   /** Narrowest content area that still fits every tab; below it the tab column shows icons only. */
   private static final int MIN_CONTENT = 280;
   private static final int ROW = 18;
   private static final int ROW_GAP = 3;
   private static final int NODE_SIZE = 25;
   private static final int PATH_LOCKED = 0xFF535647;
   private static final int PATH_OPEN = 0xFFA78D56;
   private static final CreateNarration DEFAULT_SKILL_NARRATION = Supplier::get;
   private final EnumMap<Profession.Stat, Button> points = new EnumMap<>(Profession.Stat.class);
   private final List<RpButton> journalButtons = new ArrayList<>();
   private final Ui ui;
   private boolean questPage;
   private int questOffset;
   private int xpOffset;
   private int journalRows = 5;
   private final CityPanel city = new CityPanel(this);
   /** Built-in tabs first, then those of add-ons. */
   private final List<Tab> tabs = new ArrayList<>();
   private Identifier page;
   private int tabOffset;
   /** Whether the first tab still has to be told that it was opened. */
   private boolean opening = true;
   /** Whether the tab column must turn to the group with the current tab, which was opened by a key. */
   private boolean reveal = true;
   private final Set<Identifier> failedTabs = new HashSet<>();
   private Rect frame = new Rect(0, 0, 0, 0);
   private int headerBottom;
   private Rect tree = new Rect(0, 0, 0, 0);
   private int laneTop;
   private int laneGap;
   private int[][] skillDrafts;
   private int[][] skillStart;
   private int viewedSpec;
   private Button switchSpec;
   private boolean secondaryTree;
   private boolean submitted;
   private final Map<String, Integer> statDraft = new HashMap<>();
   private final Map<String, Integer> statStart = new HashMap<>();
   private final List<SkillPreview> skillPreviews = new ArrayList<>();
   private SkillPreview inspectedSkill;
   private String inspectedId = "";

   public StatsScreen() {
      this(COMBAT);
   }

   /** Opens the menu on a tab. */
   public StatsScreen(Identifier tab) {
      super(Component.translatable("personage.dossier.title"));
      this.ui = new Ui(this.font, widget -> this.addRenderableWidget(widget));
      this.page = tab;
      this.tabs.add(new Tab(COMBAT, Component.translatable("personage.tab.combat"), Items.IRON_SWORD, this::addStats, () -> {}, () -> {}, () -> true));
      this.tabs.add(new Tab(SKILLS, Component.translatable("personage.tab.skills"), Items.ENCHANTED_BOOK, this::addSkills, () -> {}, () -> {}, () -> true));
      this.tabs.add(new Tab(
         CITY, Component.translatable("personage.tab.city"), Items.BELL, area -> this.city.build(this.ui, area), this.city::open, () -> this.city.tick(false), () -> true
      ));
      this.tabs.add(new Tab(JOURNAL, Component.translatable("personage.tab.journal"), Items.WRITABLE_BOOK, this::addJournal, () -> {}, () -> {}, () -> true));
      for (MenuTab added : MenuTabs.all()) {
         this.tabs.add(new Tab(
            added.id(), added.title(), added.icon(), area -> added.build(new UiCanvas(this.ui, area, this::rebuild)), added::opened, added::tick, added::visible
         ));
      }
   }

   @Override
   protected void init() {
      this.points.clear();
      this.journalButtons.clear();
      this.skillPreviews.clear();
      this.inspectedSkill = null;
      RpNetwork.View view = RpClient.view;
      this.switchSpec = null;
      if (this.skillDrafts == null && view != null) {
         this.skillStart = new int[][]{(int[])view.skills().clone(), view.secondSkills() == null ? new int[6] : (int[])view.secondSkills().clone()};
         this.skillDrafts = new int[][]{(int[])this.skillStart[0].clone(), (int[])this.skillStart[1].clone()};
         this.viewedSpec = view.activeSpec();

         for (Entry<String, Integer> entry : view.stats().entrySet()) {
            int allocated = entry.getValue() - view.baseStats().getOrDefault(entry.getKey(), 0);
            this.statStart.put(entry.getKey(), allocated);
            this.statDraft.put(entry.getKey(), allocated);
         }
      }

      this.frame = Rect.centered(this.width, this.height, Math.min(MAX_WIDTH, this.width - 8), Math.min(MAX_HEIGHT, this.height - 8));
      Rect inner = this.frame.inset(10, 9);
      this.ui.reset(inner);
      Cut layout = new Cut(inner);
      Rect header = layout.top(30, 9);
      this.headerBottom = header.bottom() + 3;
      this.header(header);

      // The smallest windows keep every pixel for their existing controls and full tree.
      if (this.frame.h() >= 280) {
         Rect footer = layout.bottom(16, 5);
         this.ui.paint(context -> RpTheme.bar(context, footer));
         Cut f = new Cut(footer.inset(3, 0));
         String close = RpTheme.t("personage.ledger.save_close", RpKeys.menuName());
         this.ui.button(f.right(RpButton.fit(this.font, close, false), 8), close, this::onClose);
         this.ui.text(f.rest(), () -> RpTheme.t(this.pendingAllocation() ? "personage.ledger.pending" : "personage.dossier.title"),
            () -> this.pendingAllocation() ? RpTheme.GOLD : RpTheme.MUTED, Ui.Align.LEFT);
      }

      Cut body = new Cut(layout.rest());
      int labels = 0;
      List<Tab> shown = this.tabs.stream().filter(tab -> tab.visible.getAsBoolean()).toList();
      for (Tab tab : shown) {
         labels = Math.max(labels, RpButton.fit(this.font, tab.title.getString(), true));
      }
      boolean wide = body.width() - labels - 14 >= MIN_CONTENT;
      Rect navigation = body.left(wide ? labels + 6 : 22, 8);
      this.ui.paint(context -> RpTheme.navigation(context, new Rect(navigation.x() - 3, navigation.y() - 3, navigation.w() + 6, navigation.h() + 3)));
      Cut tabs = new Cut(navigation);
      int capacity = Math.max(2, (tabs.height() + 3) / 23);
      if (shown.size() > capacity) {
         // More tabs than fit: the last slot turns to the next group.
         int size = capacity - 1;
         if (this.reveal) {
            this.tabOffset = Math.max(0, shown.indexOf(this.current())) / size * size;
         }
         int from = this.tabOffset < shown.size() ? this.tabOffset : 0;
         int next = from + size < shown.size() ? from + size : 0;
         this.ui.button(tabs.bottom(20, 3), "…", () -> {
            this.tabOffset = next;
            this.rebuild();
         }).hint(Component.translatable("personage.tab.more"));
         shown = shown.subList(from, Math.min(shown.size(), from + size));
      }
      this.reveal = false;
      for (Tab entry : shown) {
         boolean open = entry == this.current();
         RpButton tab = this.ui.button(tabs.top(20, 3), entry.title.getString(), entry.icon, RpButton.Style.TAB, () -> this.open(entry));
         tab.navigation().selected(open);
         tab.active = !open;
         if (!wide) {
            tab.hint(entry.title);
         }
      }

      if (wide && tabs.height() > 35) {
         this.ui.text(tabs.bottom(Ui.LINE, 0), RpTheme.t("personage.brand"), RpTheme.MUTED);
      }

      Rect content = body.rest();
      Tab current = this.current();
      this.guard(current, () -> current.build.accept(content));
      if (this.failedTabs.contains(current.id)) {
         this.ui.text(content.bottom(Ui.LINE), RpTheme.t("personage.tab.failed"), RpTheme.RED);
      }

      this.update();
      if (this.opening) {
         this.opening = false;
         this.guard(current, current.opened);
      }
   }

   private static Identifier tabId(String name) {
      return Identifier.fromNamespaceAndPath("personage", name);
   }

   private Tab current() {
      Tab tab = this.visibleTab(this.page);
      return tab == null ? this.tabs.getFirst() : tab;
   }

   private Tab visibleTab(Identifier id) {
      return this.tabs.stream().filter(tab -> tab.id.equals(id) && tab.visible.getAsBoolean()).findFirst().orElse(null);
   }

   public boolean hasTab(Identifier id) {
      return this.visibleTab(id) != null;
   }

   /** A tab's key switches to it, or closes the menu if it is already open. */
   private boolean tabKey(Identifier id) {
      Tab tab = id == null ? null : this.visibleTab(id);
      if (tab == null) {
         return false;
      } else if (tab == this.current()) {
         this.onClose();
      } else {
         this.reveal = true;
         this.open(tab);
      }
      return true;
   }

   private void open(Tab tab) {
      this.page = tab.id;
      this.rebuild();
      this.guard(tab, tab.opened);
   }

   /** An add-on tab that fails is switched off until the menu is reopened; the rest of the menu keeps working. */
   private void guard(Tab tab, Runnable action) {
      if (tab.id.getNamespace().equals("personage")) {
         action.run();
      } else if (!this.failedTabs.contains(tab.id)) {
         try {
            action.run();
         } catch (RuntimeException error) {
            RpMod.LOG.error("Menu tab {} failed", tab.id, error);
            this.failedTabs.add(tab.id);
         }
      }
   }

   private void rebuild() {
      this.clearWidgets();
      this.init();
   }

   private static boolean ready(RpNetwork.View view) {
      return view != null && view.name() != null;
   }

   private void header(Rect header) {
      Cut h = new Cut(header);
      Rect crest = h.left(24, 8);
      this.ui.paint(context -> RpTheme.crest(context, crest));
      this.ui.icon(crest.top(24), Items.WRITTEN_BOOK);
      if (header.w() >= 420) {
         this.ui.button(h.right(16, 7).top(16), "×", this::onClose)
            .hint(Component.translatable("personage.ledger.save_close", RpKeys.menuName()));
      }
      Rect meter = h.bottom(5, 3);
      Rect first = h.top(Ui.LINE, 3);
      Cut second = new Cut(h.top(Ui.LINE, 0));
      int xpWidth = Math.max(
         this.font.width(RpTheme.t("personage.stats.xp", "000000", "000000")), this.font.width(RpTheme.t("personage.stats.max_level"))
      );
      Rect xp = second.right(Math.min(second.width() / 2, xpWidth + 2), 8);
      this.ui.text(first, () -> {
         RpNetwork.View view = RpClient.view;
         return ready(view) ? RpTheme.t("personage.dossier.name_level", view.name(), view.level()) : "";
      }, RpTheme.GOLD, Ui.Align.LEFT);
      this.ui.text(second.rest(), () -> {
         RpNetwork.View view = RpClient.view;
         if (!ready(view)) {
            return "";
         }
         return view.secondary().isBlank()
            ? RpTheme.t("personage.dossier.class_height", roleName(view.primary()), view.height())
            : RpTheme.t("personage.dossier.classes_height", roleName(view.primary()), roleName(view.secondary()), view.height());
      }, RpTheme.PAPER, Ui.Align.LEFT);
      this.ui.text(xp, () -> {
         RpNetwork.View view = RpClient.view;
         if (!ready(view)) {
            return "";
         }
         return view.level() == 50 ? RpTheme.t("personage.stats.max_level") : RpTheme.t("personage.stats.xp", view.xp(), view.xpNext());
      }, RpTheme.MUTED, Ui.Align.RIGHT);
      this.ui.paint(context -> {
         RpNetwork.View view = RpClient.view;
         if (ready(view)) {
            double fill = view.level() == 50 ? 1.0 : (double)(view.xp() - view.xpHere()) / (view.xpNext() - view.xpHere());
            RpTheme.meter(context, meter, fill);
         }
      });
   }

   private int remainingStats() {
      RpNetwork.View view = RpClient.view;
      return view == null
         ? 0
         : view.mainPoints()
            + this.statStart.values().stream().mapToInt(Integer::intValue).sum()
            - this.statDraft.values().stream().mapToInt(Integer::intValue).sum();
   }

   private boolean canAddStat(Profession.Stat stat) {
      return this.remainingStats() > 0 && this.statDraft.getOrDefault(stat.name(), 0) < 50;
   }

   private void addStats(Rect content) {
      if (!ready(RpClient.view)) {
         return;
      }
      Cut c = new Cut(content);
      this.ui.text(c.top(Ui.LINE, 7), () -> RpTheme.t("personage.stats.free_main", this.remainingStats()), RpTheme.GOLD, Ui.Align.LEFT);
      Rect grid = c.rest();
      int cardHeight = Math.clamp((grid.h() - 8) / 2, 30, 74);
      Rect[] rows = grid.top(cardHeight * 2 + 6).rows(2, 6);
      Profession.Stat[] stats = Profession.Stat.values();
      for (int i = 0; i < stats.length; i++) {
         Profession.Stat stat = stats[i];
         Rect card = rows[i / 2].columns(2, 8)[i % 2];
         this.ui.paint(context -> {
            RpTheme.card(context, card, false);
            if (this.statDraft.getOrDefault(stat.name(), 0) > this.statStart.getOrDefault(stat.name(), 0)) {
               context.fill(card.x() + 1, card.y() + 1, card.x() + 3, card.bottom() - 1, RpTheme.GREEN);
            }
         });
         Cut k = new Cut(card.inset(6, 5));
         boolean spacious = cardHeight >= 60;
         Rect[] buttons;
         Rect[] lines;
         if (spacious) {
            Cut title = new Cut(k.top(16, 7));
            this.ui.icon(title.left(16, 6), STAT_ICONS[i]);
            this.ui.text(title.rest(), RpTheme.t("personage.stat.heading", stat.shortText().component(), Component.translatable(STAT_LABEL[i])), RpTheme.PAPER);
            Rect formula = k.bottom(Ui.LINE, 4);
            buttons = k.right(39, 6).middle(16).columns(2, 3);
            this.ui.number(k.rest(), () -> Integer.toString(RpClient.view.baseStats().getOrDefault(stat.name(), 0)
               + this.statDraft.getOrDefault(stat.name(), 0)), RpTheme.GOLD);
            this.ui.text(formula, () -> RpTheme.t("personage.ledger.stat_parts", RpClient.view.baseStats().getOrDefault(stat.name(), 0),
               this.statDraft.getOrDefault(stat.name(), 0)), RpTheme.MUTED, Ui.Align.LEFT);
            lines = null;
         } else {
            this.ui.icon(k.left(16, 6), STAT_ICONS[i]);
            buttons = k.right(39, 6).middle(16).columns(2, 3);
            lines = k.rest().middle(Ui.LINE * 2 + 4).rows(2, 4);
         }
         ((Button)this.ui.button(buttons[0], "−", () -> {
            this.statDraft.merge(stat.name(), -1, Integer::sum);
            this.rebuild();
         })).active = this.statDraft.getOrDefault(stat.name(), 0) > this.statStart.getOrDefault(stat.name(), 0);
         this.points.put(stat, this.ui.button(buttons[1], "+", () -> {
            if (this.canAddStat(stat)) {
               this.statDraft.merge(stat.name(), 1, Integer::sum);
            }

            this.rebuild();
         }));
         if (lines != null) {
            this.ui.text(lines[0], RpTheme.t("personage.stat.heading", stat.shortText().component(), Component.translatable(STAT_LABEL[i])), RpTheme.PAPER);
            this.ui.text(lines[1], () -> {
            RpNetwork.View view = RpClient.view;
            if (view == null) {
               return "";
            }
            int base = view.baseStats().getOrDefault(stat.name(), 0);
            int value = base + this.statDraft.getOrDefault(stat.name(), 0);
            return RpTheme.t("personage.stat.breakdown", value, base, value - base);
            }, RpTheme.GOLD, Ui.Align.LEFT);
         }
      }
   }

   private boolean skillChange(int index, int delta, boolean apply) {
      RpNetwork.View view = RpClient.view;
      if (view != null && this.skillDrafts != null) {
         int[] next = (int[])this.skillDrafts[this.viewedSpec].clone();
         next[index] += delta;
         boolean good = next[index] >= this.skillStart[this.viewedSpec][index]
            && SkillTrees.valid(next, view.level(), view.primary().equals(Profession.BARD.name()), !view.secondary().isBlank());
         if (good && apply) {
            this.skillDrafts[this.viewedSpec] = next;
         }

         return good;
      } else {
         return false;
      }
   }

   /** Centre x of skill column 0..7. */
   private int skillColumn(int column) {
      return this.tree.x() + NODE_SIZE / 2 + column * (this.tree.w() - NODE_SIZE) / 7;
   }

   /** Centre y of lane 0 (shared skills), 1 (upper path) or 2 (lower path). */
   private int skillRow(int lane) {
      int upper = this.laneTop + Ui.LINE + 3 + NODE_SIZE / 2;
      int lower = upper + NODE_SIZE + this.laneGap + Ui.LINE + 3;
      return lane == 1 ? upper : (lane == 2 ? lower : (upper + lower) / 2);
   }

   private int segmented(Flow flow, String left, String right, boolean leftSelected, boolean rightActive, Runnable onLeft, Runnable onRight) {
      int first = RpButton.fit(this.font, left, false);
      int second = RpButton.fit(this.font, right, false);
      Rect group = flow.next(first + 2 + second);
      Cut g = new Cut(group);
      RpButton a = this.ui.button(g.left(Math.min(first, group.w() / 2), 2), left, null, RpButton.Style.TAB, onLeft);
      RpButton b = this.ui.button(g.rest(), right, null, RpButton.Style.TAB, onRight);
      a.selected(leftSelected);
      a.active = !leftSelected;
      b.selected(!leftSelected);
      b.active = leftSelected && rightActive;
      return group.w();
   }

   private void addSkills(Rect content) {
      RpNetwork.View view = RpClient.view;
      if (!ready(view) || this.skillDrafts == null) {
         return;
      }
      String role = this.secondaryTree ? view.secondary() : view.primary();
      Cut c = new Cut(content);
      Cut title = new Cut(c.top(Ui.LINE, 6));
      if (role.equals(Profession.MERCHANT.name())) {
         // Room for the widest state of both timers: "ready" or three digits (the Ravager's cooldown is 180 s).
         String ready = RpTheme.t("personage.skills.ready");
         String seconds = RpTheme.t("personage.time.seconds_short", "000");
         String widest = this.font.width(ready) > this.font.width(seconds) ? ready : seconds;
         int timers = this.font.width(RpTheme.t("personage.skills.summon_timers", widest, widest)) + 2;
         int points = this.font.width(RpTheme.t("personage.skills.free_points", roleName(role), "00")) + 2;
         this.ui.text(title.right(Math.min(timers, Math.max(title.width() / 2, title.width() - points - 8)), 8), () -> {
            RpNetwork.View now = RpClient.view;
            return now == null ? "" : RpTheme.t("personage.skills.summon_timers", timer(now, "vex"), timer(now, "ravager"));
         }, RpTheme.GREEN, Ui.Align.RIGHT);
      }
      this.ui.text(title.rest(), () -> {
         RpNetwork.View now = RpClient.view;
         int free = now == null ? 0 : now.level() - SkillTrees.spent(this.skillDrafts[this.viewedSpec]);
         return RpTheme.t("personage.skills.free_points", roleName(role), free);
      }, RpTheme.GOLD, Ui.Align.LEFT);

      Flow tools = new Flow(c, 16, 6, 8);
      this.segmented(tools, RpTheme.t("personage.skills.primary"), RpTheme.t("personage.skills.secondary"), !this.secondaryTree, !view.secondary().isBlank(), () -> {
         this.secondaryTree = false;
         this.rebuild();
      }, () -> {
         this.secondaryTree = true;
         this.rebuild();
      });
      this.segmented(tools, RpTheme.t("personage.skills.spec", RpTheme.t("personage.numeral.1")), RpTheme.t("personage.skills.spec", RpTheme.t("personage.numeral.2")), this.viewedSpec == 0, true, () -> {
         this.viewedSpec = 0;
         this.rebuild();
      }, () -> {
         this.viewedSpec = 1;
         this.rebuild();
      });
      int specWidth = 0;
      for (String label : List.of(
         RpTheme.t("personage.skills.spec_active"), RpTheme.t("personage.skills.confirm_points"), RpTheme.t("personage.skills.activate"), countdown(0L)
      )) {
         specWidth = Math.max(specWidth, RpButton.fit(this.font, label, false));
      }
      this.switchSpec = this.ui.button(
         tools.next(specWidth), "", () -> RpClient.send(new RpNetwork.Input("switch_spec", Integer.toString(this.viewedSpec), 0, "", "", "", false))
      );

      this.ui.text(c.bottom(Ui.LINE, 6), RpTheme.t("personage.skills.controls", RpKeys.menuName()), RpTheme.MUTED);
      Rect inspector = c.width() >= 350 && c.height() >= 148 ? c.bottom(48, 6) : null;
      Rect canvas = c.rest();
      this.ui.paint(context -> RpTheme.canvas(context, canvas));
      Rect area = canvas.inset(4);
      // Two lanes of nodes, each with a title row; the shared lane sits between them on the left.
      int block = 2 * (Ui.LINE + 3 + NODE_SIZE);
      this.laneGap = Math.clamp(area.h() - block, 2, 14);
      this.tree = area;
      this.laneTop = area.y() + Math.max(0, (area.h() - block - this.laneGap) / 2);
      String[][] rows = SkillTrees.rows(role);
      if (rows.length == 0) {
         return;
      }

      int offset = this.secondaryTree ? 3 : 0;
      boolean bard = role.equals(Profession.BARD.name());
      int middle = this.skillRow(0);
      this.ui.text(
         new Rect(area.x(), middle - NODE_SIZE / 2 - 3 - Ui.LINE, this.skillColumn(2) + NODE_SIZE / 2 + 1 - area.x(), Ui.LINE),
         RpTheme.t("personage.skills.common"),
         RpTheme.MUTED
      );
      for (int lane = 1; lane <= 2; lane++) {
         if (!(bard && lane == 2)) {
            int left = this.skillColumn(3) - NODE_SIZE / 2;
            this.ui.text(
               new Rect(left, this.skillRow(lane) - NODE_SIZE / 2 - 3 - Ui.LINE, area.right() - left, Ui.LINE), skillText(rows[lane - 1][1]), RpTheme.GOLD
            );
         }
      }
      this.ui.paint(context -> this.drawPaths(context, offset, bard));

      for (int tier = 0; tier < 3; tier++) {
         this.addSkillNode(role, offset, 0, tier, tier, skillText(rows[0][4 + tier]));
      }

      for (int lane = 1; lane <= 2; lane++) {
         for (int tier = 0; tier < 5; tier++) {
            String[] row = rows[lane - 1];
            if (7 + tier < row.length) {
               this.addSkillNode(role, offset + lane, lane, tier, tier + 3, skillText(row[7 + tier]));
            }
         }
      }
      if (inspector != null) {
         this.skillInspector(inspector);
      }
   }

   private void skillInspector(Rect area) {
      this.ui.paint(context -> RpTheme.tintedCard(context, area, RpTheme.GOLD));
      Cut inside = new Cut(area.inset(7, 5));
      Rect icon = inside.left(16, 7).middle(16);
      this.ui.claim(icon, "inspected skill icon");
      this.ui.paint(context -> {
         if (this.inspectedSkill != null) {
            RpTheme.icon(context, this.inspectedSkill.icon(), icon.x(), icon.y());
         }
      });
      Cut title = new Cut(inside.top(Ui.LINE, 4));
      Rect rank = title.right(this.font.width(RpTheme.t("personage.ledger.rank", 5, 5)), 8);
      this.ui.text(rank, () -> this.inspectedSkill == null ? "" : RpTheme.t("personage.ledger.rank", this.inspectedSkill.ranks(), this.inspectedSkill.capacity()),
         RpTheme.GREEN, Ui.Align.RIGHT);
      this.ui.text(title.rest(), () -> this.inspectedSkill == null ? "" : this.inspectedSkill.title(), RpTheme.PAPER, Ui.Align.LEFT);
      this.ui.wrapDynamic(inside.rest(), () -> this.inspectedSkill == null ? "" : this.inspectedSkill.description(), RpTheme.MUTED);
      this.ui.hover(area, () -> this.inspectedSkill == null ? List.of() : this.font.split(Component.literal(this.inspectedSkill.tooltip()), 230));
   }

   private void addSkillNode(String role, int index, int lane, int tier, int column, String description) {
      if (description != null && !description.isBlank()) {
         final boolean ultimate = lane != 0 && tier == 4;
         boolean alternate = ultimate && role.equals(Profession.BARD.name()) && lane == 2;
         final int first = alternate ? 1 : (ultimate ? 20 : 1 + tier * 5);
         final int last = ultimate ? first : (lane != 0 && tier == 3 ? 19 : first + 4);
         int points = this.skillDrafts[this.viewedSpec][index];
         final boolean ready = points + 1 >= first && points < last && this.skillChange(index, 1, false);
         final boolean undo = points >= first && points <= last && this.skillChange(index, -1, false);
         final int ranks = Math.clamp((long)(points - first + 1), 0, last - first + 1);
         String state = RpTheme.t(ranks == last - first + 1 ? "personage.skills.unlocked" : (ready ? "personage.skills.invest" : "personage.skills.locked"));
         String tooltip = description
            + "\n"
            + RpTheme.t("personage.skills.rank", ranks, last - first + 1, state)
            + (undo ? "\n" + RpTheme.t("personage.skills.refund") : "");
         Item icon = SkillIcons.icon(role, lane, tier);
         var node = new Button(
            this.skillColumn(column) - NODE_SIZE / 2, this.skillRow(lane) - NODE_SIZE / 2, NODE_SIZE, NODE_SIZE, Component.literal(tooltip), button -> {
               if (ready && this.skillChange(index, 1, true)) {
                  this.rebuild();
               }
            }, DEFAULT_SKILL_NARRATION
         ) {
            @Override
            protected void extractContents(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
               int left = this.getX();
               int top = this.getY();
               int edge = this.isHoveredOrFocused() ? RpTheme.PAPER : (undo || ready ? RpTheme.GREEN : (ranks > 0 ? RpTheme.GOLD : PATH_LOCKED));
               context.fill(left, top, left + NODE_SIZE, top + NODE_SIZE, edge);
               context.fill(left + 1, top + 1, left + NODE_SIZE - 1, top + NODE_SIZE - 1, ready ? 0xFF35463A : RpTheme.CARD_FILL);
               if (ultimate) {
                  context.outline(left + 2, top + 2, NODE_SIZE - 4, NODE_SIZE - 4, RpTheme.COPPER);
               }
               RpTheme.icon(context, icon, left + 4, top + 3);
               if (ranks == 0 && !ready) {
                  context.fill(left + 3, top + 3, left + NODE_SIZE - 3, top + NODE_SIZE - 5, 0x7010150D);
                  // A tiny padlock distinguishes locked nodes even without colour perception.
                  context.outline(left + NODE_SIZE - 7, top + 2, 3, 3, RpTheme.MUTED);
                  context.fill(left + NODE_SIZE - 8, top + 4, left + NODE_SIZE - 3, top + 7, RpTheme.MUTED);
               } else if (undo) {
                  context.fill(left + NODE_SIZE - 5, top + 2, left + NODE_SIZE - 2, top + 5, RpTheme.GREEN);
               }

               int capacity = last - first + 1;

               for (int i = 0; i < capacity; i++) {
                  int start = left + 3 + i * 20 / capacity;
                  int finish = left + 3 + (i + 1) * 20 / capacity;
                  context.fill(start, top + NODE_SIZE - 4, finish - 1, top + NODE_SIZE - 2, i < ranks ? RpTheme.GOLD : PATH_LOCKED);
               }
            }

            @Override
            public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
               if (vertical != 0.0 && this.isMouseOver(mouseX, mouseY) && (vertical > 0.0 ? ready : undo)) {
                  int change = vertical > 0.0 ? 1 : -1;
                  int count = Math.min(last - first + 1, Math.max(1, (int)Math.abs(vertical)));
                  int limit = change > 0 ? last : first - 1;

                  while (
                     count-- > 0
                        && StatsScreen.this.skillDrafts[StatsScreen.this.viewedSpec][index] != limit
                        && StatsScreen.this.skillChange(index, change, true)
                  ) {
                  }

                  StatsScreen.this.rebuild();
                  return true;
               } else {
                  return false;
               }
            }

            @Override
            public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
               if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT && this.isMouseOver(click.x(), click.y()) && undo && StatsScreen.this.skillChange(index, -1, true)) {
                  StatsScreen.this.rebuild();
                  return true;
               } else {
                  return super.mouseClicked(click, doubleClick);
               }
            }
         };
         node.setTooltip(Tooltip.create(Component.literal(tooltip)));
         this.ui.add(node);
         String id = role + ":" + lane + ":" + tier;
         int newline = description.indexOf('\n');
         String title = newline >= 0 ? description.substring(0, newline) : roleName(role);
         String detail = newline >= 0 ? description.substring(newline + 1) : description;
         SkillPreview preview = new SkillPreview(id, node, icon, title, detail, tooltip, ranks, last - first + 1);
         this.skillPreviews.add(preview);
         if (this.inspectedSkill == null || id.equals(this.inspectedId)) {
            this.inspectedSkill = preview;
         }
      }
   }

   private record SkillPreview(String id, Button button, Item icon, String title, String description, String tooltip, int ranks, int capacity) {
   }

   private void drawPaths(GuiGraphicsExtractor context, int offset, boolean bard) {
      if (this.skillDrafts == null) {
         return;
      }
      int[] skillDraft = this.skillDrafts[this.viewedSpec];
      int middle = this.skillRow(0);

      for (int i = 0; i < 2; i++) {
         horizontal(context, this.skillColumn(i), this.skillColumn(i + 1), middle, skillDraft[offset] >= (i + 1) * 5 ? PATH_OPEN : PATH_LOCKED);
      }

      int fork = (this.skillColumn(2) + this.skillColumn(3)) / 2;
      int path = skillDraft[offset] == 15 ? PATH_OPEN : PATH_LOCKED;
      horizontal(context, this.skillColumn(2), fork, middle, path);
      vertical(context, fork, this.skillRow(1), bard ? middle : this.skillRow(2), path);

      for (int lane = 1; lane <= 2; lane++) {
         int row = this.skillRow(lane);
         int ranks = skillDraft[offset + lane];
         if (bard && lane == 2) {
            int split = (this.skillColumn(6) + this.skillColumn(7)) / 2;
            int edge = skillDraft[offset + 1] >= 19 ? PATH_OPEN : PATH_LOCKED;
            vertical(context, split, this.skillRow(1), row, edge);
            horizontal(context, split, this.skillColumn(7), row, edge);
         } else {
            horizontal(context, fork, this.skillColumn(3), row, path);

            for (int i = 3; i < 7; i++) {
               int edge = ranks >= Math.min(19, (i - 2) * 5) ? PATH_OPEN : PATH_LOCKED;
               horizontal(context, this.skillColumn(i), this.skillColumn(i + 1), row, edge);
            }
         }
      }
   }

   private static String skillText(String key) {
      return key == null ? null : RpTheme.t(key);
   }

   private static String roleName(String role) {
      Profession profession = Profession.byName(role);
      return profession == null ? role : profession.displayName();
   }

   private static void horizontal(GuiGraphicsExtractor context, int left, int right, int y, int color) {
      context.fill(left, y, right + 1, y + 1, color);
   }

   private static void vertical(GuiGraphicsExtractor context, int x, int top, int bottom, int color) {
      context.fill(x, top, x + 1, bottom + 1, color);
   }

   private static String countdown(long seconds) {
      return RpTheme.t("personage.time.countdown", seconds / 3600L, "%02d".formatted(seconds / 60L % 60L), "%02d".formatted(seconds % 60L));
   }

   private static String fraction(Object value, Object total) {
      return RpTheme.t("personage.format.fraction", value, total);
   }

   /** Completed daily quests, with the daily limit while it applies. */
   private static String questCount(RpNetwork.View view) {
      return view.uncappedXp() ? Integer.toString(view.questsCompleted()) : fraction(view.questsCompleted(), 5);
   }

   private static String timer(RpNetwork.View view, String id) {
      long left = view.combatTimers().getOrDefault(id, 0L) - System.currentTimeMillis();
      return left > 0L ? RpTheme.t("personage.time.seconds_short", (left + 999L) / 1000L) : RpTheme.t("personage.skills.ready");
   }

   @Override
   public boolean keyPressed(KeyEvent input) {
      if (this.getFocused() instanceof EditBox) {
         return super.keyPressed(input);
      } else if (RpKeys.MENU.matches(input)) {
         this.onClose();
         return true;
      } else {
         return this.tabKey(RpKeys.tab(key -> key.matches(input))) || super.keyPressed(input);
      }
   }

   /** The menu and tab keys may be bound to a mouse button. */
   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      if (super.mouseClicked(click, doubleClick)) {
         return true;
      } else if (RpKeys.MENU.matchesMouse(click)) {
         this.onClose();
         return true;
      } else {
         return this.tabKey(RpKeys.tab(key -> key.matchesMouse(click)));
      }
   }

   @Override
   public void onClose() {
      if (!this.submitted && this.skillDrafts != null && this.pendingAllocation()) {
         SkillTrees.Draft payload = new SkillTrees.Draft(this.skillDrafts[0], this.skillDrafts[1], this.statDraft);
         RpClient.send(new RpNetwork.Input("allocate", RpClient.JSON.toJson(payload), 0, "", "", "", false));
         this.submitted = true;
      }

      super.onClose();
   }

   private boolean pendingAllocation() {
      return !Arrays.deepEquals(this.skillDrafts, this.skillStart) || !this.statDraft.equals(this.statStart);
   }

   private void updateSpecButton(RpNetwork.View view) {
      if (this.switchSpec != null) {
         long remaining = Math.max(0L, (view.specSwitchUntil() - System.currentTimeMillis() + 999L) / 1000L);
         boolean active = this.viewedSpec == view.activeSpec();
         boolean pending = this.pendingAllocation();
         String text = active
            ? RpTheme.t("personage.skills.spec_active")
            : (
               pending
                  ? RpTheme.t("personage.skills.confirm_points")
                  : (remaining == 0L ? RpTheme.t("personage.skills.activate") : countdown(remaining))
            );
         if (!this.switchSpec.getMessage().getString().equals(text)) {
            this.switchSpec.setMessage(Component.literal(text));
         }

         this.switchSpec.active = !active && !pending && remaining == 0L;
      }
   }

   @Override
   public void tick() {
      super.tick();
      if (RpClient.view != null) {
         this.updateSpecButton(RpClient.view);
      }

      Tab current = this.current();
      this.guard(current, current.tick);
   }

   void redrawCity() {
      if (this.page.equals(CITY)) {
         this.rebuild();
      }
   }

   public void cityUpdate(CityWire.View model) {
      if (this.page.equals(CITY)) {
         this.city.receive(model);
      }
   }

   public void update() {
      RpNetwork.View view = RpClient.view;
      if (view != null) {
         this.updateSpecButton(view);
         this.points.forEach((stat, button) -> button.active = this.canAddStat(stat));
         if (this.page.equals(JOURNAL)) {
            long active = view.quests().stream().filter(quest -> quest.accepted() && !quest.complete()).count();

            for (int i = 0; i < this.journalButtons.size(); i++) {
               RpButton button = this.journalButtons.get(i);
               if (this.questPage) {
                  int row = this.questOffset + i;
                  button.visible = row < view.quests().size();
                  if (button.visible) {
                     QuestCatalog.Entry quest = view.quests().get(row);
                     button.setMessage(
                        Component.translatable(quest.complete() ? (view.uncappedXp() ? "personage.journal.repeat" : "personage.journal.done") : (quest.accepted() ? "personage.journal.abandon" : "personage.journal.accept"))
                     );
                     button.active = view.uncappedXp() || !quest.complete() && (quest.accepted() || active + view.questsCompleted() < 5L);
                     button.hint(null);
                  }
               } else {
                  int index = this.xpOffset + i;
                  button.visible = index < view.xpRows().size();
                  if (button.visible) {
                     Experience.XpRow row = view.xpRows().get(index);
                     button.setMessage(row.pending() == 0 ? Component.translatable("personage.journal.no_xp") : Component.translatable("personage.journal.claim", row.pending()));
                     button.active = row.pending() > 0;
                     button.hint(row.starterPending() > 0 ? Component.translatable("personage.journal.starter_included", row.starterPending()) : null);
                  }
               }
            }
         }
      }
   }

   private void addJournal(Rect content) {
      RpNetwork.View view = RpClient.view;
      if (!ready(view)) {
         return;
      }
      Cut c = new Cut(content);
      Flow tools = new Flow(c, 16, 6, 8);
      this.segmented(tools, RpTheme.t("personage.journal.tab.xp"), RpTheme.t("personage.journal.tab.quests"), !this.questPage, true, () -> {
         this.questPage = false;
         this.rebuild();
      }, () -> {
         this.questPage = true;
         this.rebuild();
      });
      if (!this.questPage && view.secondary().isBlank()) {
         String label = RpTheme.t("personage.journal.choose_second_class");
         int width = RpButton.fit(this.font, label, false);
         this.ui.button(tools.next(width), label, null, RpButton.Style.PRIMARY, () -> this.minecraft.gui.setScreen(new CharacterScreen(true)));
      }

      this.ui.text(c.top(Ui.LINE, 6), () -> {
         RpNetwork.View now = RpClient.view;
         if (now == null) {
            return "";
         }
         if (this.questPage) {
            long active = now.quests().stream().filter(quest -> quest.accepted() && !quest.complete()).count();
            return RpTheme.t("personage.journal.quest_summary", questCount(now), active);
         }
         return now.uncappedXp() ? RpTheme.t("personage.journal.xp_uncapped", now.xpMultiplier()) : RpTheme.t("personage.journal.xp_daily");
      }, RpTheme.GOLD, Ui.Align.LEFT);

      if (!this.questPage) {
         this.ui.text(c.bottom(Ui.LINE, 3), this::journalStatus, RpTheme.GREEN, Ui.Align.LEFT);
         this.ui.text(c.bottom(Ui.LINE, 6), this::journalFooter, RpTheme.MUTED, Ui.Align.LEFT);
      }

      int total = this.questPage ? view.quests().size() : view.xpRows().size();
      // Give short lists breathing room without sacrificing the capacity of long lists.
      int rowHeight = Math.clamp(c.height() / Math.max(1, total) - ROW_GAP, ROW, 32);
      int fit = Math.max(1, (c.height() + ROW_GAP) / (rowHeight + ROW_GAP));
      int rows = fit;
      int offset = this.questPage ? this.questOffset : this.xpOffset;
      if (total > fit) {
         rows = Math.max(1, (c.height() - 16 - 6 + ROW_GAP) / (rowHeight + ROW_GAP));
         offset = Math.min(offset, (total - 1) / rows * rows);
         Cut pager = new Cut(c.bottom(16, 6));
         int first = offset;
         int shownRows = rows;
         RpButton next = this.ui.button(pager.right(22, 4), "›", () -> this.turnJournal(first + shownRows));
         this.ui.text(pager.right(this.font.width(fraction("00", "00")) + 4, 4), fraction(first / shownRows + 1, (total - 1) / shownRows + 1), RpTheme.PAPER, Ui.Align.CENTER);
         RpButton previous = this.ui.button(pager.right(22, 0), "‹", () -> this.turnJournal(first - shownRows));
         previous.active = first > 0;
         next.active = first + rows < total;
      } else {
         offset = 0;
      }
      if (this.questPage) {
         this.questOffset = offset;
      } else {
         this.xpOffset = offset;
      }
      this.journalRows = rows;

      int buttonWidth = 0;
      List<String> actions = this.questPage
         ? List.of(
            RpTheme.t("personage.journal.accept"), RpTheme.t("personage.journal.abandon"), RpTheme.t("personage.journal.done"), RpTheme.t("personage.journal.repeat")
         )
         : List.of(RpTheme.t("personage.journal.no_xp"), RpTheme.t("personage.journal.claim", 99999));
      for (String label : actions) {
         buttonWidth = Math.max(buttonWidth, RpButton.fit(this.font, label, false));
      }
      int labelWidth = 0;
      if (this.questPage) {
         labelWidth = this.font.width(fraction("0000", "0000"));
      } else {
         for (Experience.XpRow row : view.xpRows()) {
            labelWidth = Math.max(labelWidth, this.font.width(row.label().get()));
         }
      }

      Cut list = new Cut(c.rest());
      for (int i = 0; i < rows; i++) {
         Cut row = new Cut(list.top(rowHeight, ROW_GAP));
         int index = offset + i;
         RpButton button = this.ui.button(row.right(Math.min(buttonWidth, row.width() / 2), 4).inset(0, 1), "", () -> this.journalAction(index));
         this.journalButtons.add(button);
         Rect card = row.rest();
         this.ui.paint(context -> {
            RpNetwork.View now = RpClient.view;
            if (now != null && index < (this.questPage ? now.quests().size() : now.xpRows().size())) {
               boolean highlight = this.questPage ? now.quests().get(index).accepted() : now.xpRows().get(index).pending() > 0;
               RpTheme.card(context, card, false);
               if (highlight) {
                  context.fill(card.x() + 1, card.y() + 1, card.x() + 3, card.bottom() - 1, RpTheme.GREEN);
               }
               if (this.questPage) {
                  QuestCatalog.Entry quest = now.quests().get(index);
                  if (quest.accepted()) {
                     RpTheme.meter(context, new Rect(card.x() + 5, card.bottom() - 4, card.w() - 10, 3),
                        (double)quest.progress() / Math.max(1, quest.goal()));
                  }
               }
            }
         });
         Cut text = new Cut(this.questPage ? new Rect(card.x() + 5, card.y(), card.w() - 10, card.h() - 4) : card.inset(5, 0));
         Rect label = text.left(Math.min(labelWidth + 2, text.width() / 3), 6);
         Rect detail = text.rest();
         if (this.questPage) {
            this.ui.text(label, () -> this.quest(index) == null ? "" : progress(this.quest(index)), RpTheme.GOLD, Ui.Align.LEFT);
            this.ui.text(detail, () -> this.quest(index) == null ? "" : this.quest(index).label().get(), RpTheme.PAPER, Ui.Align.LEFT);
            this.ui.hover(card, () -> this.questTooltip(index));
         } else {
            this.ui.text(label, () -> this.xpRow(index) == null ? "" : this.xpRow(index).label().get(), RpTheme.GOLD, Ui.Align.LEFT);
            this.ui.text(detail, () -> this.xpRow(index) == null ? "" : daily(this.xpRow(index)), RpTheme.PAPER, Ui.Align.LEFT);
         }
      }
   }

   private QuestCatalog.Entry quest(int index) {
      RpNetwork.View view = RpClient.view;
      return view == null || index >= view.quests().size() ? null : view.quests().get(index);
   }

   private Experience.XpRow xpRow(int index) {
      RpNetwork.View view = RpClient.view;
      return view == null || index >= view.xpRows().size() ? null : view.xpRows().get(index);
   }

   private static String progress(QuestCatalog.Entry quest) {
      return quest.accepted() ? fraction(quest.progress(), quest.goal()) : RpTheme.t("personage.format.times", quest.goal());
   }

   private static String daily(Experience.XpRow row) {
      return row.limit() == 0
         ? RpTheme.t("personage.journal.earned_uncapped", row.earned())
         : RpTheme.t("personage.journal.earned_capped", row.earned(), row.limit(), Math.max(0, row.limit() - row.earned()));
   }

   private String journalFooter() {
      RpNetwork.View view = RpClient.view;
      if (view == null) {
         return "";
      }
      int minutes = view.playtimeSeconds() / 60;
      int seconds = view.playtimeSeconds() % 60;
      String playtime = RpTheme.t("personage.journal.playtime", minutes / 60, minutes % 60, seconds) + (view.uncappedXp() ? "" : RpTheme.t("personage.journal.playtime_cap"));
      return RpTheme.t(
         !view.afk() || !view.uncappedXp() && view.playtimeSeconds() >= 14400 ? "personage.journal.footer" : "personage.journal.footer_paused",
         playtime,
         questCount(view)
      );
   }

   private String journalStatus() {
      RpNetwork.View view = RpClient.view;
      if (view == null) {
         return "";
      }
      int starter = view.xpRows().stream().mapToInt(Experience.XpRow::starterPending).sum();
      if (view.secondary().isBlank() && starter == 0) {
         return "";
      }
      return starter > 0
         ? RpTheme.t("personage.journal.starter_bonus", starter)
         : (view.dungeon().isBlank() ? "" : RpTheme.t(view.totems() ? "personage.journal.zone_totems_on" : "personage.journal.zone_totems_off", view.dungeon()));
   }

   private List<FormattedCharSequence> questTooltip(int index) {
      QuestCatalog.Entry quest = this.quest(index);
      if (quest == null) {
         return List.of();
      }
      ArrayList<FormattedCharSequence> lines = new ArrayList<>();
      int wrap = Math.min(230, this.width - 32);
      lines.addAll(this.font.split(quest.label().component().withStyle(ChatFormatting.GOLD), wrap));
      String target = quest.accepted() ? RpTheme.t("personage.journal.progress", quest.progress(), quest.goal()) : RpTheme.t("personage.journal.goal", quest.goal());
      lines.addAll(this.font.split(Component.translatable("personage.format.pair", roleName(quest.profession()), target).withStyle(ChatFormatting.GRAY), wrap));
      if (quest.instructions() != null && !quest.instructions().equals(quest.label())) {
         lines.addAll(this.font.split(quest.instructions().component(), wrap));
      }

      if (quest.requirement() != null && !quest.requirement().isEmpty()) {
         lines.addAll(this.font.split(Component.translatable("personage.journal.offer_stat", RpText.decode(quest.requirement()).component()).withStyle(ChatFormatting.GRAY), wrap));
      }

      if (quest.baseReward() > 0) {
         lines.addAll(this.font.split(Component.translatable("personage.journal.base_reward", quest.baseReward()).withStyle(ChatFormatting.GREEN), wrap));
      }
      return lines;
   }

   private void turnJournal(int offset) {
      if (this.questPage) {
         this.questOffset = Math.max(0, offset);
      } else {
         this.xpOffset = Math.max(0, offset);
      }
      this.rebuild();
   }

   private void journalAction(int index) {
      RpNetwork.View view = RpClient.view;
      if (view != null) {
         if (this.questPage) {
            if (index >= view.quests().size()) {
               return;
            }

            QuestCatalog.Entry quest = view.quests().get(index);
            this.request(quest.accepted() && !quest.complete() ? "quest_abandon" : "quest_accept", quest.id());
         } else if (index < view.xpRows().size()) {
            this.request("xp_claim", view.xpRows().get(index).source());
         }
      }
   }

   private void request(String action, String id) {
      RpClient.send(new RpNetwork.Input(action, id, 0, "", "", "", false));
   }

   /** Layout problems of the current tab, for the client game test. */
   public List<String> layoutIssues() {
      return this.ui.audit(this.children());
   }

   public CityPanel cityPanel() {
      return this.city;
   }

   public void showTab(int index) {
      this.page = this.tabs.get(index).id;
      this.rebuild();
   }

   public void showJournal(boolean quests, boolean secondTree) {
      this.questPage = quests;
      this.secondaryTree = secondTree;
      this.rebuild();
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
      SkillPreview hovered = null;
      SkillPreview focused = null;
      for (SkillPreview preview : this.skillPreviews) {
         if (preview.button().isMouseOver(mouseX, mouseY)) {
            hovered = preview;
         }
         if (preview.button().isFocused()) {
            focused = preview;
         }
      }
      SkillPreview inspected = hovered != null ? hovered : focused;
      if (inspected != null) {
         this.inspectedSkill = inspected;
         this.inspectedId = inspected.id();
      }
      RpTheme.frame(context, this.frame, this.headerBottom);
      this.ui.draw(context);
      super.extractRenderState(context, mouseX, mouseY, delta);
      this.ui.tooltips(context, mouseX, mouseY);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
      context.fill(0, 0, this.width, this.height, RpTheme.DIM);
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   private record Tab(
      Identifier id, Component title, Item icon, Consumer<Rect> build, Runnable opened, Runnable tick, BooleanSupplier visible
   ) {
   }
}
