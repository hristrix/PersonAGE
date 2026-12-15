package com.hristrix.personage;

import com.hristrix.personage.data.RpData;
import java.nio.file.Path;
import java.util.stream.Collectors;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Server-side view of the RP data for the client game test (same package for package-private access). */
public final class GameTestProbe {
   private GameTestProbe() {
   }

   public static String heroes(MinecraftServer server) {
      RpData data = RpMod.data(server);
      return data.heroes.values().stream()
         .map(h -> h.name + "|" + h.height + "|" + h.primary + "|" + h.secondary + "|lvl" + h.level())
         .collect(Collectors.joining(";"));
   }

   public static String villages(MinecraftServer server) {
      RpData data = RpMod.data(server);
      return data.villages.values().stream().map(v -> v.name + "|" + v.color + "|members=" + v.members.size()).collect(Collectors.joining(";"));
   }

   public static Path saveFile(MinecraftServer server) {
      return server.getWorldPath(LevelResource.ROOT).resolve("personage/characters.json");
   }
}
