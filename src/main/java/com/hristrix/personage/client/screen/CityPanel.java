package com.hristrix.personage.client.screen;

import com.hristrix.personage.city.CityWire;
import com.hristrix.personage.client.RpClient;
import com.hristrix.personage.client.ui.CityColorWheel;
import com.hristrix.personage.client.ui.Cut;
import com.hristrix.personage.client.ui.NumericEditBox;
import com.hristrix.personage.client.ui.Rect;
import com.hristrix.personage.client.ui.RpButton;
import com.hristrix.personage.client.ui.RpTheme;
import com.hristrix.personage.client.ui.Ui;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.network.RpNetwork;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The city tab of the RP menu. Every page has the same frame: a title bar (with "back" on sub-pages), the page
 * body, and a status line at the bottom that is reserved for server messages so they never cover controls.
 */
public final class CityPanel {
   private static final int LETTER_PAPER = 0xFFE6C997;
   private static final int LETTER_EDGE = RpTheme.COPPER;
   private static final int LETTER_LINE = 0xFF9D8053;
   private static final int LETTER_TITLE = 0xFF362720;
   private static final int OFFLINE = RpTheme.MUTED;
   private static final int BAR_BACK = RpTheme.METER_BACK;
   private static final int BAR_VOTES = RpTheme.METER_FILL;
   private static final int RESULT_WIDTH = 67;
   private final StatsScreen screen;
   private final String[] options = new String[]{"", "", "", ""};
   private CityPanel.Page page = CityPanel.Page.HOME;
   private CityPanel.Page confirmBack;
   private CityPanel.Page resultsBack;
   private CityWire.View view;
   private Ui ui;
   private Font font;
   private int offset;
   private int color;
   private String name = "";
   private String question = "";
   private String minutes = "60";
   private String message = "";
   private String warning = "";
   private String confirmationTitle = "";
   private boolean error;
   private boolean waiting;
   private long waitingUntil;
   private Runnable confirm;
   private UUID selectedPoll;
   private int archiveReturn;
   private long nextRefresh;
   private long messageUntil;
   private boolean frozen;

   CityPanel(StatsScreen screen) {
      this.screen = screen;
   }

   void open() {
      this.tick(true);
   }

   void tick(boolean immediately) {
      long now = System.currentTimeMillis();
      if (this.waiting && now >= this.waitingUntil) {
         this.waiting = false;
      }

      if (immediately || now >= this.nextRefresh) {
         this.nextRefresh = now + 1500L;
         this.request("view", null, null, null, null, 0);
      }
   }

   void receive(CityWire.View updated) {
      if (!this.frozen && updated != null && updated.offset() == this.offset) {
         boolean changed = !updated.equals(this.view);
         boolean permissions = this.view == null || this.view.steward() != updated.steward() || !this.view.name().equals(updated.name());
         this.view = updated;
         if (updated.message() != null && !updated.message().isEmpty()) {
            this.waiting = false;
            this.message = updated.message().get();
            this.error = updated.error();
            this.messageUntil = System.currentTimeMillis() + 6500L;
            if (!this.error && (this.page == CityPanel.Page.FOUND || this.page == CityPanel.Page.EDIT || this.page == CityPanel.Page.CONFIRM)) {
               this.page = this.page == CityPanel.Page.CONFIRM && this.confirmBack == CityPanel.Page.PEOPLE
                  ? CityPanel.Page.PEOPLE
                  : (this.page == CityPanel.Page.CONFIRM && this.confirmBack == CityPanel.Page.RESULTS ? CityPanel.Page.VOTES : CityPanel.Page.HOME);
               this.offset = 0;
            } else if (!this.error && this.page == CityPanel.Page.POLL) {
               this.page = CityPanel.Page.VOTES;
               this.offset = 0;
            }
         }

         boolean consulPage = this.page == CityPanel.Page.EDIT
            || this.page == CityPanel.Page.INVITE
            || this.page == CityPanel.Page.PEOPLE
            || this.page == CityPanel.Page.PENDING
            || this.page == CityPanel.Page.HISTORY
            || this.page == CityPanel.Page.TRANSFER
            || this.page == CityPanel.Page.POLL;
         if (updated.name().isBlank() && this.page != CityPanel.Page.FOUND && this.page != CityPanel.Page.HOME || consulPage && !updated.steward()) {
            this.page = CityPanel.Page.HOME;
            this.offset = 0;
         }

         if (permissions
            || changed && this.page != CityPanel.Page.FOUND && this.page != CityPanel.Page.EDIT && this.page != CityPanel.Page.POLL
            || updated.message() != null && !updated.message().isEmpty()) {
            this.screen.redrawCity();
         }
      }
   }

   private void request(String action, UUID target, String name, String color, List<String> options, int value) {
      CityWire.Request request = new CityWire.Request(action, target, name, color, options, value, this.offset);
      RpClient.send(new RpNetwork.Input("city", RpClient.JSON.toJson(request), 0, "", "", "", false));
   }

   private void act(String action, UUID target) {
      this.request(action, target, null, null, null, 0);
   }

   private void go(CityPanel.Page destination) {
      this.page = destination;
      this.offset = 0;
      this.waiting = false;
      this.message = "";
      this.screen.redrawCity();
      this.open();
   }

   private void offset(int value) {
      this.offset = Math.max(0, value);
      this.screen.redrawCity();
      this.open();
   }

