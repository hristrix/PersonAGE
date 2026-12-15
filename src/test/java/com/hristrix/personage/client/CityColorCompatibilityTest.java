package com.hristrix.personage.client;

import com.hristrix.personage.client.ui.CityColorWheel;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.TextColor;
import org.junit.jupiter.api.Test;

/**
 * 1.9.2 stored city colours as ChatFormatting names ("dark_aqua") and the wheel used a fixed order.
 * The 26.3 port uses TextColor, so names, RGB values and order must match the old wheel exactly, or
 * existing cities would change colour and the server whitelist (RpCommands.COLORS) would reject edits.
 */
class CityColorCompatibilityTest {
   /** Wheel order and colours of the 1.9.2 ChatFormatting-based wheel. */
   private static final List<String> LEGACY_ORDER = List.of(
      "red", "dark_red", "gold", "yellow", "green", "dark_green", "aqua", "dark_aqua",
      "blue", "dark_blue", "light_purple", "dark_purple", "white", "gray", "dark_gray", "black"
   );
   private static final int[] LEGACY_RGB = {
      0xFF5555, 0xAA0000, 0xFFAA00, 0xFFFF55, 0x55FF55, 0x00AA00, 0x55FFFF, 0x00AAAA,
      0x5555FF, 0x0000AA, 0xFF55FF, 0xAA00AA, 0xFFFFFF, 0xAAAAAA, 0x555555, 0x000000
   };

   @Test
   void wheelMatchesTheLegacyColourNamesOrderAndValues() throws Exception {
      assumeTrue(FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT, "client-only widget");
      Field field = Class.forName("com.hristrix.personage.command.RpCommands").getDeclaredField("COLORS");
      field.setAccessible(true);
      @SuppressWarnings("unchecked")
      Set<String> allowed = (Set<String>)field.get(null);

      assertEquals(LEGACY_ORDER.size(), CityColorWheel.COLORS.length);
      for (int i = 0; i < CityColorWheel.COLORS.length; i++) {
         TextColor color = CityColorWheel.COLORS[i];
         String name = color.serialize();
         assertEquals(LEGACY_ORDER.get(i), name, "wheel slot " + i);
         assertEquals(LEGACY_RGB[i], color.getValue(), name);
         assertEquals(0xFF000000 | LEGACY_RGB[i], CityColorWheel.rgb(i), name);
         assertEquals(i, CityColorWheel.index(name), "lookup of stored name " + name);
         assertEquals(color, TextColor.parseColor(name).result().orElseThrow(), "stored name must parse back");
         assertTrue(allowed.contains(name), "server rejects " + name);
      }
   }
}
