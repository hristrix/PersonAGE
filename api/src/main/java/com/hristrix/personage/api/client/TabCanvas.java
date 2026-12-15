package com.hristrix.personage.api.client;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;

/**
 * The content area of a {@link MenuTab}, with PersonAGE-styled controls. All positions are relative to the area's top
 * left corner. The area can be as small as about 280 by 160 pixels.
 */
public interface TabCanvas {
   int width();

   int height();

   Font font();

   /** One line, read again every frame; text that does not fit is shortened and shown in full on hover. */
   void text(int x, int y, int width, Supplier<Component> text, Tone tone);

   default void text(int x, int y, int width, Component text, Tone tone) {
      this.text(x, y, width, () -> text, tone);
   }

   /** Text wrapped over as many lines as fit in {@code height}. */
   void paragraph(int x, int y, int width, int height, Component text, Tone tone);

   Button button(int x, int y, int width, int height, Component label, Runnable action);

   void icon(int x, int y, Item item);

   /** A framed panel to group controls. */
   void card(int x, int y, int width, int height);

   /** Adds your own widget, moved from area coordinates to screen coordinates. */
   <T extends AbstractWidget> T add(T widget);

   /** Custom drawing below the widgets, in screen coordinates; see {@link #screenX} and {@link #screenY}. */
   void paint(Consumer<GuiGraphicsExtractor> painter);

   int screenX(int x);

   int screenY(int y);

   /** Lays the tab out again, for example after its data changed. */
   void rebuild();

   /** Text colours of the RP menu. */
   enum Tone {
      NORMAL,
      MUTED,
      HEADING,
      GOOD,
      BAD
   }
}