   private void back() {
      if (this.page == CityPanel.Page.HISTORY || this.page == CityPanel.Page.PENDING) {
         this.go(CityPanel.Page.PEOPLE);
      } else if (this.page == CityPanel.Page.POLL || this.page == CityPanel.Page.ARCHIVE || this.page == CityPanel.Page.ELECTION) {
         this.go(CityPanel.Page.VOTES);
      } else if (this.page == CityPanel.Page.RESULTS) {
         if (this.resultsBack == CityPanel.Page.VOTES) {
            this.go(CityPanel.Page.VOTES);
         } else {
            this.page = CityPanel.Page.ARCHIVE;
            this.offset(this.archiveReturn);
         }
      } else if (this.page == CityPanel.Page.CONFIRM) {
         this.go(this.confirmBack);
      } else {
         this.go(CityPanel.Page.HOME);
      }
   }

   void build(Ui ui, Rect area) {
      this.ui = ui;
      this.font = ui.font;
      Cut c = new Cut(area);
      Rect status = c.bottom(Ui.LINE, 4);
      ui.text(status, () -> !this.message.isBlank() && System.currentTimeMillis() < this.messageUntil ? this.message : "",
         () -> this.error ? RpTheme.RED : RpTheme.GREEN, Ui.Align.LEFT);
      Rect heading = c.top(20, 6);
      Cut body = c;
      if (this.view == null) {
         this.heading(heading, RpTheme.t("personage.city.ui.registry"), Items.BELL);
         ui.text(body.top(Ui.LINE + 20, 0), RpTheme.t("personage.city.ui.loading"), RpTheme.SOFT, Ui.Align.CENTER);
         return;
      }
      switch (this.page) {
         case HOME -> this.home(heading, body);
         case FOUND, EDIT -> this.identity(heading, body);
         case INVITE -> this.availableInvites(heading, body);
         case PEOPLE -> this.population(heading, body);
         case PENDING -> this.pending(heading, body);
         case HISTORY -> this.history(heading, body);
         case TRANSFER -> this.transfer(heading, body);
         case VOTES -> this.votes(heading, body);
         case ARCHIVE -> this.archive(heading, body);
         case RESULTS -> this.results(heading, body, this.view.archived().stream().filter(poll -> poll.id().equals(this.selectedPoll)).findFirst().orElse(null), false);
         case POLL -> this.pollForm(heading, body);
         case ELECTION -> this.results(heading, body, this.view.election(), true);
         case CONFIRM -> this.confirmation(heading, body);
      }
   }

   private void heading(Rect bar, String title, Item icon) {
      this.ui.paint(context -> RpTheme.bar(context, bar));
      Cut h = new Cut(bar.inset(2, 1));
      Rect back = null;
      if (this.page != CityPanel.Page.HOME) {
         String label = RpTheme.t("personage.city.ui.back");
         back = h.left(Math.max(50, RpButton.fit(this.font, label, false)), 6).middle(16);
         this.ui.button(back, label, this::back);
      }
      this.ui.icon(h.right(16, 6), icon);
      // Keep the title centred on the bar: take the same width from the left as the back button uses.
      if (back == null) {
         h.left(22, 0);
      } else {
         h.right(Math.max(0, back.w() - 22), 0);
      }
      this.ui.text(h.rest(), title, RpTheme.GOLD, Ui.Align.CENTER);
   }

   private RpButton button(Rect area, String text, Item icon, boolean danger, Runnable action) {
      return this.ui.button(area, text, icon, danger ? RpButton.Style.DANGER : RpButton.Style.NORMAL, action);
   }

   private int fit(String text, Item icon) {
      return RpButton.fit(this.font, text, icon != null);
   }

