package com.hristrix.personage.client;

import com.hristrix.personage.text.RpText;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * The mod's key bindings, listed under <em>Options → Controls → Key Binds → PersonAGE</em>. Screens and texts must ask
 * this class instead of naming a key. Only the menu key is set by default.
 */
public final class RpKeys {
   private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("personage", "rp"));
   private static final List<KeyMapping> ALL = new ArrayList<>();
   public static final KeyMapping MENU = key(RpText.MENU_KEY, InputConstants.KEY_K);
   /** Switches a Warrior's automatic invisibility on or off. */
   public static final KeyMapping INVISIBILITY = unset("key.personage.invisibility");
   /** Tab id to the key that opens the menu on it, switches to it, and closes the menu again. */
   private static final Map<Identifier, KeyMapping> TABS = new LinkedHashMap<>();

   static {
      for (String tab : new String[]{"skills", "city", "journal"}) {
         addTab(Identifier.fromNamespaceAndPath("personage", tab));
      }
   }

   private RpKeys() {
   }

   private static KeyMapping key(String name, int defaultKey) {
      KeyMapping key = new KeyMapping(name, InputConstants.Type.KEYBOARD, defaultKey, CATEGORY);
      ALL.add(key);
      return key;
   }

   private static KeyMapping unset(String name) {
      return key(name, InputConstants.UNKNOWN.getValue());
   }

   /** Adds an unset key for a menu tab. Called only while the client starts. */
   public static void addTab(Identifier tab) {
      TABS.put(tab, unset(tab.toLanguageKey("key")));
   }

   public static Map<Identifier, KeyMapping> tabs() {
      return Collections.unmodifiableMap(TABS);
   }

   /** The tab whose key fits, or {@code null}. */
   public static Identifier tab(Predicate<KeyMapping> pressed) {
      return TABS.entrySet().stream().filter(entry -> pressed.test(entry.getValue())).map(Map.Entry::getKey).findFirst().orElse(null);
   }

   /** Lists the keys in the game's options. Called once, after the add-on tabs are loaded. */
   static void register() {
      ALL.forEach(KeyMappingHelper::registerKeyMapping);
   }

   /** The key that opens and closes the RP menu, as the player has set it. */
   public static Component menuName() {
      return MENU.getTranslatedKeyMessage();
   }
}
