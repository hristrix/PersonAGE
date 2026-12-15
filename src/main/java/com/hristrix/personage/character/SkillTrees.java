package com.hristrix.personage.character;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.Equipment;
import com.hristrix.personage.text.RpText;
import com.hristrix.personage.api.content.SkillTree;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class SkillTrees {
   private static final String[][] CATALOG = catalog();
   private static final Map<String, Integer> POTIONS = Map.ofEntries(
      Map.entry("night_vision", 1),
      Map.entry("water_breathing", 2),
      Map.entry("fire_resistance", 3),
      Map.entry("swiftness", 4),
      Map.entry("healing", 5),
      Map.entry("weakness", 8),
      Map.entry("slowness", 9),
      Map.entry("poison", 10),
      Map.entry("regeneration", 11),
      Map.entry("strength", 12),
      Map.entry("invisibility", 13),
      Map.entry("harming", 14),
      Map.entry("slow_falling", 15),
      Map.entry("leaping", 17),
      Map.entry("turtle_master", 18),
      Map.entry("wind_charging", 19),
      Map.entry("weaving", 19),
      Map.entry("oozing", 20),
      Map.entry("infestation", 20)
   );

   private SkillTrees() {
   }

   private static String[][] catalog() {
      InputStream stream = SkillTrees.class.getResourceAsStream("/personage-skill-trees.json");
      if (stream == null) {
         throw new IllegalStateException("Missing skill tree definitions");
      } else {
         return (String[][])RpData.JSON.fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), String[][].class);
      }
   }

   /** The texts of a tree in the layout of {@code personage-skill-trees.json}; empty for an unknown class. */
   public static String[][] rows(String profession) {
      Profession known = Profession.byName(profession);
      if (known != null && known.skills() != null) {
         return rows(known);
      }

      for (int i = 0; i < CATALOG.length; i += 2) {
         if (CATALOG[i][0].equals(profession)) {
            return new String[][]{CATALOG[i], CATALOG[i + 1]};
         }
      }

      return new String[0][];
   }

   private static String[][] rows(Profession addOn) {
      SkillTree tree = addOn.skills();
      String[] upper = new String[12];
      String[] lower = new String[12];
      upper[0] = addOn.name();
      upper[1] = tree.upper().title();
      upper[3] = addOn.description();
      lower[1] = tree.lower().title();
      for (int i = 0; i < SkillTree.SHARED_SKILLS; i++) {
         upper[4 + i] = tree.shared().get(i).text();
      }
      for (int i = 0; i < SkillTree.PATH_SKILLS; i++) {
         upper[7 + i] = tree.upper().skills().get(i).text();
         lower[7 + i] = tree.lower().skills().get(i).text();
      }
      return new String[][]{upper, lower};
   }

   public static int spent(int[] ranks) {
      return Arrays.stream(ranks).sum();
   }

   static int primarySpent(int[] ranks) {
      return ranks[0] + ranks[1] + ranks[2];
   }

   public static boolean valid(int[] s, int points, boolean bard, boolean second) {
      if (s.length == 6 && !Arrays.stream(s).anyMatch(n -> n < 0 || n > 20) && spent(s) <= points) {
         int secondary = s[3] + s[4] + s[5];
         if (secondary <= 0 || second && primarySpent(s) >= 25 && secondary <= 25) {
            return s[0] <= 15 && s[3] <= 15 && (s[1] + s[2] <= 0 || s[0] == 15) && (s[4] + s[5] <= 0 || s[3] == 15) && (s[4] <= 0 || s[5] <= 0)
               ? !bard || s[2] <= 1 && (s[2] == 0 || s[1] == 19)
               : false;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static int rank(RpData.Hero hero, Profession role, int lane) {
      if (hero == null) {
         return 0;
      } else {
         int offset = hero.primary == role ? 0 : (hero.secondary == role ? 3 : -1);
         return offset < 0 ? 0 : laneRank(hero.activeSkills(), offset, lane);
      }
   }

   public static int laneRank(int[] skills, int offset, int lane) {
      return lane == 0 ? skills[offset] : (skills[offset + lane] == 0 ? 0 : skills[offset] + skills[offset + lane]);
   }

   public static int step(int rank, int first, int max) {
      return Math.clamp((long)(rank - first + 1), 0, max);
   }

   public static int cityLimit(RpData data, RpData.Village village) {
      RpData.Hero consul = data.heroes.values().stream().filter(hero -> hero.id.equals(village.mayor)).findFirst().orElse(null);
      return RpConfig.get().cityBaseCapacity() + step(rank(consul, Profession.NOBLE, 0), 11, 5);
   }

   public static boolean canBrew(RpData.Hero hero, ItemStack result) {
      if (hero != null && hero.has(Profession.ALCHEMIST)) {
         int common = rank(hero, Profession.ALCHEMIST, 0);
         int branch = rank(hero, Profession.ALCHEMIST, 1);
         String id = Equipment.potionId(result);
         int rank = Math.max(common, branch);
         if ((!result.is(Items.SPLASH_POTION) || rank >= 2) && (!result.is(Items.LINGERING_POTION) || branch >= 20)) {
            if ((!id.startsWith("strong_") || branch >= 16) && (!id.startsWith("long_") || rank >= 2)) {
               String family = id.replaceFirst("^(long_|strong_)", "");
               if (Set.of("water", "awkward", "mundane", "thick", "night_vision").contains(family)) {
                  return true;
               } else {
                  int required = POTIONS.getOrDefault(family, 51);
                  return rank >= (required <= 15 ? (required + 2) / 3 : required);
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static boolean canCommit(RpData.Hero hero, int[] next, int[] previous) {
      if (next != null && valid(next, hero.level(), hero.primary == Profession.BARD, hero.secondary != null)) {
         for (int i = 0; i < previous.length; i++) {
            if (next[i] < previous[i]) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   public static boolean commit(ServerPlayer player, SkillTrees.Draft draft) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && draft != null && draft.stats != null) {
         int[] second = draft.secondSkills == null ? hero.secondSkills : draft.secondSkills;
         if (canCommit(hero, draft.skills, hero.skills) && canCommit(hero, second, hero.secondSkills)) {
            EnumMap<Profession.Stat, Integer> points = new EnumMap<>(Profession.Stat.class);
            int total = 0;

            for (Profession.Stat stat : Profession.Stat.values()) {
               int old = hero.points.getOrDefault(stat, 0);
               int next = draft.stats.getOrDefault(stat.name(), old);
               if (next < old || next > 50) {
                  return false;
               }

               total += next;
               points.put(stat, next);
            }

            if (total > hero.mainStatBudget()) {
               return false;
            } else {
               int[] priorSkills = hero.skills;
               int[] priorSecond = hero.secondSkills;
               EnumMap<Profession.Stat, Integer> priorPoints = hero.points;
               RpData data = RpMod.data(player);
               hero.skills = (int[])draft.skills.clone();
               hero.secondSkills = (int[])second.clone();
               hero.points = points;
               data.mark("skill allocation");

               try {
                  data.save();
               } catch (IOException var12) {
                  hero.skills = priorSkills;
                  hero.secondSkills = priorSecond;
                  hero.points = priorPoints;
                  RpMod.LOG.error("Could not save RP point allocation", var12);
                  return false;
               }

               StatPassives.updateArmor(player);
               StatPassives.potionStacks(player);
               RpMod.sync(player, RpText.tr("personage.points.confirmed"));
               return true;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static void switchSpec(ServerPlayer player, int spec) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && spec >= 0 && spec <= 1 && spec != hero.activeSpec) {
         long now = System.currentTimeMillis();
         if (now < hero.specSwitchUntil) {
            RpMod.sync(player, RpText.tr("personage.spec.cooldown"));
         } else {
            int prior = hero.activeSpec;
            long previous = hero.specSwitchUntil;
            hero.activeSpec = spec;
            hero.specSwitchUntil = now + RpConfig.get().specSwitchCooldownMillis();
            RpData data = RpMod.data(player);
            data.mark("skill spec");

            try {
               data.save();
            } catch (IOException var10) {
               hero.activeSpec = prior;
               hero.specSwitchUntil = previous;
               RpMod.LOG.error("Could not save RP skill spec", var10);
               RpMod.sync(player, RpText.tr("personage.spec.save_failed"));
               return;
            }

            StatPassives.updateArmor(player);
            if (player.getHealth() > player.getMaxHealth()) {
               player.setHealth(player.getMaxHealth());
            }

            StatPassives.potionStacks(player);
            RpMod.sync(player, RpText.tr("personage.spec.active", RpText.tr(spec == 0 ? "personage.numeral.1" : "personage.numeral.2")));
         }
      }
   }

   public record Draft(int[] skills, int[] secondSkills, Map<String, Integer> stats) {
      public Draft(int[] skills, Map<String, Integer> stats) {
         this(skills, null, stats);
      }
   }
}