   private void home(Rect heading, Cut body) {
      if (this.view.invitation() != null) {
         this.invitation(heading, body, this.view.invitation(), false);
      } else if (this.view.transfer() != null) {
         this.invitation(heading, body, this.view.transfer(), true);
      } else if (this.view.name().isBlank()) {
         this.heading(heading, RpTheme.t("personage.city.ui.registry"), Items.BELL);
         if (this.view.canFound()) {
            String label = RpTheme.t("personage.city.ui.create_village");
            this.button(body.bottom(19, 6).center(Math.max(152, this.fit(label, Items.BELL)), 19), label, Items.BELL, false, () -> {
               this.name = "";
               this.color = 2;
               this.go(CityPanel.Page.FOUND);
            });
         }
         String how = RpTheme.t("personage.city.ui.how_to_join");
         int side = Math.max(8, body.width() / 12);
         Rect cardArea = body.rest().inset(side, 0);
         int textWidth = cardArea.w() - 20;
         Rect card = cardArea.top(Math.min(cardArea.h(), 8 + Ui.LINE + 6 + this.ui.wrappedHeight(how, textWidth) + 8));
         this.ui.paint(context -> RpTheme.tintedCard(context, card, RpTheme.COPPER));
         Cut k = new Cut(card.inset(10, 8));
         this.ui.text(k.top(Ui.LINE, 6), RpTheme.t("personage.city.ui.not_member"), RpTheme.GOLD, Ui.Align.CENTER);
         this.ui.wrap(k.rest(), how, RpTheme.PAPER);
      } else {
         this.heading(heading, RpTheme.t("personage.city.ui.registry"), Items.BELL);
         // The dossier footer leaves at most 183 pixels here; reserve room for three action rows.
         boolean spacious = body.height() >= 170;
         Rect info = body.top(spacious ? 46 : 34, 8);
         int tint = CityColorWheel.rgb(CityColorWheel.index(this.view.color()));
         this.ui.paint(context -> RpTheme.tintedCard(context, info, tint));
         Cut k = new Cut(info.inset(8, 4));
         this.ui.icon(k.left(16, 8), this.view.steward() ? Items.GOLDEN_HELMET : Items.BOOK);
         Rect[] halves = k.rest().columns(2, 8);
         Rect[] left = halves[0].middle(Ui.LINE * 2 + 5).rows(2, 5);
         Rect[] right = halves[1].middle(Ui.LINE * 2 + 5).rows(2, 5);
         this.ui.text(left[0], this.view.name(), RpTheme.GOLD);
         this.ui.text(left[1], this.view.steward() ? RpTheme.t("personage.city.ui.role_consul") : RpTheme.t("personage.city.ui.consul", this.view.consul()), RpTheme.PAPER);
         this.ui.text(right[0], RpTheme.t("personage.city.ui.occupied_reserved", this.view.occupied(), this.view.reserved()), RpTheme.PAPER);
         this.ui.text(right[1], RpTheme.t("personage.city.ui.free_capacity", this.view.free(), this.view.limit()), RpTheme.SOFT);

         Rect[] exits = body.bottom(17, 6).columns(2, 8);
         this.ui.paint(context -> context.fill(exits[0].x(), exits[0].y() - 4, exits[1].right(), exits[0].y() - 3, RpTheme.DIVIDER));
         String votes = this.view.current() == null && this.view.election() == null ? RpTheme.t("personage.city.ui.votes") : RpTheme.t("personage.city.ui.votes_alert");
         if (this.view.steward()) {
            int columns = body.width() >= 360 ? 3 : 2;
            int rows = (6 + columns - 1) / columns;
            int actionHeight = spacious ? Math.min(29, (body.height() - (rows - 1) * 5) / rows) : 17;
            Rect grid = body.top(rows * actionHeight + (rows - 1) * 5, 0);
            Rect[][] cells = new Rect[rows][];
            Rect[] rowAreas = grid.rows(rows, 5);
            for (int r = 0; r < rows; r++) {
               cells[r] = rowAreas[r].columns(columns, 5);
            }
            Runnable edit = () -> {
               this.name = this.view.name();
               this.color = CityColorWheel.index(this.view.color());
               this.go(CityPanel.Page.EDIT);
            };
            Runnable abdicate = () -> this.confirm(
               RpTheme.t("personage.city.ui.abdication"),
               this.view.nobles() <= 1 ? RpTheme.t("personage.city.ui.abdicate_disband") : RpTheme.t("personage.city.ui.abdicate_stay"),
               () -> this.act("abdicate", null)
            );
            Object[][] actions = new Object[][]{
               {RpTheme.t("personage.city.ui.invite_citizen"), Items.WRITABLE_BOOK, false, (Runnable)() -> this.go(CityPanel.Page.INVITE)},
               {RpTheme.t("personage.city.ui.population"), Items.EMERALD, false, (Runnable)() -> this.go(CityPanel.Page.PEOPLE)},
               {RpTheme.t("personage.city.ui.edit_city"), Items.BELL, false, edit},
               {votes, Items.PAPER, false, (Runnable)() -> this.go(CityPanel.Page.VOTES)},
               {RpTheme.t("personage.city.ui.hand_over"), Items.GOLDEN_HELMET, false, (Runnable)() -> this.go(CityPanel.Page.TRANSFER)},
               {RpTheme.t("personage.city.ui.abdication"), Items.BOOK, true, abdicate}
            };
            for (int i = 0; i < actions.length; i++) {
               Object[] a = actions[i];
               this.button(cells[i / columns][i % columns], (String)a[0], (Item)a[1], (Boolean)a[2], (Runnable)a[3]);
            }
            this.button(exits[1], RpTheme.t("personage.city.ui.disband"), Items.TNT, true, () -> this.confirm(
               RpTheme.t("personage.city.ui.disband_title"), RpTheme.t("personage.city.ui.disband_warning"), () -> this.act("disband", null)
            ));
         } else {
            this.button(body.top(20, 0).left(Math.max(140, this.fit(votes, Items.PAPER))), votes, Items.PAPER, false, () -> this.go(CityPanel.Page.VOTES));
         }

         this.button(exits[0], RpTheme.t("personage.city.ui.leave"), Items.OAK_DOOR, true, () -> this.confirm(
            RpTheme.t("personage.city.ui.leave_title"),
            this.view.steward()
               ? (this.view.nobles() <= 1 ? RpTheme.t("personage.city.ui.leave_disband") : RpTheme.t("personage.city.ui.leave_election"))
               : RpTheme.t("personage.city.ui.leave_member"),
            () -> this.act("leave", null)
         ));
      }
   }

