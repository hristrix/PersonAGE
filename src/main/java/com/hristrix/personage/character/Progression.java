package com.hristrix.personage.character;

public final class Progression {
   public static final int MAX_LEVEL = 50;
   public static final int MAX_STAT = 61;
   private static final int[] TOTAL = new int[51];

   private Progression() {
   }

   public static int threshold(int level) {
      return TOTAL[Math.clamp((long)level, 1, 50)];
   }

   public static int level(int xp) {
      int result = 1;

      while (result < 50 && xp >= TOTAL[result + 1]) {
         result++;
      }

      return result;
   }

   static {
      for (int level = 1; level < 50; level++) {
         double cost = level < 20 ? 160.0 * Math.pow(1.18, level - 1) : 160.0 * Math.pow(1.18, 19.0) * Math.pow(1.11, level - 20);
         TOTAL[level + 1] = TOTAL[level] + (int)(10L * Math.round(cost / 10.0));
      }
   }
}
