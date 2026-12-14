package com.hristrix.personage.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.minecraft.network.chat.TextColor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

final class CityColorWheel extends Button {
   static final TextColor[] COLORS = new TextColor[]{
      TextColor.RED,
      TextColor.DARK_RED,
      TextColor.GOLD,
      TextColor.YELLOW,
      TextColor.GREEN,
      TextColor.DARK_GREEN,
      TextColor.AQUA,
      TextColor.DARK_AQUA,
      TextColor.BLUE,
      TextColor.DARK_BLUE,
      TextColor.LIGHT_PURPLE,
      TextColor.DARK_PURPLE,
      TextColor.WHITE,
      TextColor.GRAY,
      TextColor.DARK_GRAY,
      TextColor.BLACK
   };
   /** Wire names of the wheel colours, in wheel order; also the translation key suffixes. */
   static final String[] IDS = new String[]{
      "red", "dark_red", "gold", "yellow", "green", "dark_green", "aqua", "dark_aqua",
      "blue", "dark_blue", "light_purple", "dark_purple", "white", "gray", "dark_gray", "black"
   };

   static String name(int index) {
      return RpTheme.t("personage.color." + IDS[index]);
   }
   private final IntConsumer pick;
   private final List<CityColorWheel.Run> segments = new ArrayList<>();
   private final int size;
   private int selected;

   CityColorWheel(int x, int y, int size, int selected, IntConsumer select) {
      super(x, y, size, size, Component.translatable("personage.city.color"), b -> {}, Supplier::get);
      this.size = size;
      this.selected = selected;
      this.pick = select;

      for (int row = 0; row < size; row++) {
         int from = 0;
         int last = -1;

         for (int col = 0; col <= size; col++) {
            int next = col == size ? -1 : this.sector(col + 0.5, row + 0.5);
            if (next != last) {
               if (last >= 0) {
                  this.segments.add(new CityColorWheel.Run(from, row, col, last));
               }

               from = col;
               last = next;
            }
         }
      }

      this.describe();
   }

   static int index(String color) {
      for (int i = 0; i < COLORS.length; i++) {
         if (COLORS[i].serialize().equals(color)) {
            return i;
         }
      }

      return 2;
   }

   static int rgb(int color) {
      return 0xFF000000 | COLORS[color].getValue();
   }

   private int sector(double x, double y) {
      double dx = x - this.size * 0.5;
      double dy = y - this.size * 0.5;
      double distance = Math.hypot(dx, dy);
      if (!(distance > this.size * 0.49) && !(distance < this.size * 0.25)) {
         double angle = Math.atan2(dx, -dy);
         return (int)Math.floor((angle + (Math.PI * 2) + (Math.PI / 16)) * 8.0 / Math.PI) % 16;
      } else {
         return -1;
      }
   }

   private void describe() {
      this.setMessage(Component.translatable("personage.city.color_wheel", name(this.selected)));
   }

   private void select(int value) {
      this.selected = value;
      this.describe();
      this.pick.accept(value);
   }

   public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
      int value = this.sector(click.x() - this.getX(), click.y() - this.getY());
      if (click.button() == 0 && value >= 0) {
         this.select(value);
         return true;
      } else {
         return false;
      }
   }

   public boolean keyPressed(KeyEvent input) {
      if (input.key() != 263 && input.key() != 262) {
         return super.keyPressed(input);
      } else {
         this.select(Math.floorMod(this.selected + (input.key() == 263 ? -1 : 1), COLORS.length));
         return true;
      }
   }

   protected void extractContents(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
      int x = this.getX();
      int y = this.getY();
      int hover = this.sector(mouseX - x, mouseY - y);

      for (CityColorWheel.Run run : this.segments) {
         context.fill(x + run.x, y + run.y, x + run.end, y + run.y + 1, rgb(run.sector));
      }

      int middle = this.size / 2;
      int tile = Math.max(12, this.size / 5);
      context.fill(x + middle - tile / 2 - 2, y + middle - tile / 2 - 2, x + middle + tile / 2 + 2, y + middle + tile / 2 + 2, -2312319);
      context.fill(x + middle - tile / 2, y + middle - tile / 2, x + middle + tile / 2, y + middle + tile / 2, rgb(this.selected));

      for (int i = 0; i < 16; i++) {
         double angle = i * Math.PI / 8.0;
         int px = x + middle + (int)Math.round(Math.sin(angle) * this.size * 0.38);
         int py = y + middle - (int)Math.round(Math.cos(angle) * this.size * 0.38);
         if (i == hover || i == this.selected) {
            context.fill(px - 3, py - 3, px + 4, py + 4, -14148839);
            context.outline(px - 2, py - 2, 5, 5, -924999);
            if (i == this.selected) {
               context.fill(px, py, px + 1, py + 1, -12681);
            }
         }
      }

      if (this.isFocused()) {
         context.outline(x - 2, y - 2, this.size + 4, this.size + 4, -6130870);
      }
   }

   private record Run(int x, int y, int end, int sector) {
   }
}
