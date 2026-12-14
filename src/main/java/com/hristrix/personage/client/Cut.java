package com.hristrix.personage.client;

/**
 * Cuts slices off the edges of a rectangle. Every slice is taken from the space that is still free, so the
 * slices of one Cut never overlap; when space runs out a slice simply becomes smaller (down to empty).
 */
final class Cut {
   private int x;
   private int y;
   private int w;
   private int h;

   Cut(Rect area) {
      this.x = area.x();
      this.y = area.y();
      this.w = area.w();
      this.h = area.h();
   }

   Rect top(int height, int gap) {
      int used = Math.clamp(height, 0, this.h);
      Rect slice = new Rect(this.x, this.y, this.w, used);
      int taken = Math.min(this.h, used + gap);
      this.y += taken;
      this.h -= taken;
      return slice;
   }

   Rect bottom(int height, int gap) {
      int used = Math.clamp(height, 0, this.h);
      Rect slice = new Rect(this.x, this.y + this.h - used, this.w, used);
      this.h -= Math.min(this.h, used + gap);
      return slice;
   }

   Rect left(int width, int gap) {
      int used = Math.clamp(width, 0, this.w);
      Rect slice = new Rect(this.x, this.y, used, this.h);
      int taken = Math.min(this.w, used + gap);
      this.x += taken;
      this.w -= taken;
      return slice;
   }

   Rect right(int width, int gap) {
      int used = Math.clamp(width, 0, this.w);
      Rect slice = new Rect(this.x + this.w - used, this.y, used, this.h);
      this.w -= Math.min(this.w, used + gap);
      return slice;
   }

   /** Everything that is still free. */
   Rect rest() {
      return new Rect(this.x, this.y, this.w, this.h);
   }

   int width() {
      return this.w;
   }

   int height() {
      return this.h;
   }
}