   private void invitation(Rect heading, Cut body, CityWire.Letter letter, boolean transfer) {
      this.heading(heading, transfer ? RpTheme.t("personage.city.ui.transfer_letter") : RpTheme.t("personage.city.ui.invite_letter"), Items.WRITABLE_BOOK);
      Rect paper = body.rest().inset(Math.clamp((body.width() - 260) / 2, 0, body.width() / 10), 0);
      int shade = CityColorWheel.rgb(CityColorWheel.index(letter.color()));
      this.ui.paint(context -> {
         context.fill(paper.x(), paper.y(), paper.right(), paper.bottom(), LETTER_EDGE);
         context.fill(paper.x() + 1, paper.y() + 1, paper.right() - 1, paper.bottom() - 1, LETTER_PAPER);
         context.outline(paper.x() + 5, paper.y() + 5, paper.w() - 10, paper.h() - 10, LETTER_LINE);
         context.fill(paper.x() + 10, paper.y() + 10, paper.x() + 15, paper.bottom() - 10, shade);
      });
      Cut p = new Cut(paper.inset(9, 9));
      p.left(6, 6);
      Rect[] answers = p.bottom(17, 5).columns(2, 8);
      this.button(answers[0], transfer ? RpTheme.t("personage.city.ui.accept") : RpTheme.t("personage.city.ui.accept_invite"), null, false, () -> {
         if (transfer) {
            this.request("transfer_accept", letter.sender(), Long.toString(letter.deadline()), null, null, 0);
         } else {
            this.act("accept", letter.townId());
         }
      });
      this.button(answers[1], transfer ? RpTheme.t("personage.city.ui.decline") : RpTheme.t("personage.city.ui.decline_invite"), null, true, () -> {
         if (transfer) {
            this.request("transfer_decline", letter.sender(), Long.toString(letter.deadline()), null, null, 0);
         } else {
            this.act("decline", letter.townId());
         }
      });
      if (transfer) {
         this.ui.text(p.bottom(Ui.LINE, 5), () -> remaining(letter.deadline()), RpTheme.INK, Ui.Align.LEFT);
      }
      Cut title = new Cut(p.top(16, 5));
      this.ui.icon(title.left(16, 5), Items.WRITTEN_BOOK);
      this.ui.text(title.rest(), letter.town(), LETTER_TITLE);
      this.ui.text(p.top(Ui.LINE, 5), RpTheme.t("personage.city.ui.from_consul", letter.consul()), RpTheme.INK);
      this.ui.wrap(p.rest(), transfer ? RpTheme.t("personage.city.ui.transfer_letter_body") : RpTheme.t("personage.city.ui.invite_letter_body"), RpTheme.INK);
   }

   private void identity(Rect heading, Cut body) {
      boolean edit = this.page == CityPanel.Page.EDIT;
      this.heading(heading, edit ? RpTheme.t("personage.city.ui.edit_title") : RpTheme.t("personage.city.ui.found_title"), Items.BELL);
      int wheel = Math.clamp(Math.min(body.height(), body.width() * 2 / 5), 63, 106);
      Rect wheelArea = body.left(wheel, 12).top(wheel);
      this.ui.add(new CityColorWheel(wheelArea.x(), wheelArea.y(), wheelArea.w(), this.color, value -> this.color = value));
      String nameLabel = RpTheme.t("personage.city.ui.city_name");
      this.button(body.bottom(17, 0), edit ? RpTheme.t("personage.city.ui.save_city") : RpTheme.t("personage.city.ui.found_village"), Items.BELL, false, () -> {
         if (!this.waiting) {
            this.waiting = true;
            this.waitingUntil = System.currentTimeMillis() + 4000L;
            this.request(edit ? "edit" : "found", null, this.name, CityColorWheel.COLORS[this.color].serialize(), null, 0);
         }
      });
      this.ui.text(body.top(Ui.LINE, 4), nameLabel, RpTheme.PAPER);
      this.field(nameLabel, this.name, body.top(16, 8), 28, value -> this.name = value, false);
      Rect preview = body.top(34, 0);
      this.ui.paint(context -> RpTheme.card(context, preview, false));
      Cut k = new Cut(preview.inset(5, 4));
      Rect swatchRow = k.top(12, 4);
      Cut s = new Cut(swatchRow);
      Rect swatch = s.left(12, 6);
      this.ui.claim(swatch, "colour swatch");
      this.ui.paint(context -> {
         context.fill(swatch.x() + 1, swatch.y() + 1, swatch.right() - 1, swatch.bottom() - 1, CityColorWheel.rgb(this.color));
         context.outline(swatch.x(), swatch.y(), swatch.w(), swatch.h(), RpTheme.GOLD);
      });
      this.ui.text(s.rest(), () -> CityColorWheel.name(this.color), RpTheme.PAPER, Ui.Align.LEFT);
      Rect strip = k.rest();
      this.ui.paint(context -> context.fill(strip.x(), strip.y(), strip.right(), strip.bottom(), 0xFFB59A79));
      this.ui.text(strip.inset(3, 0), () -> this.name.isBlank() ? nameLabel : this.name, () -> CityColorWheel.rgb(this.color), Ui.Align.LEFT);
   }

   private void field(String description, String value, Rect area, int max, Consumer<String> changed, boolean number) {
      NumericEditBox field = this.ui.add(new NumericEditBox(this.font, area.x(), area.y(), area.w(), area.h(), Component.literal(description)));
      field.setMaxLength(max);
      field.setHint(Component.literal(description));
      if (number) {
         field.setMaxDigits(5);
      }

      field.setValue(value);
      field.setResponder(changed);
   }

   /** A pager row: "first–last / total" on the left, ‹ › on the right. */
   private void controls(Rect row, int first, int total, int count) {
      Cut r = new Cut(row);
      this.button(r.right(24, 4), "›", null, false, () -> this.offset(first + count)).active = first + count < total;
      this.button(r.right(24, 8), "‹", null, false, () -> this.offset(first - count)).active = first > 0;
      this.ui.text(r.rest(), RpTheme.t("personage.format.page_range", first + 1, Math.min(first + count, total), total), RpTheme.SOFT);
   }

   private void population(Rect heading, Cut body) {
      this.heading(heading, RpTheme.t("personage.city.ui.population"), Items.EMERALD);
      Rect[] counts = body.top(Ui.LINE, 6).columns(2, 8);
      this.ui.text(counts[0], RpTheme.t("personage.city.ui.occupied_reserved_short", this.view.occupied(), this.view.reserved()), RpTheme.PAPER);
      this.ui.text(counts[1], RpTheme.t("personage.city.ui.free_cap_short", this.view.free(), this.view.limit()), RpTheme.PAPER);
      if (this.view.steward()) {
         Rect[] tools = body.top(16, 6).columns(2, 8);
         this.button(tools[0], RpTheme.t("personage.city.ui.pending"), Items.WRITABLE_BOOK, false, () -> this.go(CityPanel.Page.PENDING));
         this.button(tools[1], RpTheme.t("personage.city.ui.history"), Items.WRITTEN_BOOK, false, () -> this.go(CityPanel.Page.HISTORY));
      }

      this.personRows(this.view.members(), body, RpTheme.t("personage.city.ui.kick"), "kick");
   }

