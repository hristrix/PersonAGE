package com.hristrix.personage.character;

import com.hristrix.personage.data.RpConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

public enum SpawnZone {
   CENTER_I(null, 0, 0),
   NORTH_I("N", 0, -1900),
   NORTHEAST_I("NE", 1344, -1344),
   EAST_I("E", 1900, 0),
   SOUTHEAST_I("SE", 1344, 1344),
   SOUTH_I("S", 0, 1900),
   SOUTHWEST_I("SW", -1344, 1344),
   WEST_I("W", -1900, 0),
   NORTHWEST_I("NW", -1344, -1344),
   CENTER_II(null, 512, 512),
   NORTH_II("N", 0, -4900),
   NORTHEAST_II("NE", 3465, -3465),
   EAST_II("E", 4900, 0),
   SOUTHEAST_II("SE", 3465, 3465),
   SOUTH_II("S", 0, 4900),
   SOUTHWEST_II("SW", -3465, 3465),
   WEST_II("W", -4900, 0),
   NORTHWEST_II("NW", -3465, -3465);

   private final String direction;
   private final int x;
   private final int z;

   private SpawnZone(String direction, int x, int z) {
      this.direction = direction;
      this.x = x;
      this.z = z;
   }

   public String label() {
      Component direction = Component.translatable(this.direction == null ? "personage.zone.center"
         : "personage.direction." + this.direction.toLowerCase(java.util.Locale.ROOT));
      return Component.translatable("personage.zone.label", direction, Component.translatable(this.name().endsWith("_II") ? "personage.numeral.2" : "personage.numeral.1")).getString();
   }

   public BlockPos center(BlockPos origin) {
      return origin.offset(this.x, 0, this.z);
   }

   public static SpawnZone fromRequest(String name) {
      return switch (name) {
         case "CENTER" -> CENTER_I;
         case "NORTH" -> NORTH_I;
         case "EAST" -> EAST_I;
         case "SOUTH" -> SOUTH_I;
         case "WEST" -> WEST_I;
         default -> valueOf(name);
      };
   }

   public static boolean withinRange(BlockPos origin, BlockPos candidate) {
      long dx = (long)candidate.getX() - origin.getX();
      long dz = (long)candidate.getZ() - origin.getZ();
      return dx * dx + dz * dz <= RpConfig.get().spawnSearchRadiusSquared();
   }
}
