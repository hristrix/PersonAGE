package com.hristrix.personage.content;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.api.content.CharacterClass;
import com.hristrix.personage.api.content.ContentRegistrar;
import com.hristrix.personage.api.content.PersonageContent;
import com.hristrix.personage.api.content.QuestDefinition;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.quest.QuestCatalog;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;

/** Collects classes and quests from the {@value PersonageContent#ENTRYPOINT} entry points of other mods. */
public final class ContentLoader {
   private static boolean loaded;

   private ContentLoader() {
   }

   /**
    * Runs once. A broken add-on stops the game here, naming the mod: starting without its classes would leave the
    * characters that use them unusable.
    */
   public static synchronized void load() {
      if (loaded) {
         return;
      }
      loaded = true;
      ContentRegistrar registrar = new ContentRegistrar() {
         @Override
         public void registerClass(CharacterClass definition) {
            Profession.register(definition);
         }

         @Override
         public void registerQuest(QuestDefinition definition) {
            QuestCatalog.registerContent(definition);
         }
      };
      for (EntrypointContainer<PersonageContent> entry : FabricLoader.getInstance().getEntrypointContainers(PersonageContent.ENTRYPOINT, PersonageContent.class)) {
         String mod = entry.getProvider().getMetadata().getId();
         try {
            entry.getEntrypoint().register(registrar);
         } catch (RuntimeException error) {
            throw new IllegalStateException("PersonAGE content of mod '" + mod + "' could not be loaded: " + error.getMessage(), error);
         }
         RpMod.LOG.info("Loaded PersonAGE content from {}", mod);
      }
   }
}
