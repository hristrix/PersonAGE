package com.hristrix.personage.text;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.data.RpConfig;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.locale.Language;

/**
 * Resolves PersonAGE translation keys on the server, where no client language is loaded. Used only for
 * text that never reaches a player's own language: API labels and the fallback for vanilla clients.
 */
public final class ServerLang {
   private static volatile Map<String, String> table = load(RpConfig.get().serverLanguage());

   private ServerLang() {
   }

   public static void use(String language) {
      table = load(language);
   }

   public static boolean exists(String language) {
      return ServerLang.class.getResource(path(language)) != null;
   }

   private static String path(String language) {
      return "/assets/personage/lang/" + language + ".json";
   }

   private static Map<String, String> load(String language) {
      Map<String, String> entries = new HashMap<>();
      read("en_us", entries);
      if (!language.equals("en_us")) {
         read(language, entries);
      }

      return Map.copyOf(entries);
   }

   private static void read(String language, Map<String, String> into) {
      try (InputStream stream = ServerLang.class.getResourceAsStream(path(language))) {
         if (stream != null) {
            Language.loadFromJson(stream, into::put);
         }
      } catch (IOException e) {
         RpMod.LOG.warn("Unable to read PersonAGE language {}", language, e);
      }
   }

   static String pattern(String key) {
      String known = table.get(key);
      return known != null ? known : Language.getInstance().getOrDefault(key, key);
   }

   static String resolve(RpText text) {
      StringBuilder out = new StringBuilder();
      if (text.key() == null) {
         out.append(text.plainText());
         if (text.args() != null) {
            text.args().forEach(part -> out.append(resolve(part)));
         }
      } else {
         List<RpText> args = text.args() == null ? List.of() : text.args();
         format(pattern(text.key()), args.stream().map(ServerLang::resolve).toList(), out);
      }

      return out.toString();
   }

   /** The subset of Minecraft's translation format the language files use: %s, %1$s and %%. */
   public static void format(String pattern, List<String> args, StringBuilder out) {
      int next = 0;

      for (int i = 0; i < pattern.length(); i++) {
         char c = pattern.charAt(i);
         if (c != '%' || i + 1 >= pattern.length()) {
            out.append(c);
         } else if (pattern.charAt(i + 1) == '%') {
            out.append('%');
            i++;
         } else if (pattern.charAt(i + 1) == 's') {
            out.append(next < args.size() ? args.get(next) : "");
            next++;
            i++;
         } else {
            int end = pattern.indexOf("$s", i);
            int index = end < 0 ? -1 : parse(pattern.substring(i + 1, end));
            if (index < 1) {
               out.append(c);
            } else {
               out.append(index <= args.size() ? args.get(index - 1) : "");
               i = end + 1;
            }
         }
      }
   }

   private static int parse(String digits) {
      try {
         return Integer.parseInt(digits);
      } catch (NumberFormatException var2) {
         return -1;
      }
   }
}
