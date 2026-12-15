package com.hristrix.personage.client.screen;

import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.character.SpawnZone;
import com.hristrix.personage.client.RpClient;
import com.hristrix.personage.client.ui.Cut;
import com.hristrix.personage.client.ui.NumericEditBox;
import com.hristrix.personage.client.ui.Rect;
import com.hristrix.personage.client.ui.RpButton;
import com.hristrix.personage.client.ui.RpTheme;
import com.hristrix.personage.client.ui.SkillIcons;
import com.hristrix.personage.client.ui.SpawnAtlas;
import com.hristrix.personage.client.ui.Ui;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.network.RpNetwork;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Items;

/**
 * Character creation in three steps (identity, classes, start zone), also used to pick a second class later.
 * Layout: title row, the step's content, a status line for messages and an action row at the bottom.
 */
public final class CharacterScreen extends Screen {
   private static final SpawnZone[] ZONES = SpawnZone.values();
   private static final Profession[] JOBS = Profession.values();
   private static final int BUILT_IN_JOBS = 10;
   private static final int MAX_WIDTH = 480;
   private static final int MAX_HEIGHT = 250;
   private final boolean replacement;
   private final Ui ui;
   private int page;
   private int jobPage;
   private int zone;
   private Rect frame = new Rect(0, 0, 0, 0);
   private int headerBottom;
   private final SpawnAtlas atlas = new SpawnAtlas();
   private Rect atlasArea;
   private Profession primary = Profession.WARRIOR;
   private Profession secondary = Profession.MINER;
   private boolean pickingSecondary;
   private boolean ranged;
   private String name = "";
   private String heightCm = String.valueOf(limits().defaultHeight());
   private String message = "";
   private long submitting;
   private RpButton createButton;

   public CharacterScreen() {
      this(false);
   }

   public CharacterScreen(boolean replacement) {
      super(Component.translatable(replacement ? "personage.character.title.second_class" : "personage.character.title.new"));
      this.ui = new Ui(this.font, widget -> this.addRenderableWidget(widget));
      this.replacement = replacement;
      if (replacement) {
         this.page = 1;
         this.pickingSecondary = true;
         String saved = RpClient.view == null ? "" : RpClient.view.primary();
         this.primary = Arrays.stream(JOBS).filter(job -> job.name().equals(saved)).findFirst().orElse(Profession.WARRIOR);
         this.secondary = null;
      }
   }

   @Override
   protected void init() {
      this.frame = Rect.centered(this.width, this.height, Math.min(MAX_WIDTH, this.width - 8), Math.min(MAX_HEIGHT, this.height - 8));
      Rect inner = this.frame.inset(10, 9);
      this.ui.reset(inner);
      this.atlasArea = null;
      Cut layout = new Cut(inner);
      Rect header = layout.top(18, 8);
      this.headerBottom = header.bottom() + 3;
      Rect actions = layout.bottom(18, 4);
      Rect status = layout.bottom(Ui.LINE, 4);
      Rect content = layout.rest();

      this.ui.paint(context -> {
         context.fill(actions.x(), actions.y() - 3, actions.right(), actions.y() - 2, RpTheme.DIVIDER);
         // Three segments communicate progress without taking space from fields or the atlas.
         if (!this.replacement) {
            Rect[] steps = new Rect(header.x() + 28, this.headerBottom - 1, Math.max(0, header.w() - 50), 2).columns(3, 3);
            for (int i = 0; i < steps.length; i++) {
               Rect step = steps[i];
               context.fill(step.x(), step.y(), step.right(), step.bottom(), i <= this.page ? RpTheme.GOLD : RpTheme.DIVIDER);
            }
         }
      });

      Cut title = new Cut(header);
      this.ui.button(title.left(22, 6).middle(16), "←", this::back);
      this.ui.icon(title.right(16, 6), Items.WRITABLE_BOOK);
      this.ui.text(title.rest(), this.pageTitle(), RpTheme.GOLD);
      this.ui.text(status, () -> this.message, () -> this.submitting == 0L ? RpTheme.RED : RpTheme.GREEN, Ui.Align.LEFT);

      Cut bottom = new Cut(actions);
      switch (this.page) {
         case 0 -> this.identity(content, bottom);
         case 1 -> this.classes(content, bottom);
         default -> this.review(content, bottom);
      }
   }

