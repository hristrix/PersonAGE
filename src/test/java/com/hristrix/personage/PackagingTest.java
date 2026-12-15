package com.hristrix.personage;

import com.hristrix.personage.integration.RpApiProvider;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.hristrix.personage.api.RpApi;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import org.junit.jupiter.api.Test;

/** The 1.9.2 release shipped the API as its own mod; other mods discover it by id, version range and entrypoint. */
class PackagingTest {
   @Test
   void apiIsASeparateModOnTheOneOneLine() throws Exception {
      ModContainer api = FabricLoader.getInstance().getModContainer("personage_api").orElseThrow();
      ModContainer mod = FabricLoader.getInstance().getModContainer("personage").orElseThrow();
      Version version = api.getMetadata().getVersion();

      assertEquals("personage_api", api.getMetadata().getId(), "API must not be satisfied only through 'provides'");
      assertTrue(VersionPredicate.parse(">=1.0.0 <2.0.0").test(version), "original dependency range must still match: " + version);
      assertTrue(VersionPredicate.parse(">=1.1.0").test(version), version.toString());
      assertTrue(mod.getMetadata().getDependencies().stream().anyMatch(d -> d.getModId().equals("personage_api")));
   }

   @Test
   void apiProviderEntrypointIsDiscovered() {
      List<RpApi.Provider> providers = FabricLoader.getInstance().getEntrypoints(RpApi.PROVIDER_ENTRYPOINT, RpApi.Provider.class);
      assertEquals(1, providers.size());
      assertInstanceOf(RpApiProvider.class, providers.get(0));
      assertNotNull(FabricLoader.getInstance().getModContainer("fabric-api").orElse(null), "Fabric API must be present");
   }
}
