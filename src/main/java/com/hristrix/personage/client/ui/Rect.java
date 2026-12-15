package com.hristrix.personage.client.ui;

/**
 * A rectangle in GUI pixels. Screens lay out their content by slicing rectangles (see {@link Cut}), never by
 * absolute offsets, so two siblings cut from the same area cannot overlap whatever the window size.
 */
public record Rect(int x, int y, int w, int h) {
   public Rect {
      w = Math.max(0, w);
      h = Math.max(0, h);
   }

   public static Rect centered(int screenWidth, int screenHeight, int width, int height) {
      int w = Math.min(width, screenWidth);
      int h = Math.min(height, screenHeight);
      return new Rect((screenWidth - w) / 2, (screenHeight - h) / 2, w, h);
   }

   public int right() {
      return this.x + this.w;
   }

   public int bottom() {
      return this.y + this.h;
   }

   boolean empty() {
      return this.w <= 0 || this.h <= 0;
   }

   public Rect inset(int d) {
      return this.inset(d, d);
   }

   public Rect inset(int dx, int dy) {
      return new Rect(this.x + dx, this.y + dy, this.w - 2 * dx, this.h - 2 * dy);
   }

   public Rect top(int height) {
      return new Rect(this.x, this.y, this.w, Math.min(this.h, height));
   }

   public Rect bottom(int height) {
      int used = Math.min(this.h, height);
      return new Rect(this.x, this.bottom() - used, this.w, used);
   }

   public Rect left(int width) {
      return new Rect(this.x, this.y, Math.min(this.w, width), this.h);
   }

   public Rect right(int width) {
      int used = Math.min(this.w, width);
      return new Rect(this.right() - used, this.y, used, this.h);
   }

   /** A strip of the given height, centred vertically. */
   public Rect middle(int height) {
      int used = Math.min(this.h, height);
      return new Rect(this.x, this.y + (this.h - used) / 2, this.w, used);
   }

   /** A box of the given size, centred in this one. */
   public Rect center(int width, int height) {
      int w = Math.min(this.w, width);
      int h = Math.min(this.h, height);
      return new Rect(this.x + (this.w - w) / 2, this.y + (this.h - h) / 2, w, h);
   }

   /** {@code count} equal columns separated by {@code gap}; the remainder goes to the first columns. */
   public Rect[] columns(int count, int gap) {
      Rect[] out = new Rect[count];
      int free = Math.max(0, this.w - gap * (count - 1));
      int left = this.x;
      for (int i = 0; i < count; i++) {
         int width = free / count + (i < free % count ? 1 : 0);
         out[i] = new Rect(left, this.y, width, this.h);
         left += width + gap;
      }
      return out;
   }

   /** {@code count} equal rows separated by {@code gap}; the remainder goes to the first rows. */
   public Rect[] rows(int count, int gap) {
      Rect[] out = new Rect[count];
      int free = Math.max(0, this.h - gap * (count - 1));
      int top = this.y;
      for (int i = 0; i < count; i++) {
         int height = free / count + (i < free % count ? 1 : 0);
         out[i] = new Rect(this.x, top, this.w, height);
         top += height + gap;
      }
      return out;
   }

   boolean contains(double px, double py) {
      return px >= this.x && px < this.right() && py >= this.y && py < this.bottom();
   }

   /** True when the two share at least one pixel; touching edges do not count. */
   boolean overlaps(Rect other) {
      return !this.empty() && !other.empty()
         && this.x < other.right() && other.x < this.right() && this.y < other.bottom() && other.y < this.bottom();
   }

   boolean inside(Rect outer) {
      return this.x >= outer.x && this.y >= outer.y && this.right() <= outer.right() && this.bottom() <= outer.bottom();
   }
}
