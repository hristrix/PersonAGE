package com.hristrix.personage.api.client;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/** A tab of the RP menu. */
public interface MenuTab {
   Identifier id();

   Component title();

   Item icon();

   /** Checked each time the menu is laid out. */
   default boolean visible() {
      return true;
   }

   /** Called when the player switches to this tab. */
   default void opened() {
   }

   /** Called 20 times a second while this tab is shown. */
   default void tick() {
   }

   /**
    * Lays out the tab. Called when it opens, when the window is resized and after {@link TabCanvas#rebuild}, so keep
    * state in your own fields.
    */
   void build(TabCanvas canvas);
}
