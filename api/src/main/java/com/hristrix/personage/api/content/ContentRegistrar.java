package com.hristrix.personage.api.content;

/** Accepts add-on content while the game starts. Invalid or duplicate definitions throw {@link IllegalArgumentException}. */
public interface ContentRegistrar {
   void registerClass(CharacterClass definition);

   /** Register the class a quest belongs to before the quest itself. */
   void registerQuest(QuestDefinition definition);
}
