package com.hristrix.personage.api.content;

import java.util.List;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * The skill tree of a class: three shared skills, then a choice between two paths of five skills.
 *
 * <p>The ranks returned by {@code RpApi.skillRank} map to the tree like this:
 * <ul>
 * <li>shared skills: ranks 1–5, 6–10 and 11–15</li>
 * <li>path skills: ranks 16–20, 21–25, 26–30 and 31–34</li>
 * <li>the last path skill (the ultimate): rank 35</li>
 * </ul>
 */
public record SkillTree(List<Skill> shared, Path upper, Path lower) {
   public static final int SHARED_SKILLS = 3;
   public static final int PATH_SKILLS = 5;

   public SkillTree {
      shared = List.copyOf(shared);
      Objects.requireNonNull(upper, "upper");
      Objects.requireNonNull(lower, "lower");
      if (shared.size() != SHARED_SKILLS) {
         throw new IllegalArgumentException("A skill tree needs " + SHARED_SKILLS + " shared skills, got " + shared.size());
      }
   }

   /** @param title translation key of the path name */
   public record Path(String title, List<Skill> skills) {
      public Path {
         Objects.requireNonNull(title, "title");
         skills = List.copyOf(skills);
         if (skills.size() != PATH_SKILLS) {
            throw new IllegalArgumentException("A skill path needs " + PATH_SKILLS + " skills, got " + skills.size());
         }
      }
   }

   /**
    * @param text translation key; in the translated text, the first line is the skill's name and the rest its description
    * @param icon item id, for example {@code minecraft:bow}
    */
   public record Skill(String text, Identifier icon) {
      public Skill {
         Objects.requireNonNull(text, "text");
         Objects.requireNonNull(icon, "icon");
      }
   }
}