   private void availableInvites(Rect heading, Cut body) {
      this.heading(heading, RpTheme.t("personage.city.ui.invite_citizen"), Items.WRITABLE_BOOK);
      if (this.view.nearbyCount() == 0) {
         this.ui.wrap(body.rest().inset(4, 6), this.view.free() == 0 ? RpTheme.t("personage.city.ui.no_places") : RpTheme.t("personage.city.ui.no_nearby", inviteRange()), RpTheme.PAPER);
         return;
      }
      // The server sends five people per page.
      if (this.view.nearbyCount() > CityWire.PAGE_SIZE) {
         this.controls(body.bottom(14, 4), this.offset, this.view.nearbyCount(), CityWire.PAGE_SIZE);
      }
      String label = RpTheme.t("personage.city.ui.invite");
      int rowHeight = Math.clamp((body.height() - 2 * (CityWire.PAGE_SIZE - 1)) / CityWire.PAGE_SIZE, 13, 18);
      for (CityWire.Person person : this.view.nearby()) {
         Cut row = new Cut(body.top(rowHeight, 2));
         this.button(row.right(Math.max(60, this.fit(label, null)), 4), label, null, false, () -> this.act("invite", person.id()));
         Rect card = row.rest();
         this.ui.paint(context -> RpTheme.tintedCard(context, card, RpTheme.GREEN));
         Rect[] columns = card.inset(7, 0).columns(2, 6);
         this.ui.text(columns[0], person.name(), RpTheme.PAPER);
         this.ui.text(columns[1], person.account(), RpTheme.SOFT);
      }
   }

   private void people(Rect heading, Cut body, String title, List<CityWire.Person> people, Item icon, String button, String action, String empty) {
      this.heading(heading, title, icon);
      if (people.isEmpty()) {
         this.ui.wrap(body.rest().inset(4, 6), empty, RpTheme.PAPER);
      } else {
         this.personRows(people, body, button, action);
      }
   }

   private void personRows(List<CityWire.Person> people, Cut body, String actionLabel, String action) {
      int rowHeight = 22;
      int gap = 2;
      int rows = Math.max(1, (body.height() + gap) / (rowHeight + gap));
      if (people.size() > rows) {
         rows = Math.max(1, (body.height() - 18 + gap) / (rowHeight + gap));
      }
      int from = Math.min(this.offset, Math.max(0, (people.size() - 1) / rows * rows));
      int end = Math.min(from + rows, people.size());
      if (people.size() > rows) {
         this.controls(body.bottom(14, 4), from, people.size(), rows);
      }
      int buttonWidth = Math.max(60, this.fit(actionLabel, null));

      for (int i = from; i < end; i++) {
         CityWire.Person person = people.get(i);
         Cut row = new Cut(body.top(rowHeight, gap));
         boolean canAct = !action.equals("kick") || this.view.steward() && !person.consul();
         if (canAct) {
            this.button(row.right(buttonWidth, 4).middle(16), actionLabel, null, action.equals("kick"), () -> {
               if (action.equals("kick")) {
                  this.confirm(RpTheme.t("personage.city.ui.kick_title"), RpTheme.t("personage.city.ui.kick_warning", person.name()), () -> this.act(action, person.id()));
               } else {
                  this.act(action, person.id());
               }
            });
         }
         Rect card = row.rest();
         this.ui.paint(context -> RpTheme.tintedCard(context, card, person.online() ? RpTheme.GREEN : OFFLINE));
         Rect[] lines = card.inset(7, 0).middle(Ui.LINE * 2 + 2).rows(2, 2);
         this.ui.text(lines[0], person.consul() ? RpTheme.t("personage.city.member_consul", person.name()) : person.name(), RpTheme.PAPER);
         this.ui.text(lines[1], RpTheme.t(person.online() ? "personage.city.ui.online" : "personage.city.ui.offline", person.account()), RpTheme.SOFT);
      }
   }

   private void pending(Rect heading, Cut body) {
      this.heading(heading, RpTheme.t("personage.city.ui.pending"), Items.WRITABLE_BOOK);
      List<CityWire.Entry> pending = this.view.pending();
      if (pending.isEmpty()) {
         this.ui.text(body.top(Ui.LINE + 12, 0), RpTheme.t("personage.city.ui.no_reserved"), RpTheme.SOFT, Ui.Align.CENTER);
         return;
      }
      int rowHeight = 18;
      int rows = Math.max(1, (body.height() + 2) / (rowHeight + 2));
      if (pending.size() > rows) {
         rows = Math.max(1, (body.height() - 18 + 2) / (rowHeight + 2));
      }
      int from = Math.min(this.offset, Math.max(0, (pending.size() - 1) / rows * rows));
      if (pending.size() > rows) {
         this.controls(body.bottom(14, 4), from, pending.size(), rows);
      }
      String cancel = RpTheme.t("personage.city.ui.cancel");
      for (int i = from; i < Math.min(pending.size(), from + rows); i++) {
         CityWire.Entry entry = pending.get(i);
         Cut row = new Cut(body.top(rowHeight, 2));
         this.button(row.right(Math.max(60, this.fit(cancel, null)), 4).middle(16), cancel, null, true, () -> this.act("cancel", entry.target()));
         Rect card = row.rest();
         this.ui.paint(context -> RpTheme.tintedCard(context, card, RpTheme.COPPER));
         this.ui.text(card.inset(7, 0), RpTheme.t("personage.format.pair", entry.name(), date(entry.sent())), RpTheme.PAPER);
      }
   }

