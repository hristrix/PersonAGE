package com.hristrix.personage;

import com.hristrix.personage.api.RpApi;
import com.hristrix.personage.api.RpApi.Provider;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;

public final class RpApiProvider implements Provider {
   public Optional<RpApi> connect(MinecraftServer server, int expectedMajor) {
      RpData data = RpMod.data(server);
      return expectedMajor == 1 && data != null ? Optional.of(data.api) : Optional.empty();
   }
}
