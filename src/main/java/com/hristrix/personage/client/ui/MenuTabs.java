package com.hristrix.personage.client.ui;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.api.client.MenuTab;
import com.hristrix.personage.api.client.PersonageClientContent;
import com.hristrix.personage.client.RpKeys;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;

/** Menu tabs added by other mods through {@value PersonageClientContent#ENTRYPOINT}. */
public final class MenuTabs {
   private static final List<MenuTab> TABS = new ArrayList<>();

   private MenuTabs() {
   }

   /** A tab is optional, so a broken add-on is logged and the menu works without it. */
   public static void load() {
      for (EntrypointContainer<PersonageClientContent> entry : FabricLoader.getInstance()
         .getEntrypointContainers(PersonageClientContent.ENTRYPOINT, PersonageClientContent.class)) {
         try {
            entry.getEntrypoint().register(MenuTabs::register);
         } catch (RuntimeException error) {
            RpMod.LOG.error("PersonAGE menu content of mod '{}' could not be loaded", entry.getProvider().getMetadata().getId(), error);
         }
      }
   }

   static void register(MenuTab tab) {
      if (tab.id().getNamespace().equals("personage")) {
         throw new IllegalArgumentException("Menu tab " + tab.id() + " must use the add-on's own namespace");
      }
      if (TABS.stream().anyMatch(known -> known.id().equals(tab.id()))) {
         throw new IllegalArgumentException("Duplicate menu tab " + tab.id());
      }
      if (tab.keyBinding()) {
         RpKeys.addTab(tab.id());
      }
      TABS.add(tab);
   }

   public static List<MenuTab> all() {
      return List.copyOf(TABS);
   }
}
