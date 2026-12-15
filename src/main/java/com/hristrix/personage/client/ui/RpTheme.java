package com.hristrix.personage.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The PersonAGE palette and the drawing primitives shared by every screen. */
public final class RpTheme {
   // Text
   public static final int PAPER = 0xFFEFE6D2;
   public static final int MUTED = 0xFFB4AD9C;
   public static final int SOFT = 0xFFC7BEAB;
   public static final int GOLD = 0xFFE4BD76;
   public static final int GREEN = 0xFF99C6AD;
   public static final int RED = 0xFFE5A292;
   public static final int INK = 0xFF493127;
   // Frame
   static final int SHADOW = 0x90000000;
   public static final int DIM = 0x950D100C;
   static final int FRAME_OUTER = 0xFF171816;
   static final int FRAME_EDGE = 0xFFB08558;
   static final int FRAME_FILL = 0xFF24231F;
   static final int HEADER_FILL = 0xFF302E25;
   static final int STITCH_TOP = 0xFF9D8053;
   static final int STITCH_BOTTOM = 0xFF705B3F;
   static final int CORNER = 0xFF57432C;
   public static final int DIVIDER = 0xFF575044;
   // Cards and controls
   static final int CARD_EDGE = 0xFF575044;
   public static final int CARD_FILL = 0xFF2D2B24;
   static final int CARD_EDGE_ACTIVE = 0xFF9A794B;
   static final int CARD_FILL_ACTIVE = 0xFF433A29;
   static final int BAR_FILL = 0xFF292A22;
   static final int BAR_LINE = 0xFF796044;
   public static final int COPPER = 0xFFB08558;
   public static final int METER_BACK = 0xFF121511;
   public static final int METER_FILL = 0xFF698C84;
   static final int RECESS = 0xFF1D201B;
   static final int RECESS_EDGE = 0xFF4D493C;
   static final int NAV_FILL = 0xFF20221D;
   static final int BUTTON_FILL = 0xFF333128;
   static final int BUTTON_HOVER = 0xFF413A2B;
   static final int BUTTON_EDGE = 0xFF73604A;
   static final int DISABLED_FILL = 0xFF262620;
   static final int DISABLED_EDGE = 0xFF49463E;
   static final int DISABLED_TEXT = 0xFF9F998C;
   static final int DANGER_FILL = 0xFF382B26;
   static final int DANGER_EDGE = 0xFF805A4C;

   private RpTheme() {
   }

   /** Translated text in the player's game language. */
   public static String t(String key, Object... args) {
      return Component.translatable(key, args).getString();
   }

   /** The dossier frame. {@code headerBottom} is where the darker title band ends (0 for none). */
   public static void frame(GuiGraphicsExtractor context, Rect frame, int headerBottom) {
      int x = frame.x();
      int y = frame.y();
      int w = frame.w();
      int h = frame.h();
      context.fill(x - 3, y - 3, x + w + 3, y + h + 4, SHADOW);
      context.fill(x, y, x + w, y + h, FRAME_OUTER);
      context.fill(x + 1, y + 1, x + w - 1, y + h - 1, CORNER);
      context.outline(x + 2, y + 2, w - 4, h - 4, FRAME_EDGE);
      context.fill(x + 3, y + 3, x + w - 3, y + h - 3, FRAME_OUTER);
      context.fill(x + 5, y + 5, x + w - 5, y + h - 5, FRAME_FILL);
      context.fill(x + 6, y + 3, x + w - 6, y + 4, GOLD);
      if (headerBottom > y + 6) {
         context.fill(x + 6, y + 6, x + w - 6, headerBottom, HEADER_FILL);
         context.fill(x + 6, headerBottom, x + w - 6, headerBottom + 1, BAR_LINE);
      }

      for (int i = 12; i < w - 12; i += 5) {
         context.fill(x + i, y + 5, x + i + 1, y + 6, STITCH_TOP);
         context.fill(x + i, y + h - 6, x + i + 1, y + h - 5, STITCH_BOTTOM);
      }

      for (int dx : new int[]{1, w - 8}) {
         for (int dy : new int[]{1, h - 8}) {
            context.fill(x + dx, y + dy, x + dx + 7, y + dy + 7, GOLD);
            context.fill(x + dx + 1, y + dy + 1, x + dx + 6, y + dy + 6, CORNER);
            context.outline(x + dx + 2, y + dy + 2, 3, 3, COPPER);
            context.fill(x + dx + 3, y + dy + 3, x + dx + 4, y + dy + 4, PAPER);
         }
      }
   }

