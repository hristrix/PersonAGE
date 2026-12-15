package com.hristrix.personage.api.content;

import com.hristrix.personage.api.RpApi;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * A class players can choose on the character screen. Create one with {@link #builder}.
 *
 * <p>The id is stored in save files, so never change it after release.
 *
 * @param name translation key; {@code class.<namespace>.<path>} unless set
 * @param description translation key of the hint on the character screen, or {@code null}
 * @param icon item id
 * @param mainStat stat that starts at 11
 * @param supportingStat stat that starts at 5; the others start at 3
 * @param secondary whether the class can also be chosen as a second class
 */
public record CharacterClass(
   Identifier id, String name, String description, Identifier icon, RpApi.Stat mainStat, RpApi.Stat supportingStat, boolean secondary, SkillTree skills
) {
   public CharacterClass {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(name, "name");
      Objects.requireNonNull(icon, "icon");
      Objects.requireNonNull(skills, "skills");
      if (!main(mainStat) || !main(supportingStat) || mainStat == supportingStat) {
         throw new IllegalArgumentException("Class " + id + " needs two different stats out of STR, AGI, VIT and WIT");
      }
   }

   private static boolean main(RpApi.Stat stat) {
      return stat == RpApi.Stat.STR || stat == RpApi.Stat.AGI || stat == RpApi.Stat.VIT || stat == RpApi.Stat.WIT;
   }

   public static Builder builder(Identifier id) {
      return new Builder(id);
   }

   public static final class Builder {
      private final Identifier id;
      private String name;
      private String description;
      private Identifier icon = Identifier.withDefaultNamespace("book");
      private RpApi.Stat mainStat;
      private RpApi.Stat supportingStat;
      private boolean secondary = true;
      private SkillTree skills;

      private Builder(Identifier id) {
         this.id = Objects.requireNonNull(id, "id");
         this.name = id.toLanguageKey("class");
      }

      public Builder name(String translationKey) {
         this.name = translationKey;
         return this;
      }

      public Builder description(String translationKey) {
         this.description = translationKey;
         return this;
      }

      public Builder icon(Identifier item) {
         this.icon = item;
         return this;
      }

      public Builder stats(RpApi.Stat main, RpApi.Stat supporting) {
         this.mainStat = main;
         this.supportingStat = supporting;
         return this;
      }

      /** The class can only be a main class, like the built-in Aristocrat and Bard. */
      public Builder mainClassOnly() {
         this.secondary = false;
         return this;
      }

      public Builder skills(SkillTree tree) {
         this.skills = tree;
         return this;
      }

      public CharacterClass build() {
         return new CharacterClass(this.id, this.name, this.description, this.icon, this.mainStat, this.supportingStat, this.secondary, this.skills);
      }
   }
}
