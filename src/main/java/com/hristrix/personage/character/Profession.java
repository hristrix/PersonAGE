package com.hristrix.personage.character;

import com.google.gson.TypeAdapter;
import com.google.gson.annotations.JsonAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import com.hristrix.personage.api.content.CharacterClass;
import com.hristrix.personage.api.content.SkillTree;
import com.hristrix.personage.text.RpText;
import java.io.IOException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;

/**
 * A character class: one of the ten built-in ones or an add-on's {@link CharacterClass}. There is one instance per
 * class, so compare with {@code ==}. The save file and the network use {@link #name()}: {@code WARRIOR} for built-in
 * classes and the full id, such as {@code mymod:ranger}, for add-on classes.
 */
@JsonAdapter(Profession.Adapter.class)
public final class Profession {
   private static final String NAMESPACE = "personage";
   private static final Map<String, Profession> REGISTRY = new LinkedHashMap<>();
   /** Classes found in a save whose add-on is not installed. They are kept, so the character survives a save. */
   private static final Map<String, Profession> MISSING = new ConcurrentHashMap<>();

   public static final Profession WARRIOR = builtIn("WARRIOR", Stat.STR, Stat.VIT, true);
   public static final Profession SMITH = builtIn("SMITH", Stat.VIT, Stat.STR, true);
   public static final Profession MINER = builtIn("MINER", Stat.VIT, Stat.WIT, true);
   public static final Profession FARMER = builtIn("FARMER", Stat.VIT, Stat.WIT, true);
   public static final Profession ENCHANTER = builtIn("ENCHANTER", Stat.WIT, Stat.VIT, true);
   public static final Profession ALCHEMIST = builtIn("ALCHEMIST", Stat.WIT, Stat.VIT, true);
   public static final Profession CARTOGRAPHER = builtIn("CARTOGRAPHER", Stat.AGI, Stat.WIT, true);
   public static final Profession MERCHANT = builtIn("MERCHANT", Stat.WIT, Stat.AGI, true);
   public static final Profession NOBLE = builtIn("NOBLE", Stat.WIT, Stat.VIT, false);
   public static final Profession BARD = builtIn("BARD", Stat.WIT, Stat.AGI, false);

   private final String name;
   private final RpText text;
   private final boolean secondary;
   private final CharacterClass definition;
   private final int[] base = new int[Stat.values().length];

   private Profession(String name, RpText text, Stat main, Stat supporting, boolean secondary, CharacterClass definition) {
      this.name = name;
      this.text = text;
      this.secondary = secondary;
      this.definition = definition;
      Arrays.fill(this.base, 3);
      if (main != null) {
         this.base[main.ordinal()] = 11;
         this.base[supporting.ordinal()] = 5;
      }
   }

   private static Profession builtIn(String name, Stat main, Stat supporting, boolean secondary) {
      Profession profession = new Profession(
         name, RpText.tr("personage.profession." + name.toLowerCase(Locale.ROOT)), main, supporting, secondary, null
      );
      REGISTRY.put(name, profession);
      return profession;
   }

   /** Adds an add-on class. Called only while the game starts. */
   public static Profession register(CharacterClass definition) {
      String name = definition.id().toString();
      if (definition.id().getNamespace().equals(NAMESPACE)) {
         throw new IllegalArgumentException("Class " + name + " must use the add-on's own namespace");
      }
      if (REGISTRY.containsKey(name)) {
         throw new IllegalArgumentException("Duplicate class " + name);
      }
      Profession profession = new Profession(
         name,
         RpText.tr(definition.name()),
         Stat.valueOf(definition.mainStat().name()),
         Stat.valueOf(definition.supportingStat().name()),
         definition.secondary(),
         definition
      );
      REGISTRY.put(name, profession);
      return profession;
   }

   /** Every class that can be chosen, built-in ones first. */
   public static Profession[] values() {
      return REGISTRY.values().toArray(Profession[]::new);
   }

   /** The class with this saved name, or {@code null}. */
   public static Profession byName(String name) {
      return name == null ? null : REGISTRY.get(name);
   }

   /** Like {@link #byName}, but throws for an unknown name. */
   public static Profession valueOf(String name) {
      Profession profession = byName(name);
      if (profession == null) {
         throw new IllegalArgumentException("Unknown class " + name);
      }
      return profession;
   }

   /** The class with this public id, such as {@code personage:warrior}, or {@code null}. */
   public static Profession byId(Identifier id) {
      return byName(id.getNamespace().equals(NAMESPACE) ? id.getPath().toUpperCase(Locale.ROOT) : id.toString());
   }

   public String name() {
      return this.name;
   }

   /** The public id used by the API and by data packs. */
   public Identifier id() {
      return this.name.indexOf(':') >= 0 ? Identifier.parse(this.name) : Identifier.fromNamespaceAndPath(NAMESPACE, this.name.toLowerCase(Locale.ROOT));
   }

   public boolean builtIn() {
      return this.definition == null && REGISTRY.get(this.name) == this;
   }

   /** Translatable class name. */
   public RpText text() {
      return this.text;
   }

   /** The class name in the current language (the player's language on a client). */
   public String displayName() {
      return this.text.get();
   }

   /** Icon of an add-on class, or {@code null} for a built-in one. */
   public Identifier icon() {
      return this.definition == null ? null : this.definition.icon();
   }

   /** Skill tree of an add-on class, or {@code null} for a built-in one. */
   public SkillTree skills() {
      return this.definition == null ? null : this.definition.skills();
   }

   /** Translation key of the class hint of an add-on class, or {@code null}. */
   public String description() {
      return this.definition == null ? null : this.definition.description();
   }

   public int base(Stat stat) {
      return this.base(stat, false);
   }

   public int base(Stat stat, boolean ranged) {
      if (this == WARRIOR && ranged) {
         if (stat == Stat.STR) {
            return 3;
         }

         if (stat == Stat.AGI) {
            return 11;
         }
      }

      return this.base[stat.ordinal()];
   }

   /** Whether the class may be chosen as a second class. */
   public boolean canBeSecondary() {
      return this.secondary;
   }

   public boolean acceptsSecondary(Profession other) {
      return other != null && other != this && other.secondary;
   }

   @Override
   public String toString() {
      return this.name;
   }

   public enum Stat {
      STR,
      AGI,
      VIT,
      WIT;

      /** Display abbreviation; enum names remain stable save and network identifiers. */
      public RpText shortText() {
         return RpText.tr("personage.stat.short." + this.name().toLowerCase(Locale.ROOT));
      }

      public boolean main() {
         return true;
      }
   }

   static final class Adapter extends TypeAdapter<Profession> {
      @Override
      public void write(JsonWriter out, Profession value) throws IOException {
         out.value(value == null ? null : value.name);
      }

      @Override
      public Profession read(JsonReader in) throws IOException {
         if (in.peek() == JsonToken.NULL) {
            in.nextNull();
            return null;
         }
         String name = in.nextString();
         Profession known = byName(name);
         return known != null ? known : MISSING.computeIfAbsent(name, key -> new Profession(key, RpText.literal(key), null, null, false, null));
      }
   }
}