   private String pageTitle() {
      if (this.replacement) {
         return RpTheme.t("personage.character.page.second_class");
      }
      return switch (this.page) {
         case 0 -> RpTheme.t("personage.character.page.identity");
         case 1 -> RpTheme.t("personage.character.page.classes");
         default -> RpTheme.t("personage.character.page.zone");
      };
   }

   private RpButton action(Cut bottom, String label, RpButton.Style style, Runnable run) {
      int width = Math.max(96, RpButton.fit(this.font, label, false));
      return this.ui.button(bottom.right(width, 6), label, null, style, run);
   }

   private void identity(Rect content, Cut bottom) {
      Cut c = new Cut(content);
      int heightWidth = Math.max(64, this.font.width(RpTheme.t("personage.character.height_cm")) + 4);
      Cut labels = new Cut(c.top(Ui.LINE, 3));
      Cut fields = new Cut(c.top(20, 10));
      this.ui.text(labels.right(heightWidth, 8), RpTheme.t("personage.character.height_cm"), RpTheme.PAPER);
      this.ui.text(labels.rest(), RpTheme.t("personage.character.name"), RpTheme.PAPER);
      NumericEditBox heightField = this.ui.add(new NumericEditBox(this.font, 0, 0, 0, 0, Component.translatable("personage.character.height")));
      place(heightField, fields.right(heightWidth, 8));
      EditBox nameField = this.ui.add(new EditBox(this.font, 0, 0, 0, 0, Component.translatable("personage.character.name")));
      place(nameField, fields.rest());
      nameField.setMaxLength(limits().nameMax());
      nameField.setValue(this.name);
      nameField.setResponder(value -> this.name = value);
      heightField.setMaxLength(3);
      heightField.setMaxDigits(3);
      heightField.setValue(this.heightCm);
      heightField.setResponder(value -> this.heightCm = value);
      this.setInitialFocus(nameField);

      String nameHint = RpTheme.t("personage.character.name_hint");
      String heightHint = RpTheme.t("personage.character.height_hint", limits().minHeight(), limits().maxHeight());
      int textWidth = c.width() - 36;
      int needed = this.ui.wrappedHeight(nameHint, textWidth) + 3 + this.ui.wrappedHeight(heightHint, textWidth) + 14;
      Rect card = c.top(Math.max(34, needed), 0);
      this.ui.paint(context -> RpTheme.card(context, card, false));
      Cut inside = new Cut(card.inset(6, 7));
      this.ui.icon(inside.left(16, 8).top(16), Items.NAME_TAG);
      Rect text = inside.rest();
      Cut lines = new Cut(text);
      this.ui.wrap(lines.top(this.ui.wrappedHeight(nameHint, text.w()), 3), nameHint, RpTheme.PAPER);
      this.ui.wrap(lines.rest(), heightHint, RpTheme.MUTED);

      this.action(bottom, RpTheme.t("personage.character.next"), RpButton.Style.PRIMARY, () -> {
         int cm = this.parseHeight();
         if (this.name.strip().length() >= limits().nameMin() && limits().validHeight(cm)) {
            this.go(1);
         } else {
            this.message = RpTheme.t("personage.character.enter_name_height", limits().minHeight(), limits().maxHeight());
         }
      });
   }

   private static void place(EditBox box, Rect area) {
      box.setX(area.x());
      box.setY(area.y());
      box.setWidth(area.w());
      box.setHeight(area.h());
   }

