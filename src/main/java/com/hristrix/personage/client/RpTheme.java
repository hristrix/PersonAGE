package com.hristrix.personage.client;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The PersonAGE palette and the drawing primitives shared by every screen. */
final class RpTheme {
   // Text
   static final int PAPER = 0xFFF1E2B9;
   static final int MUTED = 0xFFBDB0A0;
   static final int SOFT = 0xFFCBB9AA;
   static final int GOLD = 0xFFFFCE77;
   static final int GREEN = 0xFF91D6AA;
   static final int RED = 0xFFFF9E88;
   static final int INK = 0xFF493127;
   // Frame
   static final int SHADOW = 0x90000000;
   static final int DIM = 0x850D0A08;
   static final int FRAME_OUTER = 0xFF634435;
   static final int FRAME_EDGE = 0xFFAD7950;
   static final int FRAME_FILL = 0xFF211B1B;
   static final int HEADER_FILL = 0xFF382920;
   static final int STITCH_TOP = 0xFFDBA66A;
   static final int STITCH_BOTTOM = 0xFF815838;
   static final int CORNER = 0xFF875226;
   static final int DIVIDER = 0xFF584039;
   // Cards and controls
   static final int CARD_EDGE = 0xFF584039;
   static final int CARD_FILL = 0xFF2E2422;
   static final int CARD_EDGE_ACTIVE = 0xFFBD9459;
   static final int CARD_FILL_ACTIVE = 0xFF3E3024;
   static final int BAR_FILL = 0xFF362720;
   static final int BAR_LINE = 0xFF825D44;
   static final int COPPER = 0xFFCB905E;
   static final int METER_BACK = 0xFF100C0C;
   static final int METER_FILL = 0xFF4C9062;

   private RpTheme() {
   }

   /** Translated text in the player's game language. */
   static String t(String key, Object... args) {
      return Component.translatable(key, args).getString();
   }

   /** The dossier frame. {@code headerBottom} is where the darker title band ends (0 for none). */
   static void frame(GuiGraphicsExtractor context, Rect frame, int headerBottom) {
      int x = frame.x();
      int y = frame.y();
      int w = frame.w();
      int h = frame.h();
      context.fill(x - 3, y - 3, x + w + 3, y + h + 4, SHADOW);
      context.fill(x, y, x + w, y + h, FRAME_OUTER);
      context.fill(x + 2, y + 2, x + w - 2, y + h - 2, FRAME_EDGE);
      context.fill(x + 4, y + 4, x + w - 4, y + h - 4, FRAME_FILL);
      if (headerBottom > y + 6) {
         context.fill(x + 6, y + 6, x + w - 6, headerBottom, HEADER_FILL);
         context.fill(x + 6, headerBottom, x + w - 6, headerBottom + 1, DIVIDER);
      }

      for (int i = 9; i < w - 10; i += 6) {
         context.fill(x + i, y + 4, x + i + 2, y + 6, STITCH_TOP);
         context.fill(x + i, y + h - 6, x + i + 2, y + h - 4, STITCH_BOTTOM);
      }

      for (int dx : new int[]{3, w - 8}) {
         for (int dy : new int[]{3, h - 8}) {
            context.fill(x + dx, y + dy, x + dx + 5, y + dy + 5, GOLD);
            context.fill(x + dx + 1, y + dy + 1, x + dx + 4, y + dy + 4, CORNER);
         }
      }
   }

   static void card(GuiGraphicsExtractor context, Rect r, boolean active) {
      context.fill(r.x(), r.y(), r.right(), r.bottom(), active ? CARD_EDGE_ACTIVE : CARD_EDGE);
      context.fill(r.x() + 1, r.y() + 1, r.right() - 1, r.bottom() - 1, active ? CARD_FILL_ACTIVE : CARD_FILL);
   }

   /** A card with a coloured strip on its left edge. */
   static void tintedCard(GuiGraphicsExtractor context, Rect r, int tint) {
      card(context, r, false);
      context.fill(r.x() + 1, r.y() + 1, r.x() + 3, r.bottom() - 1, tint);
   }

   /** A title band: darker fill with a copper line underneath. */
   static void bar(GuiGraphicsExtractor context, Rect r) {
      context.fill(r.x(), r.y(), r.right(), r.bottom(), BAR_FILL);
      context.fill(r.x(), r.bottom() - 1, r.right(), r.bottom(), BAR_LINE);
   }

   static void meter(GuiGraphicsExtractor context, Rect r, double fraction) {
      context.fill(r.x(), r.y(), r.right(), r.bottom(), METER_BACK);
      int length = (int)(Math.clamp(fraction, 0.0, 1.0) * (r.w() - 2));
      if (length > 0 && r.h() > 2) {
         context.fill(r.x() + 1, r.y() + 1, r.x() + 1 + length, r.bottom() - 1, METER_FILL);
         context.fill(r.x() + 1, r.y() + 1, r.x() + 1 + length, r.y() + 2, GREEN);
      }
   }

   static void icon(GuiGraphicsExtractor context, Item item, int x, int y) {
      context.item(new ItemStack(item), x, y);
   }
}
