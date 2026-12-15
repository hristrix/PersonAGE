package com.hristrix.personage.client.ui;

import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/**
 * The one button style of every PersonAGE screen. The label never leaves the button: it is shortened with an
 * ellipsis when it does not fit, and the full label (or the explicit hint) is shown as a tooltip.
 */
public final class RpButton extends Button {
   public enum Style {
      NORMAL,
      PRIMARY,
      DANGER,
      /** A tab or one choice of a segmented control; {@link #selected} marks the current one. */
      TAB
   }

   private static final int WRAP = 230;
   private final Font font;
   private final Style style;
   private final Item icon;
   private boolean selected;
   private Component hint;
   private boolean navigation;

   RpButton(Font font, Rect area, Component label, Item icon, Style style, Runnable action) {
      super(area.x(), area.y(), area.w(), area.h(), label, button -> action.run(), Supplier::get);
      this.font = font;
      this.style = style;
      this.icon = icon;
   }

   public RpButton selected(boolean value) {
      this.selected = value;
      return this;
   }

   boolean isSelected() {
      return this.selected;
   }

   public RpButton navigation() {
      this.navigation = true;
      return this;
   }

   /** Extra explanation shown on hover instead of the label. */
   public RpButton hint(Component value) {
      this.hint = value;
      return this;
   }

   Rect area() {
      return new Rect(this.getX(), this.getY(), this.getWidth(), this.getHeight());
   }

   /** Width a button needs to show {@code label} in full. */
   public static int fit(Font font, String label, boolean icon) {
      return font.width(label) + (icon ? 30 : 14);
   }

   @Override
   protected void extractContents(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
      int x = this.getX();
      int y = this.getY();
      int w = this.getWidth();
      int h = this.getHeight();
      boolean hot = this.active && this.isHoveredOrFocused();
      int edge;
      int fill;
      int text;
      if (!this.active && !this.selected) {
         edge = RpTheme.DISABLED_EDGE;
         fill = RpTheme.DISABLED_FILL;
         text = RpTheme.DISABLED_TEXT;
      } else if (this.selected) {
         edge = RpTheme.CARD_EDGE_ACTIVE;
         fill = hot ? RpTheme.BUTTON_HOVER : RpTheme.CARD_FILL_ACTIVE;
         text = RpTheme.GOLD;
      } else {
         switch (this.style) {
            case PRIMARY -> {
               edge = hot ? RpTheme.PAPER : RpTheme.GOLD;
               fill = hot ? 0xFFF0D199 : RpTheme.GOLD;
               text = RpTheme.FRAME_OUTER;
            }
            case DANGER -> {
               edge = hot ? RpTheme.RED : RpTheme.DANGER_EDGE;
               fill = hot ? 0xFF4B352C : RpTheme.DANGER_FILL;
               text = RpTheme.RED;
            }
            default -> {
               edge = hot ? RpTheme.GOLD : (this.navigation ? RpTheme.NAV_FILL : RpTheme.BUTTON_EDGE);
               fill = hot ? RpTheme.BUTTON_HOVER : (this.navigation ? RpTheme.NAV_FILL : RpTheme.BUTTON_FILL);
               text = hot ? RpTheme.GOLD : RpTheme.PAPER;
            }
         }
      }

      context.fill(x, y, x + w, y + h, edge);
      context.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
      if (this.isFocused()) {
         context.outline(x, y, w, h, RpTheme.PAPER);
      }
      if (this.selected && this.style == Style.TAB && h >= 12) {
         if (this.navigation) {
            context.fill(x + 1, y + 1, x + 3, y + h - 1, RpTheme.GOLD);
         } else {
            context.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, RpTheme.GOLD);
         }
      }

      boolean drawIcon = this.icon != null && h >= 16 && w >= 18;
      if (drawIcon) {
         RpTheme.icon(context, this.icon, x + (w < 36 ? (w - 16) / 2 : 3), y + (h - 16) / 2);
      }

      String label = this.getMessage().getString();
      int start = drawIcon ? 22 : 4;
      int room = w - start - 4;
      boolean cut = false;
      if (drawIcon && w < 36) {
         cut = !label.isEmpty();
      } else if (room > 0) {
         String shown = Ui.ellipsize(this.font, label, room);
         cut = !shown.equals(label);
         int width = this.font.width(shown);
         int tx = drawIcon ? x + start : x + (w - width) / 2;
         context.text(this.font, shown, tx, y + (h - 8) / 2, text, false);
      } else {
         cut = !label.isEmpty();
      }

      if (this.isHoveredOrFocused() && (this.hint != null || cut)) {
         context.setTooltipForNextFrame(this.font, this.font.split(this.hint != null ? this.hint : this.getMessage(), WRAP), mouseX, mouseY);
      }
   }
}
