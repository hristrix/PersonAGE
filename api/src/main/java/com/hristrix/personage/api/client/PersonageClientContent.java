package com.hristrix.personage.api.client;

/**
 * Client entry point for add-ons that extend the RP menu. List the implementing class under {@value #ENTRYPOINT} in
 * {@code fabric.mod.json}. PersonAGE calls it once while the client starts.
 */
@FunctionalInterface
public interface PersonageClientContent {
   String ENTRYPOINT = "personage:client_content";

   void register(MenuRegistrar registrar);
}
