package com.hristrix.personage.client.ui;

/** Places boxes left to right and starts a new row when the next one does not fit, like words in a line. */
public final class Flow {
   private final Cut cut;
   private final int rowHeight;
   private final int rowGap;
   private final int gap;
   private Rect row;
   private int x;

   public Flow(Cut cut, int rowHeight, int rowGap, int gap) {
      this.cut = cut;
      this.rowHeight = rowHeight;
      this.rowGap = rowGap;
      this.gap = gap;
   }

   public Rect next(int width) {
      if (this.row == null || this.x + width > this.row.right() && this.x > this.row.x()) {
         this.row = this.cut.top(this.rowHeight, this.rowGap);
         this.x = this.row.x();
      }
      Rect box = new Rect(this.x, this.row.y(), Math.min(width, this.row.right() - this.x), this.row.h());
      this.x += box.w() + this.gap;
      return box;
   }

   /** Room left in the current row (the whole width before the first box). */
   int room() {
      return this.row == null ? this.cut.width() : this.row.right() - this.x;
   }
}