   private void history(Rect heading, Cut body) {
      this.heading(heading, RpTheme.t("personage.city.ui.history"), Items.WRITTEN_BOOK);
      if (this.view.historySize() == 0) {
         this.ui.text(body.top(Ui.LINE + 12, 0), RpTheme.t("personage.city.ui.no_sent"), RpTheme.SOFT, Ui.Align.CENTER);
         return;
      }
      // The server sends five entries per page.
      if (this.view.historySize() > CityWire.PAGE_SIZE) {
         this.controls(body.bottom(14, 4), this.offset, this.view.historySize(), CityWire.PAGE_SIZE);
      }
      int rowHeight = Math.clamp((body.height() - 2 * (CityWire.PAGE_SIZE - 1)) / CityWire.PAGE_SIZE, 13, 16);
      for (CityWire.Entry entry : this.view.history()) {
         Rect card = body.top(rowHeight, 2);
         this.ui.paint(context -> RpTheme.tintedCard(context, card, RpTheme.COPPER));
         Rect[] columns = card.inset(7, 0).columns(3, 6);
         this.ui.text(columns[0], entry.name(), RpTheme.PAPER);
         this.ui.text(columns[1], date(entry.sent()), RpTheme.SOFT);
         this.ui.text(columns[2], status(entry.status()), RpTheme.GOLD);
      }
   }

   private void transfer(Rect heading, Cut body) {
      if (this.view.transferPending() == 0L) {
         this.people(heading, body, RpTheme.t("personage.city.ui.transfer_title"), this.view.successors(), Items.GOLDEN_HELMET, RpTheme.t("personage.city.ui.offer"), "transfer", RpTheme.t("personage.city.ui.no_successor", inviteRange()));
      } else {
         this.heading(heading, RpTheme.t("personage.city.ui.transfer_title"), Items.GOLDEN_HELMET);
         body.top(6, 0);
         this.ui.text(body.top(Ui.LINE, 8), RpTheme.t("personage.city.ui.transfer_waiting"), RpTheme.PAPER, Ui.Align.CENTER);
         this.ui.text(body.top(Ui.LINE, 8), () -> remaining(this.view.transferPending()), RpTheme.GOLD, Ui.Align.CENTER);
         String cancel = RpTheme.t("personage.city.ui.transfer_cancel");
         this.button(body.top(17, 0).center(Math.max(145, this.fit(cancel, null)), 17), cancel, null, true, () -> this.act("transfer_cancel", null));
      }
   }

   private void votes(Rect heading, Cut body) {
      this.heading(heading, RpTheme.t("personage.city.ui.votes"), Items.PAPER);
      Rect[] tabs = body.top(17, 6).columns(2, 6);
      RpButton current = this.ui.button(tabs[0], RpTheme.t("personage.city.ui.current"), Items.PAPER, RpButton.Style.TAB, () -> this.go(CityPanel.Page.VOTES));
      current.selected(true);
      current.active = false;
      this.ui.button(tabs[1], RpTheme.t("personage.city.ui.past"), Items.WRITTEN_BOOK, RpButton.Style.TAB, () -> this.go(CityPanel.Page.ARCHIVE));
      if (this.view.election() != null) {
         this.button(body.top(19, 6), RpTheme.t("personage.city.ui.election_alert"), Items.GOLDEN_HELMET, false, () -> this.go(CityPanel.Page.ELECTION));
      }

      if (this.view.current() == null) {
         if (this.view.steward()) {
            String ask = RpTheme.t("personage.city.ui.ask_citizens");
            this.button(body.bottom(18, 6).left(Math.max(184, this.fit(ask, Items.WRITABLE_BOOK))), ask, Items.WRITABLE_BOOK, false, () -> {
               this.question = "";
               this.minutes = "60";
               Arrays.fill(this.options, "");
               this.go(CityPanel.Page.POLL);
            });
         }
         this.ui.text(body.top(Ui.LINE, 0).inset(4, 0), RpTheme.t("personage.city.ui.no_poll"), RpTheme.SOFT);
      } else {
         String open = RpTheme.t("personage.city.ui.open_poll");
         this.button(body.bottom(18, 6).left(Math.max(171, this.fit(open, Items.PAPER))), open, Items.PAPER, false, () -> {
            this.selectedPoll = this.view.current().id();
            this.resultsBack = CityPanel.Page.VOTES;
            this.page = CityPanel.Page.RESULTS;
            this.offset = 0;
            this.screen.redrawCity();
         });
         this.ui.wrap(body.rest().inset(4, 0), this.view.current().question().get(), RpTheme.GOLD);
      }
   }

   private void archive(Rect heading, Cut body) {
      this.heading(heading, RpTheme.t("personage.city.ui.past_polls"), Items.WRITTEN_BOOK);
      if (this.view.archivedSize() == 0) {
         this.ui.text(body.top(Ui.LINE + 12, 0), RpTheme.t("personage.city.ui.no_past_polls"), RpTheme.SOFT, Ui.Align.CENTER);
         return;
      }
      // The server sends five polls per page.
      if (this.view.archivedSize() > CityWire.PAGE_SIZE) {
         this.controls(body.bottom(14, 4), this.offset, this.view.archivedSize(), CityWire.PAGE_SIZE);
      }
      int rowHeight = Math.clamp((body.height() - 2 * (CityWire.PAGE_SIZE - 1)) / CityWire.PAGE_SIZE, 13, 17);
      for (CityWire.Ballot poll : this.view.archived()) {
         this.button(body.top(rowHeight, 2), poll.question().get(), Items.WRITTEN_BOOK, false, () -> {
            this.selectedPoll = poll.id();
            this.archiveReturn = this.offset;
            this.resultsBack = CityPanel.Page.ARCHIVE;
            this.page = CityPanel.Page.RESULTS;
            this.screen.redrawCity();
         });
      }
   }

