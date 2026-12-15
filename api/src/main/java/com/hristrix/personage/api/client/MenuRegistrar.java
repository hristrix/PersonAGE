package com.hristrix.personage.api.client;

public interface MenuRegistrar {
   /** Adds a tab after the built-in ones. A duplicate id throws {@link IllegalArgumentException}. */
   void registerTab(MenuTab tab);
}
