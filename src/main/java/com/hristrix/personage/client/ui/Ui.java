package com.hristrix.personage.client.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;

/**
 * Builds one screen's content: widgets go to the screen, everything drawn by hand is queued here and painted
 * every frame. Each text and icon claims the area it may use; {@link #audit} checks that no claim or widget
 * overlaps another and that all of them stay inside the frame.
 */
public final class Ui {
   public static final int LINE = 9;
   public static final int STEP = 11;
   private static final int WRAP = 230;
   private static final String ELLIPSIS = "…";
   public final Font font;
   private final Function<AbstractWidget, AbstractWidget> sink;
   private final List<Consumer<GuiGraphicsExtractor>> painters = new ArrayList<>();
   private final List<Claim> claims = new ArrayList<>();
   private final List<Hover> hovers = new ArrayList<>();
   private final List<Hover> frameHovers = new ArrayList<>();
   private Rect bounds;

   public Ui(Font font, Function<AbstractWidget, AbstractWidget> sink) {
      this.font = font;
      this.sink = sink;
   }

   /** Starts a new layout inside {@code bounds} (the frame's usable area). */
   public void reset(Rect bounds) {
      this.bounds = bounds;
      this.painters.clear();
      this.claims.clear();
      this.hovers.clear();
   }

   Rect bounds() {
      return this.bounds;
   }

   @SuppressWarnings("unchecked")
   public <T extends AbstractWidget> T add(T widget) {
      return (T)this.sink.apply(widget);
   }

   public RpButton button(Rect area, String label, Item icon, RpButton.Style style, Runnable action) {
      return this.add(new RpButton(this.font, area, Component.literal(label), icon, style, action));
   }

   public RpButton button(Rect area, String label, Runnable action) {
      return this.button(area, label, null, RpButton.Style.NORMAL, action);
   }

   public void paint(Consumer<GuiGraphicsExtractor> painter) {
      this.painters.add(painter);
   }

   /** Reserves an area for something drawn by hand, so the audit can check it. */
   public void claim(Rect area, String what) {
      if (!area.empty()) {
         this.claims.add(new Claim(area, what));
      }
   }

   static String ellipsize(Font font, String text, int width) {
      if (font.width(text) <= width) {
         return text;
      }
      int room = width - font.width(ELLIPSIS);
      return room <= 0 ? "" : font.plainSubstrByWidth(text, room) + ELLIPSIS;
   }

   int width(String text) {
      return this.font.width(text);
   }

   public void text(Rect area, String value, int color) {
      this.text(area, () -> value, color, Align.LEFT);
   }

   public void text(Rect area, String value, int color, Align align) {
      this.text(area, () -> value, color, align);
   }

   /**
    * One line, vertically centred in {@code area}. Text that does not fit is shortened with an ellipsis and the
    * whole text becomes a tooltip of that line.
    */
   public void text(Rect area, Supplier<String> value, int color, Align align) {
      this.text(area, value, () -> color, align);
   }

   public void text(Rect area, Supplier<String> value, IntSupplier color, Align align) {
      // Glyphs are 7 pixels plus a descender row, so in taller areas one pixel lower looks centred.
      Rect line = area.h() >= LINE + 2 ? area.middle(LINE + 1) : area.middle(LINE);
      if (line.empty() || line.h() < LINE) {
         return;
      }
      int top = line.bottom() - LINE;
      this.claim(line, "text");
      this.paint(context -> {
         String full = value.get();
         if (full == null || full.isEmpty()) {
            return;
         }
         String shown = ellipsize(this.font, full, line.w());
         int width = this.font.width(shown);
         int x = switch (align) {
            case LEFT -> line.x();
            case CENTER -> line.x() + (line.w() - width) / 2;
            case RIGHT -> line.right() - width;
         };
         context.text(this.font, shown, x, top, color.getAsInt(), false);
         if (!shown.equals(full)) {
            this.frameHovers.add(new Hover(line, () -> this.font.split(Component.literal(full), WRAP)));
         }
      });
   }

   /** Word-wrapped text from the top of {@code area}; lines that do not fit are replaced by an ellipsis and a tooltip. */
   public void wrap(Rect area, String value, int color) {
      this.wrap(area, Component.literal(value), color);
   }

   public void wrap(Rect area, Component value, int color) {
      int lines = (area.h() + STEP - LINE) / STEP;
      if (lines <= 0 || area.w() <= 0) {
         return;
      }
      List<FormattedCharSequence> split = this.font.split(value, area.w());
      int shown = Math.min(lines, split.size());
      if (shown == 0) {
         return;
      }
      this.claim(new Rect(area.x(), area.y(), area.w(), (shown - 1) * STEP + LINE), "text");
      boolean cut = split.size() > lines;
      String last = cut ? ellipsize(this.font, flatten(split.get(shown - 1)) + " " + ELLIPSIS, area.w()) : null;
      this.paint(context -> {
         for (int i = 0; i < shown; i++) {
            int y = area.y() + i * STEP;
            if (cut && i == shown - 1) {
               context.text(this.font, last, area.x(), y, color, false);
            } else {
               context.text(this.font, split.get(i), area.x(), y, color, false);
            }
         }
      });
      if (cut) {
         this.hover(area, () -> this.font.split(value, WRAP));
      }
   }