   private void classes(Rect content, Cut bottom) {
      Cut c = new Cut(content);
      if (!this.replacement) {
         Rect[] choose = c.top(18, 6).columns(2, 6);
         this.ui.button(choose[0], RpTheme.t("personage.character.primary_button", this.primary.displayName()), null, RpButton.Style.TAB, () -> {
            this.pickingSecondary = false;
            this.rebuild();
         }).selected(!this.pickingSecondary);
         String second = this.secondary == null ? RpTheme.t("personage.character.choose") : this.secondary.displayName();
         this.ui.button(choose[1], RpTheme.t("personage.character.secondary_button", second), null, RpButton.Style.TAB, () -> {
            this.pickingSecondary = true;
            this.rebuild();
         }).selected(this.pickingSecondary);
      }

      if (this.pickingSecondary || this.replacement) {
         String hint = RpTheme.t("personage.character.primary_only_hint");
         this.ui.wrap(c.bottom(Math.min(Ui.STEP + Ui.LINE, this.ui.wrappedHeight(hint, c.width())), 4), hint, RpTheme.MUTED);
      }

      // Add-on classes may need several pages; the ten built-in ones always fit on one.
      int capacity = JOBS.length <= BUILT_IN_JOBS ? BUILT_IN_JOBS : Math.max(2, (c.height() + 3) / 15 * 2);
      Profession[] jobs = JOBS;
      if (JOBS.length > capacity) {
         int pages = (JOBS.length + capacity - 1) / capacity;
         this.jobPage = Math.clamp(this.jobPage, 0, pages - 1);
         jobs = Arrays.copyOfRange(JOBS, this.jobPage * capacity, Math.min(JOBS.length, (this.jobPage + 1) * capacity));
         this.ui.button(bottom.left(22, 2), "‹", () -> this.turnJobs(-1)).active = this.jobPage > 0;
         this.ui.button(bottom.left(22, 6), "›", () -> this.turnJobs(1)).active = this.jobPage < pages - 1;
      }

      int rows = (jobs.length + 1) / 2;
      int rowHeight = Math.clamp((c.height() - (rows - 1) * 3) / rows, 12, 18);
      Rect grid = c.top(rows * rowHeight + (rows - 1) * 3, 0);
      Rect[] columns = grid.columns(2, 6);
      Profession chosen = this.pickingSecondary ? this.secondary : this.primary;
      for (int i = 0; i < jobs.length; i++) {
         Profession job = jobs[i];
         Rect cell = columns[i % 2].rows(rows, 3)[i / 2];
         RpButton button = this.ui.button(cell, job.displayName(), SkillIcons.icon(job), RpButton.Style.TAB, () -> {
            if (this.pickingSecondary) {
               this.secondary = job;
            } else {
               this.primary = job;
               if (!this.primary.acceptsSecondary(this.secondary)) {
                  this.secondary = null;
               }
            }

            this.message = "";
            this.rebuild();
         });
         button.selected(job == chosen);
         button.active = !this.pickingSecondary || this.primary.acceptsSecondary(job);
         button.hint(this.classGuide(job));
      }

      this.action(bottom, RpTheme.t(this.replacement ? "personage.character.save_class" : "personage.character.next"), RpButton.Style.PRIMARY, () -> {
         if (!this.primary.acceptsSecondary(this.secondary)) {
            this.message = RpTheme.t("personage.character.pick_different_secondary");
            this.pickingSecondary = true;
            this.rebuild();
         } else if (this.replacement) {
            this.submit();
         } else {
            this.go(2);
         }
      });
      if (!this.replacement && this.primary == Profession.WARRIOR) {
         String profile = RpTheme.t(this.ranged ? "personage.character.profile_ranged" : "personage.character.profile_melee");
         this.ui.button(bottom.left(Math.max(110, RpButton.fit(this.font, profile, false)), 6), profile, () -> {
            this.ranged = !this.ranged;
            this.rebuild();
         });
      }
   }

