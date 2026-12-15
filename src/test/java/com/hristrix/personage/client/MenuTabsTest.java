package com.hristrix.personage.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.hristrix.personage.client.ui.MenuTabs;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Test;

class MenuTabsTest {
   @Test
   void addOnTabIsDiscoveredOnce() {
      assumeTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT);
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
      MenuTabs.load();
      // A second registration of the same id is rejected and logged.
      MenuTabs.load();
      assertEquals(1, MenuTabs.all().size());
      assertEquals("example:notes", MenuTabs.all().getFirst().id().toString());
   }
}
