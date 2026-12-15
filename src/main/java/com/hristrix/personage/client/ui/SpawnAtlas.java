package com.hristrix.personage.client.ui;

import com.hristrix.personage.character.SpawnZone;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class SpawnAtlas {
   private static final int PAPER = -8029;
   private static final int INK = -11783384;
   private static final int COPPER = -3440560;
   private static final int TEAL = -9380665;
   private static final int GOLD = -12681;
   private static final int MARKER = 12;
   private final Identifier texture = Identifier.fromNamespaceAndPath(
      "personage", "textures/gui/atlas_" + ThreadLocalRandom.current().nextInt(1, 4) + ".png"
   );
   private int x;
   private int y;
   private int w;
   private int h;

   public void layout(int x, int y, int width, int height) {
      this.x = x;
      this.y = y;
      this.w = width;
      this.h = height;
   }

   public Button marker(SpawnZone zone, boolean selected, Runnable choose) {
      BlockPos offset = zone.center(BlockPos.ZERO);
      int px = this.x + this.w / 2 + (int)Math.round(offset.getX() * (this.w / 2.0 - 11.0) / 5000.0);
      int py = this.y + this.h / 2 + (int)Math.round(offset.getZ() * (this.h / 2.0 - 9.0) / 5000.0);
      if (zone == SpawnZone.CENTER_II && px < this.x + this.w / 2 + 12 + 2) {
         // On small maps the second centre would cover the first; move it beside the first on the same row,
         // which stays clear of the south-east marker too.
         px = this.x + this.w / 2 + 12 + 2;
         py = this.y + this.h / 2;
      }

      final boolean outer = zone.name().endsWith("_II");
      var marker = new Button(px - 6, py - 6, 12, 12, Component.literal(zone.label()), b -> choose.run(), Supplier::get) {
         protected void extractContents(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
            int left = this.getX();
            int top = this.getY();
            int tone = selected ? -12681 : (outer ? -3440560 : -9380665);
            context.fill(left + 1, top + 2, left + 11, top + 11, -1727261158);
            context.fill(left + 2, top, left + 10, top + 10, -11783384);
            context.fill(left, top + 2, left + 12, top + 8, -11783384);
            context.fill(left + 3, top + 1, left + 9, top + 9, tone);
            context.fill(left + 1, top + 3, left + 11, top + 7, tone);
            if (outer) {
               context.fill(left + 4, top + 3, left + 8, top + 7, -11783384);
            } else {
               context.fill(left + 5, top + 4, left + 7, top + 6, -14268612);
            }

            if (selected || this.isHoveredOrFocused()) {
               context.outline(left - 2, top - 2, 16, 14, -8029);
               if (selected) {
                  context.fill(left + 4, top + 10, left + 8, top + 12, -12681);
               }
            }
         }
      };
      marker.setTooltip(Tooltip.create(Component.translatable(outer ? "personage.zone.outer" : "personage.zone.inner", zone.label())));
      return marker;
   }

   public void draw(GuiGraphicsExtractor context, Font text) {
      context.fill(this.x - 3, this.y - 3, this.x + this.w + 3, this.y + this.h + 3, -11783384);
      context.fill(this.x - 2, this.y - 2, this.x + this.w + 2, this.y + this.h + 2, -3440560);
      context.blit(RenderPipelines.GUI_TEXTURED, this.texture, this.x, this.y, 0.0F, 0.0F, this.w, this.h, 416, 224, 416, 224);
      int cx = this.x + 13;
      int cy = this.y + 17;
      context.fill(cx, cy - 5, cx + 1, cy + 6, -8029);
      context.fill(cx - 4, cy, cx + 5, cy + 1, -8029);
      context.fill(cx - 1, cy - 3, cx + 2, cy - 1, -8029);
      String north = RpTheme.t("personage.direction.n");
      context.text(text, north, cx - text.width(north) / 2, cy - 14, PAPER);
   }
}
