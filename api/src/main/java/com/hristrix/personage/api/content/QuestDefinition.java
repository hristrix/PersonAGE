package com.hristrix.personage.api.content;

import java.util.Objects;
import net.minecraft.resources.Identifier;

/**
 * A daily quest. The same fields can be written as JSON in a data pack.
 *
 * @param characterClass class the quest is offered to, for example {@code personage:warrior}
 * @param title translation key or plain text
 * @param description translation key or plain text
 * @param objective a built-in objective such as {@code personage:kill}, or your own id that you advance with
 *    {@code RpApi.progressQuest}
 * @param detail narrows a built-in objective, for example {@code minecraft:zombie}; empty accepts anything
 * @param goal 1 to 100000
 * @param reward base XP, before the server's XP multiplier
 * @param minLevel lowest RP level that is offered the quest
 */
public record QuestDefinition(
   Identifier id, Identifier characterClass, String title, String description, Identifier objective, String detail, int goal, int reward, int minLevel
) {
   public QuestDefinition {
      Objects.requireNonNull(id, "id");
      Objects.requireNonNull(characterClass, "characterClass");
      Objects.requireNonNull(objective, "objective");
      if (title == null || title.isBlank()) {
         throw new IllegalArgumentException("Quest " + id + " needs a title");
      }
      description = description == null || description.isBlank() ? title : description;
      detail = detail == null ? "" : detail;
   }

   public static Builder builder(Identifier id, Identifier characterClass) {
      return new Builder(id, characterClass);
   }

   public static final class Builder {
      private final Identifier id;
      private final Identifier characterClass;
      private String title;
      private String description;
      private Identifier objective;
      private String detail = "";
      private int goal = 1;
      private int reward = 2400;
      private int minLevel = 1;

      private Builder(Identifier id, Identifier characterClass) {
         this.id = id;
         this.characterClass = characterClass;
         this.title = id.toLanguageKey("quest");
      }

      public Builder title(String keyOrText) {
         this.title = keyOrText;
         return this;
      }

      public Builder description(String keyOrText) {
         this.description = keyOrText;
         return this;
      }

      public Builder objective(Identifier objective) {
         return this.objective(objective, "");
      }

      public Builder objective(Identifier objective, String detail) {
         this.objective = objective;
         this.detail = detail;
         return this;
      }

      public Builder goal(int goal) {
         this.goal = goal;
         return this;
      }

      public Builder reward(int xp) {
         this.reward = xp;
         return this;
      }

      public Builder minLevel(int level) {
         this.minLevel = level;
         return this;
      }

      public QuestDefinition build() {
         return new QuestDefinition(
            this.id, this.characterClass, this.title, this.description, this.objective, this.detail, this.goal, this.reward, this.minLevel
         );
      }
   }
}
