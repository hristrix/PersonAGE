package com.hristrix.personage;

import java.util.Arrays;

public enum Profession {
   WARRIOR(Profession.Stat.STR, Profession.Stat.VIT),
   SMITH(Profession.Stat.VIT, Profession.Stat.STR),
   MINER(Profession.Stat.VIT, Profession.Stat.WIT),
   FARMER(Profession.Stat.VIT, Profession.Stat.WIT),
   ENCHANTER(Profession.Stat.WIT, Profession.Stat.VIT),
   ALCHEMIST(Profession.Stat.WIT, Profession.Stat.VIT),
   CARTOGRAPHER(Profession.Stat.AGI, Profession.Stat.WIT),
   MERCHANT(Profession.Stat.WIT, Profession.Stat.AGI),
   NOBLE(Profession.Stat.WIT, Profession.Stat.VIT),
   BARD(Profession.Stat.WIT, Profession.Stat.AGI);

   private final int[] base = new int[Profession.Stat.values().length];

   private Profession(Profession.Stat main, Profession.Stat supporting) {
      Arrays.fill(this.base, 3);
      this.base[main.ordinal()] = 11;
      this.base[supporting.ordinal()] = 5;
   }

   /** Translatable class name; the save file and the network use the enum name. */
   public RpText text() {
      return RpText.tr("personage.profession." + this.name().toLowerCase(java.util.Locale.ROOT));
   }

   /** The class name in the current language (the player's language on a client). */
   public String displayName() {
      return this.text().get();
   }

   public static Profession byName(String name) {
      for (Profession profession : values()) {
         if (profession.name().equals(name)) {
            return profession;
         }
      }

      return null;
   }

   public int base(Profession.Stat stat) {
      return this.base(stat, false);
   }

   public int base(Profession.Stat stat, boolean ranged) {
      if (this == WARRIOR && ranged) {
         if (stat == Profession.Stat.STR) {
            return 3;
         }

         if (stat == Profession.Stat.AGI) {
            return 11;
         }
      }

      return this.base[stat.ordinal()];
   }

   public boolean acceptsSecondary(Profession other) {
      return other != null && other != this && other != NOBLE && other != BARD;
   }

   public static enum Stat {
      STR,
      AGI,
      VIT,
      WIT;

      public boolean main() {
         return true;
      }
   }
}