   /** Tooltip of a class: what it is for, what only it can do, its skill paths and what it gives as main or second class. */
   private Component classGuide(Profession job) {
      MutableComponent guide = Component.literal(job.displayName()).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
      if (job.builtIn()) {
         String key = "personage.class." + job.name().toLowerCase(Locale.ROOT);
         line(guide, RpTheme.t(key + ".about"), ChatFormatting.WHITE);
         line(guide, RpTheme.t("personage.class.only", RpTheme.t(key + ".only")), ChatFormatting.GREEN);
         line(guide, RpTheme.t("personage.class.paths", RpTheme.t(key + ".paths")), ChatFormatting.AQUA);
      } else {
         String[][] tree = SkillTrees.rows(job.name());
         if (job.description() != null) {
            line(guide, RpTheme.t(job.description()), ChatFormatting.WHITE);
         }
         if (tree.length > 1) {
            line(guide, RpTheme.t("personage.class.paths", RpTheme.t(tree[0][1]) + " · " + RpTheme.t(tree[1][1])), ChatFormatting.AQUA);
         }
      }
      boolean mainOnly = !job.canBeSecondary();
      if (this.pickingSecondary && !mainOnly) {
         line(guide, RpTheme.t("personage.class.second"), ChatFormatting.GRAY);
      } else if (!this.pickingSecondary) {
         List<Object> stats = new ArrayList<>();
         for (Profession.Stat stat : Profession.Stat.values()) {
            stats.add(stat.shortText().component());
            stats.add(job.base(stat, this.ranged));
         }
         line(guide, RpTheme.t("personage.class.stats", stats.toArray()), ChatFormatting.GRAY);
      }
      if (mainOnly) {
         line(guide, RpTheme.t("personage.class.main_only"), ChatFormatting.YELLOW);
      }
      return guide;
   }

   private static void line(MutableComponent guide, String text, ChatFormatting color) {
      // The title is bold and its style is inherited, so every line switches bold off.
      guide.append(Component.literal("\n" + text).withStyle(style -> style.withColor(color).withBold(false)));
   }

   private void turnJobs(int step) {
      this.jobPage += step;
      this.rebuild();
   }

   private void review(Rect content, Cut bottom) {
      Cut c = new Cut(content);
      Rect side = c.right(Math.clamp(content.w() / 3, 110, 160), 8);
      Cut left = new Cut(c.rest());
      this.ui.text(left.bottom(Ui.LINE, 5), RpTheme.t("personage.character.map_hint"), RpTheme.MUTED);
      // The map keeps the 416:224 shape of its texture and leaves room for its 3-pixel border. On very small
      // windows it may become up to 25% taller, because the zone markers need about 110 pixels of height to
      // stay apart (the map is illustrative, so the stretch changes nothing).
      Rect column = left.rest().inset(3);
      int mapWidth = Math.min(column.w(), column.h() * 416 / 224);
      int mapHeight = Math.min(column.h(), Math.max(mapWidth * 224 / 416, Math.min(112, mapWidth * 4 / 5)));
      this.atlasArea = new Rect(column.x(), column.y(), mapWidth, mapHeight);
      this.atlas.layout(this.atlasArea.x(), this.atlasArea.y(), this.atlasArea.w(), this.atlasArea.h());
      for (int i = 0; i < ZONES.length; i++) {
         int pick = i;
         var marker = this.ui.add(this.atlas.marker(ZONES[i], this.zone == i, () -> {
            this.zone = pick;
            this.message = "";
            this.rebuild();
         }));
         marker.active = this.submitting == 0L;
      }

      this.ui.paint(context -> RpTheme.card(context, side, false));
      Cut card = new Cut(side.inset(7, 7));
      Cut heading = new Cut(card.top(16, 5));
      this.ui.icon(heading.left(16, 4), Items.COMPASS);
      this.ui.text(heading.rest(), RpTheme.t("personage.character.start_zone"), RpTheme.MUTED);
      this.ui.lines(card.rest(), List.of(
         new Ui.Line(ZONES[this.zone].label(), RpTheme.GOLD),
         new Ui.Line(RpTheme.t("personage.character.summary", this.name, this.heightCm), RpTheme.PAPER),
         new Ui.Line(this.primary.displayName(), RpTheme.PAPER),
         new Ui.Line(this.secondary == null ? "—" : this.secondary.displayName(), RpTheme.PAPER),
         new Ui.Line(this.statPair(Profession.Stat.STR, Profession.Stat.AGI), RpTheme.MUTED),
         new Ui.Line(this.statPair(Profession.Stat.VIT, Profession.Stat.WIT), RpTheme.MUTED)
      ));

      this.createButton = this.action(bottom, RpTheme.t("personage.character.create"), RpButton.Style.PRIMARY, this::submit);
      this.createButton.active = this.submitting == 0L;
   }

