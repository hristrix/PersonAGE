package com.hristrix.personage.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.hristrix.personage.client.ui.MenuTabs;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

class MenuTabsTest {
   @Test
   void addOnTabIsDiscoveredOnce() {
      assumeTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT);
      Client.check();
   }

   /** Client classes are kept out of the test class, which also has to load on the dedicated server. */
   private static final class Client {
      static void check() {
         SharedConstants.tryDetectVersion();
         Bootstrap.bootStrap();
         MenuTabs.load();
         // A second registration of the same id is rejected and logged.
         MenuTabs.load();
         assertEquals(1, MenuTabs.all().size());
         assertEquals("example:notes", MenuTabs.all().getFirst().id().toString());

         // Built-in tabs and the add-on tab have a key that is unset at first and finds its tab once set.
         assertEquals(List.of("personage:skills", "personage:city", "personage:journal", "example:notes"), RpKeys.tabs().keySet().stream().map(Identifier::toString).toList());
         assertTrue(RpKeys.tabs().values().stream().allMatch(KeyMapping::isUnbound));
         KeyEvent press = new KeyEvent(InputConstants.KEY_N, 0, 0);
         assertNull(RpKeys.tab(key -> key.matches(press)));
         KeyMapping notes = RpKeys.tabs().get(MenuTabs.all().getFirst().id());
         assertEquals("key.example.notes", notes.getName());
         notes.setKey(InputConstants.Type.KEYBOARD.getOrCreate(InputConstants.KEY_N));
         assertEquals("example:notes", RpKeys.tab(key -> key.matches(press)).toString());
      }
   }
}