   private void pollForm(Rect heading, Cut body) {
      this.heading(heading, RpTheme.t("personage.city.ui.new_poll"), Items.WRITABLE_BOOK);
      this.field(RpTheme.t("personage.city.ui.question"), this.question, body.top(16, 5), 110, value -> this.question = value, false);
      Rect[] rows = new Rect[]{body.top(16, 5), body.top(16, 8)};
      for (int i = 0; i < 4; i++) {
         int choice = i;
         this.field(
            RpTheme.t(i < 2 ? "personage.city.ui.answer_required" : "personage.city.ui.answer", i + 1),
            this.options[i],
            rows[i / 2].columns(2, 8)[i % 2],
            55,
            value -> this.options[choice] = value,
            false
         );
      }

      this.ui.text(body.top(Ui.LINE, 5), RpTheme.t("personage.city.ui.duration"), RpTheme.SOFT);
      Cut row = new Cut(body.top(17, 0));
      String start = RpTheme.t("personage.city.ui.start_poll");
      this.button(row.right(Math.max(137, this.fit(start, Items.PAPER)), 8), start, Items.PAPER, false, () -> {
         if (!this.waiting) {
            int time = this.minutes.isBlank() ? 0 : Integer.parseInt(this.minutes);
            this.waiting = true;
            this.waitingUntil = System.currentTimeMillis() + 4000L;
            this.request("poll_create", null, this.question, null, Arrays.stream(this.options).filter(value -> !value.isBlank()).toList(), time);
         }
      });
      this.field(RpTheme.t("personage.city.ui.minutes"), this.minutes, row.left(78, 0), 5, value -> this.minutes = value, true);
   }

   private void results(Rect heading, Cut body, CityWire.Ballot archived, boolean election) {
      CityWire.Ballot ballot = election
         ? this.view.election()
         : (this.view.current() != null && this.view.current().id().equals(this.selectedPoll) ? this.view.current() : archived);
      this.heading(heading, election ? RpTheme.t("personage.city.ui.election") : RpTheme.t("personage.city.ui.poll"), election ? Items.GOLDEN_HELMET : Items.PAPER);
      if (ballot == null) {
         this.ui.text(body.top(Ui.LINE + 12, 0), RpTheme.t("personage.city.ui.vote_unavailable"), RpTheme.SOFT, Ui.Align.CENTER);
         return;
      }
      boolean active = ballot.status().equals("active");
      if (election) {
         this.ui.text(body.top(Ui.LINE, 6).inset(4, 0), () -> remaining(ballot.deadline()), RpTheme.GOLD, Ui.Align.LEFT);
      } else {
         String text = ballot.question().get();
         int width = body.width() - 8;
         this.ui.wrap(body.top(Math.min(Ui.STEP + Ui.LINE, this.ui.wrappedHeight(text, width)), 6).inset(4, 0), text, RpTheme.GOLD);
      }

      if (active && this.view.steward() && !election) {
         Rect[] tools = body.bottom(16, 5).columns(2, 6);
         this.button(tools[0], RpTheme.t("personage.city.ui.finish_early"), null, false, () -> this.act("poll_finish", ballot.id()));
         this.button(tools[1], RpTheme.t("personage.city.ui.delete_poll"), null, true, () -> this.confirm(
            RpTheme.t("personage.city.ui.delete_poll_title"), RpTheme.t("personage.city.ui.delete_poll_warning"), () -> this.act("poll_delete", ballot.id())
         ));
      }

      int total = ballot.choices().stream().mapToInt(CityWire.Choice::votes).sum();
      int choices = ballot.choices().size();
      int summary = active ? Ui.LINE : Ui.LINE * 2 + 2;
      int row = election ? 16 : Math.clamp((body.height() - summary - 6) / Math.max(1, choices), 12, 17);
      int shown = election ? Math.max(1, (body.height() - summary - 6) / row) : choices;
      boolean paged = election && choices > shown;
      if (paged) {
         shown = Math.max(1, (body.height() - 18) / row);
         this.controls(body.bottom(14, 4), Math.min(this.offset, choices - 1), choices, shown);
      } else {
         Cut lines = new Cut(body.bottom(summary, 6).inset(4, 0));
         if (active) {
            this.ui.text(lines.rest(), () -> RpTheme.t("personage.city.ui.votes_remaining", total, remaining(ballot.deadline())), RpTheme.SOFT, Ui.Align.LEFT);
         } else {
            int best = ballot.choices().stream().mapToInt(CityWire.Choice::votes).max().orElse(0);
            List<String> leaders = ballot.choices().stream().filter(choice -> choice.votes() == best).map(CityWire.Choice::text).toList();
            String outcome = best == 0
               ? RpTheme.t("personage.city.ui.no_votes")
               : (leaders.size() == 1 ? RpTheme.t("personage.city.ui.leading", leaders.getFirst()) : RpTheme.t("personage.city.ui.tie", String.join(RpTheme.t("personage.format.list_separator"), leaders)));
            this.ui.text(lines.top(Ui.LINE, 2), outcome, RpTheme.GOLD);
            this.ui.text(lines.rest(), RpTheme.t("personage.city.ui.votes_closed", total, status(ballot.status()), date(ballot.closedAt())), RpTheme.SOFT);
         }
      }

      int from = election ? Math.min(this.offset, Math.max(0, choices - 1)) : 0;
      for (int i = from; i < Math.min(from + shown, choices); i++) {
         CityWire.Choice choice = ballot.choices().get(i);
         int option = i;
         double rate = total == 0 ? 0.0 : (double)choice.votes() / total;
         Cut line = new Cut(body.top(row - 1, 1));
         Rect bar = line.right(RESULT_WIDTH, 4);
         RpButton entry = this.ui.button(line.rest(), choice.text(), null, RpButton.Style.TAB, () -> {
            if (election) {
               this.act("election_vote", choice.id());
            } else {
               this.request("poll_vote", ballot.id(), null, null, null, option);
            }
         });
         entry.selected(ballot.ownChoice() == i);
         entry.active = active;
         this.ui.paint(context -> {
            context.fill(bar.x(), bar.y() + 1, bar.right(), bar.bottom() - 1, BAR_BACK);
            context.fill(bar.x(), bar.y() + 1, bar.x() + (int)(rate * bar.w()), bar.bottom() - 1, BAR_VOTES);
         });
         this.ui.text(bar.inset(4, 0), RpTheme.t("personage.city.ui.vote_share", choice.votes(), Math.round(rate * 100.0)), RpTheme.PAPER);
      }
   }

