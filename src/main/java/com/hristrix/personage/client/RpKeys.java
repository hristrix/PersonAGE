package com.hristrix.personage.client;

import com.hristrix.personage.text.RpText;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The mod's key bindings, listed under <em>Options → Controls → Key Binds → PersonAGE</em>. Screens and texts must ask
 * this class instead of naming a key. The tab shortcuts have no key until the player sets one.
 */
public final class RpKeys {
   private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("personage", "rp"));
   public static final KeyMapping MENU = key(RpText.MENU_KEY, InputConstants.KEY_K);
   public static final KeyMapping SKILLS = key("key.personage.skills", InputConstants.UNKNOWN.getValue());
   public static final KeyMapping CITY = key("key.personage.city", InputConstants.UNKNOWN.getValue());
   public static final KeyMapping JOURNAL = key("key.personage.journal", InputConstants.UNKNOWN.getValue());

   private RpKeys() {
   }

   private static KeyMapping key(String name, int defaultKey) {
      return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, InputConstants.Type.KEYBOARD, defaultKey, CATEGORY));
   }

   /** Loads this class, which registers the bindings. */
   static void register() {
   }

   /** The key that opens and closes the RP menu, as the player has set it. */
   public static Component menuName() {
      return MENU.getTranslatedKeyMessage();
   }
}