   /** A bounded live paragraph, used by the skill inspector as hover/focus changes. */
   public void wrapDynamic(Rect area, Supplier<String> value, int color) {
      int lines = (area.h() + STEP - LINE) / STEP;
      if (lines <= 0 || area.w() <= 0) {
         return;
      }
      this.claim(new Rect(area.x(), area.y(), area.w(), (lines - 1) * STEP + LINE), "live text");
      this.paint(context -> {
         String full = value.get();
         List<FormattedCharSequence> split = this.font.split(Component.literal(full), area.w());
         for (int i = 0; i < Math.min(lines, split.size()); i++) {
            if (i == lines - 1 && split.size() > lines) {
               String last = ellipsize(this.font, flatten(split.get(i)) + " " + ELLIPSIS, area.w());
               context.text(this.font, last, area.x(), area.y() + i * STEP, color, false);
            } else {
               context.text(this.font, split.get(i), area.x(), area.y() + i * STEP, color, false);
            }
         }
      });
      this.hover(area, () -> this.font.split(Component.literal(value.get()), WRAP));
   }

   /** Larger numbers without shrinking any surrounding native text. */
   public void number(Rect area, Supplier<String> value, int color) {
      if (area.h() < 18 || area.w() < 12) {
         this.text(area, value, color, Align.LEFT);
         return;
      }
      this.claim(area, "number");
      this.paint(context -> {
         String full = value.get();
         float scale = this.font.width(full) * 2 <= area.w() ? 2.0F : 1.0F;
         context.pose().pushMatrix();
         context.pose().translate(area.x(), area.y() + (area.h() - LINE * scale) / 2.0F);
         context.pose().scale(scale, scale);
         context.text(this.font, ellipsize(this.font, full, (int)(area.w() / scale)), 0, 0, color, false);
         context.pose().popMatrix();
      });
   }

   /** How many pixels {@code value} needs when wrapped at {@code width}. */
   public int wrappedHeight(String value, int width) {
      int lines = width <= 0 ? 1 : Math.max(1, this.font.split(Component.literal(value), width).size());
      return (lines - 1) * STEP + LINE;
   }

   /** Several single lines from the top of {@code area}; lines that do not fit are listed in a tooltip. */
   public void lines(Rect area, List<Line> lines) {
      int fit = Math.min(lines.size(), (area.h() + STEP - LINE) / STEP);
      Cut cut = new Cut(area);
      for (int i = 0; i < fit; i++) {
         Line line = lines.get(i);
         this.text(cut.top(LINE, STEP - LINE), line.text(), line.color());
      }
      if (fit < lines.size()) {
         this.hover(area, () -> {
            List<FormattedCharSequence> out = new ArrayList<>();
            lines.forEach(line -> out.addAll(this.font.split(Component.literal(line.text()), WRAP)));
            return out;
         });
      }
   }

   public void icon(Rect area, Item item) {
      Rect box = area.center(16, 16);
      if (box.w() < 16 || box.h() < 16) {
         return;
      }
      this.claim(box, "icon");
      this.paint(context -> RpTheme.icon(context, item, box.x(), box.y()));
   }

   /** A tooltip for an area drawn by hand. */
   public void hover(Rect area, Supplier<List<FormattedCharSequence>> lines) {
      this.hovers.add(new Hover(area, lines));
   }

   public void draw(GuiGraphicsExtractor context) {
      this.frameHovers.clear();
      for (Consumer<GuiGraphicsExtractor> painter : this.painters) {
         painter.accept(context);
      }
   }

   /** Call after the widgets were drawn, so hand-drawn tooltips appear above them. */
   public void tooltips(GuiGraphicsExtractor context, int mouseX, int mouseY) {
      for (List<Hover> list : List.of(this.frameHovers, this.hovers)) {
         for (int i = list.size() - 1; i >= 0; i--) {
            Hover hover = list.get(i);
            if (hover.area().contains(mouseX, mouseY)) {
               List<FormattedCharSequence> lines = hover.lines().get();
               if (lines != null && !lines.isEmpty()) {
                  context.setTooltipForNextFrame(this.font, lines, mouseX, mouseY);
               }
               return;
            }
         }
      }
   }

   /**
    * Layout problems of the current page: claims or visible widgets that overlap each other, or that leave the
    * frame. Empty when the layout is clean.
    */
   public List<String> audit(List<? extends GuiEventListener> children) {
      List<Claim> all = new ArrayList<>(this.claims);
      for (GuiEventListener child : children) {
         if (child instanceof AbstractWidget widget && widget.visible) {
            String name = widget instanceof EditBox ? "field" : "widget";
            all.add(new Claim(new Rect(widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight()), name + " '" + widget.getMessage().getString() + "'"));
         }
      }
      List<String> issues = new ArrayList<>();
      for (int i = 0; i < all.size(); i++) {
         Claim a = all.get(i);
         if (this.bounds != null && !a.area().inside(this.bounds)) {
            issues.add(a.what() + " " + a.area() + " leaves the frame " + this.bounds);
         }
         for (int j = i + 1; j < all.size(); j++) {
            Claim b = all.get(j);
            if (a.area().overlaps(b.area())) {
               issues.add(a.what() + " " + a.area() + " overlaps " + b.what() + " " + b.area());
            }
         }
      }
      return issues;
   }

   private static String flatten(FormattedCharSequence sequence) {
      StringBuilder out = new StringBuilder();
      sequence.accept((index, style, codePoint) -> {
         out.appendCodePoint(codePoint);
         return true;
      });
      return out.toString();
   }

   public enum Align {
      LEFT,
      CENTER,
      RIGHT
   }

   public record Line(String text, int color) {
   }

   private record Claim(Rect area, String what) {
   }

   private record Hover(Rect area, Supplier<List<FormattedCharSequence>> lines) {
   }
}