   private String statPair(Profession.Stat first, Profession.Stat second) {
      return RpTheme.t("personage.character.stat_pair", first.shortText().component(), this.primary.base(first, this.ranged),
         second.shortText().component(), this.primary.base(second, this.ranged));
   }

   private static RpConfig.Shared limits() {
      return RpClient.view == null ? RpConfig.Shared.DEFAULTS : RpClient.view.limits();
   }

   private int parseHeight() {
      return this.heightCm.isEmpty() ? 0 : Integer.parseInt(this.heightCm);
   }

   private void submit() {
      if (this.submitting == 0L) {
         this.submitting = System.currentTimeMillis();
         this.message = RpTheme.t(this.replacement ? "personage.character.saving_class" : "personage.character.finding_spawn");
         if (this.createButton != null) {
            this.createButton.active = false;
         }

         RpClient.send(
            new RpNetwork.Input(
               this.replacement ? "secondary" : "create",
               this.name,
               this.parseHeight(),
               this.primary.name(),
               this.secondary.name(),
               ZONES[this.zone].name(),
               this.ranged
            )
         );
      }
   }

   public void response(String error) {
      if (error != null && !error.isBlank()) {
         this.message = error;
         this.submitting = 0L;
         if (this.createButton != null) {
            this.createButton.active = true;
         }
      }
   }

   @Override
   public void tick() {
      if (this.submitting != 0L && System.currentTimeMillis() - this.submitting > 30000L) {
         this.response(RpTheme.t("personage.character.server_busy"));
      }
   }

   private void back() {
      if (this.replacement) {
         this.minecraft.gui.setScreen(new StatsScreen());
      } else if (this.page > 0) {
         this.go(this.page - 1);
      } else {
         this.minecraft.gui.setScreen(new PauseScreen(true));
      }
   }

   private void go(int next) {
      this.page = next;
      this.message = "";
      this.rebuild();
   }

   private void rebuild() {
      this.clearWidgets();
      this.createButton = null;
      this.init();
   }

   /** For the client game test: show {@code page} with a Warrior primary (so every control is present). */
   public void showForAudit(int page, boolean pickingSecondary, String message) {
      this.page = page;
      this.pickingSecondary = pickingSecondary || this.replacement;
      if (!this.replacement) {
         this.primary = Profession.WARRIOR;
         this.secondary = Profession.MINER;
      }
      this.message = message;
      this.rebuild();
   }

   /** Layout problems of the current page, for the client game test. */
   public List<String> layoutIssues() {
      return this.ui.audit(this.children());
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
      RpTheme.frame(context, this.frame, this.headerBottom);
      if (this.atlasArea != null) {
         this.atlas.draw(context, this.font);
      }
      this.ui.draw(context);
      super.extractRenderState(context, mouseX, mouseY, delta);
      this.ui.tooltips(context, mouseX, mouseY);
   }

   @Override
   public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
      context.fill(0, 0, this.width, this.height, RpTheme.DIM);
   }

   @Override
   public void onClose() {
      this.back();
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }
}