   private void confirm(String title, String warning, Runnable accept) {
      this.confirmBack = this.page;
      this.confirmationTitle = title;
      this.warning = warning;
      this.confirm = accept;
      this.go(CityPanel.Page.CONFIRM);
   }

   private void confirmation(Rect heading, Cut body) {
      this.heading(heading, this.confirmationTitle, Items.TNT);
      Rect[] answers = body.bottom(18, 6).columns(2, 7);
      this.button(answers[0], RpTheme.t("personage.city.ui.cancel_action"), null, false, this::back);
      this.button(answers[1], RpTheme.t("personage.city.ui.confirm"), null, true, this.confirm);
      body.top(4, 0);
      int textWidth = body.width() - 24;
      Rect card = body.top(Math.min(body.height(), this.ui.wrappedHeight(this.warning, textWidth) + 20), 0);
      this.ui.paint(context -> RpTheme.tintedCard(context, card, RpTheme.RED));
      this.ui.wrap(card.inset(12, 10), this.warning, RpTheme.PAPER);
   }

   /** For the client game test: show {@code page} with the current data (and {@code poll} for RESULTS). */
   public void showForAudit(String page, UUID poll, String warning) {
      this.page = CityPanel.Page.valueOf(page);
      this.offset = 0;
      this.selectedPoll = poll;
      this.confirmationTitle = warning;
      this.warning = warning;
      this.confirmBack = CityPanel.Page.HOME;
      this.confirm = () -> {
      };
      this.message = warning;
      this.messageUntil = Long.MAX_VALUE;
      this.screen.redrawCity();
   }

   /** For the client game test: replace the data without a server round trip and ignore server updates. */
   public void receiveForAudit(CityWire.View model) {
      this.view = model;
      this.frozen = model != null;
   }

   public static List<String> pages() {
      return Arrays.stream(CityPanel.Page.values()).map(Enum::name).toList();
   }

   private static int inviteRange() {
      return RpClient.view == null ? RpConfig.Shared.DEFAULTS.inviteRange() : RpClient.view.limits().inviteRange();
   }

   private static String date(long time) {
      ZoneId zone = RpClient.view == null ? RpConfig.Shared.DEFAULTS.zone() : RpClient.view.limits().zone();
      if (time == 0L) {
         return "—";
      }
      ZonedDateTime at = Instant.ofEpochMilli(time).atZone(zone);
      return RpTheme.t("personage.format.date_time", twoDigits(at.getDayOfMonth()), twoDigits(at.getMonthValue()), Integer.toString(at.getYear()),
         twoDigits(at.getHour()), twoDigits(at.getMinute()));
   }

   private static String twoDigits(int value) {
      return "%02d".formatted(value);
   }

   private static String remaining(long until) {
      long seconds = Math.max(0L, (until - System.currentTimeMillis() + 999L) / 1000L);
      if (seconds >= 86400L) {
         return RpTheme.t("personage.time.days_hours", seconds / 86400L, seconds / 3600L % 24L);
      } else {
         return seconds >= 3600L
            ? RpTheme.t("personage.time.hours_minutes", seconds / 3600L, seconds / 60L % 60L)
            : RpTheme.t("personage.time.minutes_seconds", seconds / 60L, seconds % 60L);
      }
   }

   private static String status(String key) {
      return switch (key) {
         case "pending" -> RpTheme.t("personage.city.ui.status.pending");
         case "accepted" -> RpTheme.t("personage.city.ui.status.accepted");
         case "declined" -> RpTheme.t("personage.city.ui.status.declined");
         case "cancelled" -> RpTheme.t("personage.city.ui.status.cancelled");
         case "capacity" -> RpTheme.t("personage.city.ui.status.capacity");
         case "finished" -> RpTheme.t("personage.city.ui.status.finished");
         case "early" -> RpTheme.t("personage.city.ui.status.early");
         case "disbanded" -> RpTheme.t("personage.city.ui.status.disbanded");
         default -> RpTheme.t("personage.city.ui.status.void");
      };
   }

   private static enum Page {
      HOME,
      FOUND,
      EDIT,
      INVITE,
      PEOPLE,
      PENDING,
      HISTORY,
      TRANSFER,
      VOTES,
      ARCHIVE,
      RESULTS,
      POLL,
      ELECTION,
      CONFIRM;
   }
}