   public static void card(GuiGraphicsExtractor context, Rect r, boolean active) {
      context.fill(r.x(), r.y(), r.right(), r.bottom(), active ? CARD_EDGE_ACTIVE : CARD_EDGE);
      context.fill(r.x() + 1, r.y() + 1, r.right() - 1, r.bottom() - 1, active ? CARD_FILL_ACTIVE : CARD_FILL);
   }

   /** Recessed canvas, with quiet registration marks away from the node labels. */
   public static void canvas(GuiGraphicsExtractor context, Rect r) {
      context.fill(r.x(), r.y(), r.right(), r.bottom(), RECESS_EDGE);
      context.fill(r.x() + 1, r.y() + 1, r.right() - 1, r.bottom() - 1, RECESS);
      for (int x = r.x() + 8; x < r.right() - 4; x += 16) {
         for (int y = r.y() + 8; y < r.bottom() - 4; y += 16) {
            context.fill(x, y, x + 1, y + 1, 0xFF303429);
         }
      }
   }

   public static void navigation(GuiGraphicsExtractor context, Rect r) {
      context.fill(r.x(), r.y(), r.right(), r.bottom(), NAV_FILL);
      context.fill(r.right() - 1, r.y(), r.right(), r.bottom(), BAR_LINE);
   }

   public static void crest(GuiGraphicsExtractor context, Rect r) {
      context.fill(r.x(), r.y(), r.right(), r.bottom() - 3, COPPER);
      context.fill(r.x() + 1, r.y() + 1, r.right() - 1, r.bottom() - 3, RECESS);
      context.fill(r.x() + 3, r.bottom() - 3, r.right() - 3, r.bottom() - 1, COPPER);
      context.fill(r.x() + r.w() / 2 - 2, r.bottom() - 1, r.x() + r.w() / 2 + 2, r.bottom(), COPPER);
   }

   /** A card with a coloured strip on its left edge. */
   public static void tintedCard(GuiGraphicsExtractor context, Rect r, int tint) {
      card(context, r, false);
      context.fill(r.x() + 1, r.y() + 1, r.x() + 3, r.bottom() - 1, tint);
   }

   /** A title band: darker fill with a copper line underneath. */
   public static void bar(GuiGraphicsExtractor context, Rect r) {
      context.fill(r.x(), r.y(), r.right(), r.bottom(), BAR_FILL);
      context.fill(r.x(), r.bottom() - 1, r.right(), r.bottom(), BAR_LINE);
   }

   public static void meter(GuiGraphicsExtractor context, Rect r, double fraction) {
      context.fill(r.x(), r.y(), r.right(), r.bottom(), METER_BACK);
      int length = (int)(Math.clamp(fraction, 0.0, 1.0) * (r.w() - 2));
      if (length > 0 && r.h() > 2) {
         context.fill(r.x() + 1, r.y() + 1, r.x() + 1 + length, r.bottom() - 1, METER_FILL);
         context.fill(r.x() + 1, r.y() + 1, r.x() + 1 + length, r.y() + 2, GREEN);
      }
   }

   public static void icon(GuiGraphicsExtractor context, Item item, int x, int y) {
      context.item(new ItemStack(item), x, y);
   }
}
