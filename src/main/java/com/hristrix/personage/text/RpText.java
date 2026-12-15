package com.hristrix.personage.text;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Player-facing text that crosses the network or the save file as a translation key, so each client
 * shows it in its own game language. A text is either a translation key with arguments, or literal
 * text followed by appended parts.
 */
public record RpText(String key, String text, List<RpText> args) {
   private static final String STORED = "personage-text:";
   private static final Gson COMPACT = new Gson();
   /** Binding that opens the RP menu; the client registers it under this name. */
   public static final String MENU_KEY = "key.personage.menu";
   private static final String KEYBIND = "keybind:";
   public static final RpText EMPTY = new RpText(null, "", null);

   public static RpText tr(String key, Object... args) {
      return new RpText(key, null, parts(args));
   }

   public static RpText literal(String text) {
      return new RpText(null, text == null ? "" : text, null);
   }

   /** Joins parts without a separator; strings stay literal and RpText parts keep their keys. */
   public static RpText concat(Object... parts) {
      return new RpText(null, "", parts(parts));
   }

   /**
    * The key that opens the RP menu. Each client shows the key its player has set; the server, which cannot know it,
    * writes the default.
    */
   public static RpText menuKey() {
      return new RpText(null, KEYBIND + MENU_KEY, null);
   }

   private boolean isKeybind() {
      return this.key == null && this.text != null && this.text.equals(KEYBIND + MENU_KEY);
   }

   private static List<RpText> parts(Object[] values) {
      if (values.length == 0) {
         return null;
      } else {
         List<RpText> list = new ArrayList<>(values.length);

         for (Object value : values) {
            list.add(value instanceof RpText text ? text : literal(String.valueOf(value)));
         }

         return List.copyOf(list);
      }
   }

   public MutableComponent component() {
      if (this.isKeybind()) {
         return Component.keybind(MENU_KEY);
      } else if (this.key != null) {
         return Component.translatable(this.key, this.args == null ? new Object[0] : this.args.stream().map(RpText::component).toArray());
      } else {
         MutableComponent out = Component.literal(this.text == null ? "" : this.text);
         if (this.args != null) {
            this.args.forEach(part -> out.append(part.component()));
         }

         return out;
      }
   }

   /**
    * A component a client without PersonAGE can still read: it carries the server-language text as fallback.
    * Use it only where a vanilla client may see the text.
    */
   public MutableComponent componentWithFallback() {
      return this.key == null
         ? this.component()
         : Component.translatableWithFallback(
            this.key, ServerLang.pattern(this.key), this.args == null ? new Object[0] : this.args.stream().map(RpText::componentWithFallback).toArray()
         );
   }

   /** The text in the current language: the player's language on a client, the server's own table otherwise. */
   public String get() {
      return this.component().getString();
   }

   /** Literal text as the server writes it. */
   String plainText() {
      return this.isKeybind() ? "K" : (this.text == null ? "" : this.text);
   }

   /** The text in the server language from {@code config/personage-server.json}. */
   public String server() {
      return ServerLang.resolve(this);
   }

   public boolean isEmpty() {
      return this.key == null && (this.text == null || this.text.isEmpty()) && (this.args == null || this.args.isEmpty());
   }

   /** For text kept in the save file; older saves hold plain strings, which {@link #decode} keeps as literals. */
   public String encode() {
      return STORED + COMPACT.toJson(this);
   }

   public static RpText decode(String stored) {
      if (stored != null && stored.startsWith(STORED)) {
         try {
            RpText text = COMPACT.fromJson(stored.substring(STORED.length()), RpText.class);
            if (text != null) {
               return text;
            }
         } catch (JsonParseException var2) {
         }
      }

      return literal(stored);
   }
}
