package com.hristrix.personage.client.ui;

import com.hristrix.personage.api.client.TabCanvas;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/** Lets add-on tabs draw with the same {@link Ui} as the built-in ones. */
public final class UiCanvas implements TabCanvas {
   private final Ui ui;
   private final Rect area;
   private final Runnable rebuild;

   public UiCanvas(Ui ui, Rect area, Runnable rebuild) {
      this.ui = ui;
      this.area = area;
      this.rebuild = rebuild;
   }

   private Rect rect(int x, int y, int width, int height) {
      return new Rect(this.area.x() + x, this.area.y() + y, width, height);
   }

   private static int color(Tone tone) {
      return switch (tone) {
         case NORMAL -> RpTheme.PAPER;
         case MUTED -> RpTheme.MUTED;
         case HEADING -> RpTheme.GOLD;
         case GOOD -> RpTheme.GREEN;
         case BAD -> RpTheme.RED;
      };
   }

   @Override
   public int width() {
      return this.area.w();
   }

   @Override
   public int height() {
      return this.area.h();
   }

   @Override
   public Font font() {
      return this.ui.font;
   }

   @Override
   public void text(int x, int y, int width, Supplier<Component> text, Tone tone) {
      this.ui.text(this.rect(x, y, width, Ui.LINE), () -> text.get().getString(), color(tone), Ui.Align.LEFT);
   }

   @Override
   public void paragraph(int x, int y, int width, int height, Component text, Tone tone) {
      this.ui.wrap(this.rect(x, y, width, height), text, color(tone));
   }

   @Override
   public Button button(int x, int y, int width, int height, Component label, Runnable action) {
      return this.ui.button(this.rect(x, y, width, height), label.getString(), action);
   }

   @Override
   public void icon(int x, int y, Item item) {
      this.ui.icon(this.rect(x, y, 16, 16), item);
   }

   @Override
   public void card(int x, int y, int width, int height) {
      Rect card = this.rect(x, y, width, height);
      this.ui.paint(context -> RpTheme.card(context, card, false));
   }

   @Override
   public <T extends AbstractWidget> T add(T widget) {
      widget.setX(this.screenX(widget.getX()));
      widget.setY(this.screenY(widget.getY()));
      return this.ui.add(widget);
   }

   @Override
   public void paint(Consumer<GuiGraphicsExtractor> painter) {
      this.ui.paint(painter);
   }

   @Override
   public int screenX(int x) {
      return this.area.x() + x;
   }

   @Override
   public int screenY(int y) {
      return this.area.y() + y;
   }

   @Override
   public void rebuild() {
      this.rebuild.run();
   }
}
