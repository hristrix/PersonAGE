package com.hristrix.personage.api.content;

/**
 * Entry point for add-ons that bring new classes and quests.
 *
 * <p>List the implementing class under {@value #ENTRYPOINT} in {@code fabric.mod.json}. PersonAGE calls it once while
 * the game starts, on the server and on every client, so register the same content on both sides.
 */
@FunctionalInterface
public interface PersonageContent {
   String ENTRYPOINT = "personage:content";

   void register(ContentRegistrar registrar);
}
