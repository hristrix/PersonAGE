package com.hristrix.personage.quest;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.Progression;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.text.RpText;
import com.hristrix.personage.api.RpApi.CustomQuest;
import com.hristrix.personage.api.content.QuestDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class QuestCatalog {
   private static final Map<Profession, List<QuestCatalog.Quest>> BY_CLASS = new HashMap<>();
   private static final Map<String, QuestCatalog.Quest> BY_ID = new LinkedHashMap<>();
   /** Quests registered by add-ons while the game starts. */
   private static final Map<String, QuestCatalog.Quest> CONTENT = new LinkedHashMap<>();
   /** Quests of the loaded data packs, replaced as a whole on every reload. */
   private static volatile Map<String, QuestCatalog.Quest> dataPacks = Map.of();

   public static void registerContent(QuestDefinition definition) {
      QuestCatalog.Quest quest = quest(definition);
      if (CONTENT.putIfAbsent(quest.id, quest) != null) {
         throw new IllegalArgumentException("Duplicate RP quest " + quest.id);
      }
   }

   public static void replaceDataPackQuests(List<QuestDefinition> definitions) {
      Map<String, QuestCatalog.Quest> next = new LinkedHashMap<>();
      definitions.forEach(definition -> next.put(definition.id().toString(), quest(definition)));
      dataPacks = Collections.unmodifiableMap(next);
   }

   /** Throws {@link IllegalArgumentException} with a readable reason if the quest cannot be used. */
   public static void check(QuestDefinition definition) {
      quest(definition);
   }

   private static QuestCatalog.Quest quest(QuestDefinition definition) {
      String id = definition.id().toString();
      Profession profession = Profession.byId(definition.characterClass());
      if (profession == null) {
         throw new IllegalArgumentException("Quest " + id + " uses the unknown class " + definition.characterClass());
      }
      limit(id, "goal", definition.goal(), 100000);
      limit(id, "reward", definition.reward(), Progression.threshold(Progression.MAX_LEVEL));
      limit(id, "minimum level", definition.minLevel(), Progression.MAX_LEVEL);
      QuestCatalog.Activity activity = QuestCatalog.Activity.CUSTOM;
      String detail = definition.objective().toString();
      if (definition.objective().getNamespace().equals("personage")) {
         activity = QuestCatalog.Activity.byName(definition.objective().getPath());
         detail = definition.detail();
         if (activity == null) {
            throw new IllegalArgumentException("Quest " + id + " uses the unknown objective " + definition.objective());
         }
      }
      QuestCatalog.Task task = new QuestCatalog.Task(
         activity, detail, definition.title(), definition.goal(), 0, null, 0, RpText.tr(definition.title()), RpText.tr(definition.description())
      );
      return new QuestCatalog.Quest(id, profession, task, definition.goal(), 0, definition.reward(), definition.minLevel());
   }

   private static void limit(String id, String what, int value, int max) {
      if (value < 1 || value > max) {
         throw new IllegalArgumentException("Quest " + id + " has a " + what + " of " + value + "; allowed are 1 to " + max);
      }
   }

   /** Every quest that is not built in. */
   private static Stream<QuestCatalog.Quest> extensions(RpData data) {
      return Stream.of(data.extensionQuests, CONTENT, dataPacks).flatMap(quests -> quests.values().stream());
   }

   /** Whether the player works on an add-on quest, which may count activities of classes they do not have. */
   public static boolean tracksExtension(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      return hero != null && hero.quests.accepted.keySet().stream().anyMatch(id -> !BY_ID.containsKey(id));
   }

   public static void register(RpData data, CustomQuest quest) {
      String id = quest.id().toString();
      if (id.length() <= 128
         && quest.label() != null
         && !quest.label().isBlank()
         && quest.label().length() <= 160
         && quest.goal() >= 1
         && quest.goal() <= 100000
         && quest.reward() >= 1
         && quest.reward() <= Progression.threshold(50)) {
         QuestCatalog.Task task = task(QuestCatalog.Activity.CUSTOM, quest.objective().toString(), quest.label(), quest.goal(), 0);
         QuestCatalog.Quest definition = new QuestCatalog.Quest(
            id, Profession.valueOf(quest.role().name().equals("BUILDER") ? "MINER" : quest.role().name()), task, quest.goal(), 0, quest.reward(), 1
         );
         if (data.extensionQuests.putIfAbsent(id, definition) != null) {
            throw new IllegalArgumentException("Duplicate RP quest " + id);
         }
      } else {
         throw new IllegalArgumentException("Invalid add-on quest definition " + id);
      }
   }

   /** Built-in quests pay the configured reward; add-on quests keep the reward they registered. */
   private static int reward(QuestCatalog.Quest quest) {
      return BY_ID.containsKey(quest.id) ? RpConfig.get().questReward() : quest.reward;
   }

   private static QuestCatalog.Quest find(RpData data, String id) {
      QuestCatalog.Quest nativeQuest = BY_ID.get(id);
      if (nativeQuest != null) {
         return nativeQuest;
      }
      QuestCatalog.Quest registered = data.extensionQuests.get(id);
      if (registered == null) {
         registered = CONTENT.get(id);
      }
      return registered == null ? dataPacks.get(id) : registered;
   }

   private QuestCatalog() {
   }

   private static QuestCatalog.Task task(QuestCatalog.Activity action, String detail, String text, int base, int step) {
      return new QuestCatalog.Task(action, detail, text, base, step, null, 0, null, null);
   }

   private static QuestCatalog.Task gated(QuestCatalog.Activity action, String detail, String text, int base, int step, Profession.Stat stat, int minimum) {
      return new QuestCatalog.Task(action, detail, text, base, step, stat, minimum, null, null);
   }

   private static void add(Profession role, QuestCatalog.Task... tasks) {
      ArrayList<QuestCatalog.Quest> quests = new ArrayList<>(100);

      for (int count = 0; count < tasks.length; count++) {
         QuestCatalog.Task task = tasks[count];

         for (int rank = 0; rank < 10; rank++) {
            String id = role.name() + "-" + count + "-" + rank;
            QuestCatalog.Quest quest = new QuestCatalog.Quest(id, role, task, grindGoal(task, rank), rank, 2400, 1);
            quests.add(quest);
            BY_ID.put(id, quest);
         }
      }

      BY_CLASS.put(role, List.copyOf(quests));
   }

   private static int grindGoal(QuestCatalog.Task task, int rank) {
      return switch (task.activity) {
         case STONE -> task.detail.equals("soft") ? 128 + 16 * rank : 256 + 32 * rank;
         case ORE -> {
            String var2 = task.detail;
            switch (var2) {
               case "coal":
                  yield 64 + 8 * rank;
               case "gold":
               case "lapis":
                  yield 24 + 4 * rank;
               default:
                  yield 48 + 8 * rank;
            }
         }
         case WOOD -> 128;
         case CRAFT -> 32 + 4 * rank;
         default -> task.base + task.step * rank;
         case STATION -> task.detail.equals("stonecut") ? 64 + 8 * rank : task.base + task.step * rank;
         case CROP -> 128 + 16 * rank;
         case BREW -> 18 + 3 * rank;
         case FARM -> task.detail.equals("plant") ? 128 + 16 * rank : 8 + rank;
         case COMBAT -> 24 + 4 * rank;
         case TARGET -> 24 + 4 * rank;
         case SURVEY -> 32 + 8 * rank;
         case BUILD -> 128 + 32 * rank;
         case AREA -> 16 + 4 * rank;
      };
   }

   private static void migrateAcceptedGoals(RpData data, QuestCatalog.Board board) {
      if (board.acceptedGoals == null) {
         board.acceptedGoals = new LinkedHashMap<>();

         for (String id : board.accepted.keySet()) {
            QuestCatalog.Quest quest = find(data, id);
            if (quest != null) {
               board.acceptedGoals.put(id, quest.legacyGoal());
            }
         }

         data.mark("quest goals");
      }
   }

   private static int goal(QuestCatalog.Board board, QuestCatalog.Quest quest) {
      return board.acceptedGoals.getOrDefault(quest.id, quest.goal);
   }

   /** Titles and instructions of every built-in quest, for the translation tests. */
   public static Stream<RpText> builtInTexts() {
      return BY_ID.values().stream().flatMap(quest -> Stream.of(quest.task.title(), instructions(quest.task)));
   }

   public static QuestCatalog.Board board(RpData data, RpData.Hero hero, long day) {
      QuestCatalog.Board board = hero.quests;
      if (board.date == day) {
         migrateAcceptedGoals(data, board);
         return board;
      } else {
         board.date = day;
         board.offered.clear();
         board.accepted.clear();
         board.acceptedGoals = new LinkedHashMap<>();
         Random random = new Random(hero.id.getMostSignificantBits() ^ hero.id.getLeastSignificantBits() ^ day);
         List<QuestCatalog.Quest> main = shuffled(data, hero, hero.primary, random);
         List<QuestCatalog.Quest> second = hero.secondary == null ? List.of() : shuffled(data, hero, hero.secondary, random);

         for (int i = 0; i < Math.min(5, main.size()); i++) {
            board.offered.add(main.get(i).id);
         }

         for (int i = 0; i < Math.min(5, second.size()); i++) {
            board.offered.add(second.get(i).id);
         }

         for (QuestCatalog.Quest quest : Stream.concat(main.stream(), second.stream()).toList()) {
            if (board.offered.size() == 10) {
               break;
            }

            if (!board.offered.contains(quest.id)) {
               board.offered.add(quest.id);
            }
         }

         if (board.offered.size() < 10) {
            for (QuestCatalog.Quest quest : BY_CLASS.getOrDefault(hero.primary, List.of())) {
               if (board.offered.size() == 10) {
                  break;
               }

               if (quest.rank <= Math.min(9, 1 + hero.level() / 6) && eligible(hero, quest) && !board.offered.contains(quest.id)) {
                  board.offered.add(quest.id);
               }
            }
         }

         data.mark("daily quest offers");
         return board;
      }
   }

   private static boolean eligible(RpData.Hero hero, QuestCatalog.Quest quest) {
      if (!quest.task.available(hero) || hero.level() < quest.minLevel) {
         return false;
      } else if (quest.task.activity == QuestCatalog.Activity.AREA && hero.level() < 16) {
         return false;
      } else {
         return quest.task.activity == QuestCatalog.Activity.FORGE && quest.task.detail.equals("arrows")
            ? SkillTrees.rank(hero, Profession.ALCHEMIST, 1) >= 22
            : true;
      }
   }

   private static List<QuestCatalog.Quest> shuffled(RpData data, RpData.Hero hero, Profession role, Random random) {
      LinkedHashMap<QuestCatalog.Task, List<QuestCatalog.Quest>> byTask = new LinkedHashMap<>();
      int maxRank = Math.min(9, 1 + hero.level() / 6);

      for (QuestCatalog.Quest quest : BY_CLASS.getOrDefault(role, List.of())) {
         if (quest.rank <= maxRank && eligible(hero, quest)) {
            byTask.computeIfAbsent(quest.task, ignored -> new ArrayList<>()).add(quest);
         }
      }

      ArrayList<QuestCatalog.Quest> result = new ArrayList<>();

      for (List<QuestCatalog.Quest> choices : byTask.values()) {
         result.add(choices.get(random.nextInt(choices.size())));
      }

      extensions(data).filter(custom -> custom.profession == role && hero.level() >= custom.minLevel).forEach(result::add);

      Collections.shuffle(result, random);
      return result;
   }

   public static List<QuestCatalog.Entry> view(RpData data, QuestCatalog.Board board) {
      migrateAcceptedGoals(data, board);
      return board.offered
         .stream()
         .map(
            id -> {
               QuestCatalog.Quest quest = find(data, id);
               if (quest == null) {
                  return null;
               } else {
                  int progress = board.accepted.getOrDefault(id, 0);
                  int goal = goal(board, quest);
                  String requirement = quest.task.stat == null ? ""
                     : RpText.tr("personage.stat.requirement", quest.task.threshold, quest.task.stat.shortText()).encode();
                  return new QuestCatalog.Entry(
                     id,
                     quest.task.title(),
                     quest.profession.name(),
                     progress,
                     goal,
                     board.accepted.containsKey(id),
                     progress >= goal,
                     instructions(quest.task),
                     requirement,
                     Experience.scaledAward(reward(quest))
                  );
               }
            }
         )
         .filter(Objects::nonNull)
         .toList();
   }

   private static RpText instructions(QuestCatalog.Task task) {
      if (task.help != null) {
         return task.help;
      }

      String help = "personage.quest.help.";
      String detail = task.detail;
      return switch (task.activity) {
         case STONE -> RpText.tr(help + (detail.equals("soft") ? "stone.soft" : "stone"));
         case ORE -> RpText.tr(help + "ore", RpText.tr(help + "ore.material." + (switch (detail) {
            case "coal", "lapis", "gold" -> detail;
            default -> "any";
         })));
         case WOOD -> RpText.tr(help + "wood");
         case CRAFT -> RpText.tr(help + (detail.equals("building") ? "craft.building" : "craft"), RpText.tr(help + "craft.items." + (switch (detail) {
            case "arrow", "shield_parts", "building", "food", "book", "glass" -> detail;
            default -> "any";
         })));
         case FORGE -> RpText.tr(help + (switch (detail) {
            case "armor", "weapon", "tool", "apple", "arrows" -> "forge." + detail;
            default -> "forge";
         }));
         case STATION -> RpText.tr(help + (detail.equals("stonecut") ? "station.stonecut" : "station.repair"));
         case CROP -> RpText.tr(help + (switch (detail) {
            case "wheat", "carrots", "potatoes" -> "crop." + detail;
            default -> "crop";
         }));
         case BREW -> RpText.tr(help + (switch (detail) {
            case "base", "effect" -> "brew." + detail;
            default -> "brew";
         }));
         case FARM -> RpText.tr(help + (switch (detail) {
            case "plant", "milk" -> "farm." + detail;
            default -> "farm.shear";
         }));
         case TRADE -> RpText.tr(help + (switch (detail) {
            case "sell", "buy", "wandering" -> "trade." + detail;
            default -> "trade";
         }));
         case MAP -> RpText.tr(help + (switch (detail) {
            case "new", "scale" -> "map." + detail;
            default -> "map.lock";
         }));
         case BANNER -> RpText.tr(help + (detail.equals("craft") ? "banner.craft" : "banner.pattern"));
         case ENCHANT -> RpText.tr(help + (switch (detail) {
            case "table", "anvil" -> "enchant." + detail;
            default -> "enchant.grindstone";
         }));
         case DOCUMENT -> RpText.tr(help + "document");
         case CIVIC -> RpText.tr(help + "civic", RpText.menuKey());
         case COMBAT -> RpText.tr(help + "combat", RpText.tr(help + "combat.attack." + (switch (detail) {
            case "melee", "ranged" -> detail;
            default -> "any";
         })));
         case TARGET -> RpText.tr(help + "target");
         case HORN -> RpText.tr(help + (switch (detail) {
            case "sing", "seek", "feel" -> "horn." + detail;
            default -> "horn";
         }));
         case SURVEY -> RpText.tr(help + "survey");
         case BUILD -> RpText.tr(help + "build");
         case AREA -> RpText.tr(help + "area");
         case KILL, CUSTOM -> task.title();
      };
   }

   public static boolean select(ServerPlayer player, String id, boolean accept) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero == null) {
         return false;
      } else {
         RpData data = RpMod.data(player);
         Experience.Day day = Experience.day(data, player.getUUID());
         QuestCatalog.Board board = board(data, hero, day.date);
         QuestCatalog.Quest quest = find(data, id);
         if (quest != null && board.offered.contains(id)) {
            int progress = board.accepted.getOrDefault(id, -1);
            if (accept) {
               if (progress >= 0 && progress < goal(board, quest)) {
                  return false;
               }

               board.accepted.put(id, 0);
               board.acceptedGoals.put(id, quest.goal);
            } else {
               if (progress < 0 || progress >= goal(board, quest)) {
                  return false;
               }

               board.accepted.remove(id);
               board.acceptedGoals.remove(id);
            }

            data.mark("quest selected");
            RpMod.save(RpMod.server(player));
            RpMod.sync(player, RpText.EMPTY);
            return true;
         } else {
            return false;
         }
      }
   }

   public static void signal(ServerPlayer player, QuestCatalog.Activity action, String detail, int amount) {
      signal(player, action, detail, amount, false);
   }

   /** Counts an activity for add-on quests only. */
   public static void signalExtension(ServerPlayer player, QuestCatalog.Activity action, String detail, int amount) {
      signal(player, action, detail, amount, true);
   }

   private static void signal(ServerPlayer player, QuestCatalog.Activity action, String detail, int amount, boolean extensionOnly) {
      if (amount > 0 && !player.isCreative() && !player.isSpectator()) {
         RpData.Hero hero = RpMod.hero(player);
         if (hero != null) {
            RpData data = RpMod.data(player);
            Experience.Day day = Experience.day(data, player.getUUID());
            if (hero.quests.date == day.date) {
               QuestCatalog.Board board = board(data, hero, day.date);

               for (Map.Entry<String, Integer> active : board.accepted.entrySet()) {
                  QuestCatalog.Quest quest = find(data, active.getKey());
                  if (quest != null && !(extensionOnly && BY_ID.containsKey(quest.id)) && quest.task.matches(action, detail)) {
                     int goal = goal(board, quest);
                     int next = active.getValue() + Math.min(amount, goal - active.getValue());
                     if (active.getValue() < goal) {
                        advance(player, data, hero, day, quest, goal, next);
                     }
                  }
               }
            }
         }
      }
   }

   public static boolean testFinish(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero == null) {
         return false;
      } else {
         RpData data = RpMod.data(player);
         Experience.Day day = Experience.day(data, player.getUUID());
         if (hero.quests.date != day.date) {
            return false;
         } else {
            QuestCatalog.Board board = board(data, hero, day.date);

            for (Map.Entry<String, Integer> active : board.accepted.entrySet()) {
               QuestCatalog.Quest quest = find(data, active.getKey());
               if (quest != null) {
                  int goal = goal(board, quest);
                  if (active.getValue() < goal) {
                     advance(player, data, hero, day, quest, goal, goal);
                     return true;
                  }
               }
            }

            return false;
         }
      }
   }

   private static void advance(ServerPlayer player, RpData data, RpData.Hero hero, Experience.Day day, QuestCatalog.Quest quest, int goal, int progress) {
      hero.quests.accepted.put(quest.id, progress);
      data.mark("quest progress");
      if (progress == goal) {
         day.questsCompleted++;
         int reward = Experience.reward(player, Experience.Source.QUEST, "complete", quest.id, reward(quest));
         int earned = Experience.enqueue(data, player.getUUID(), hero, Experience.Source.QUEST, reward);
         player.sendSystemMessage(Component.translatable("personage.quest.completed", earned));
         RpMod.save(RpMod.server(player));
         RpMod.sync(player, RpText.EMPTY);
      }
   }

   static {
      add(
         Profession.WARRIOR,
         task(QuestCatalog.Activity.COMBAT, "", "personage.quest.warrior.0", 3, 2),
         task(QuestCatalog.Activity.COMBAT, "melee", "personage.quest.warrior.1", 2, 2),
         gated(QuestCatalog.Activity.TARGET, "", "personage.quest.warrior.2", 3, 2, Profession.Stat.AGI, 8),
         gated(QuestCatalog.Activity.COMBAT, "ranged", "personage.quest.warrior.3", 2, 2, Profession.Stat.AGI, 8),
         task(QuestCatalog.Activity.CRAFT, "arrow", "personage.quest.warrior.4", 4, 4),
         task(QuestCatalog.Activity.CRAFT, "shield_parts", "personage.quest.warrior.5", 8, 4),
         task(QuestCatalog.Activity.ORE, "", "personage.quest.warrior.6", 4, 4),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.warrior.7", 12, 8),
         task(QuestCatalog.Activity.SURVEY, "", "personage.quest.warrior.8", 5, 3),
         task(QuestCatalog.Activity.STONE, "", "personage.quest.warrior.9", 28, 16)
      );
      add(
         Profession.SMITH,
         task(QuestCatalog.Activity.FORGE, "", "personage.quest.smith.0", 2, 2),
         task(QuestCatalog.Activity.FORGE, "tool", "personage.quest.smith.1", 2, 1),
         task(QuestCatalog.Activity.FORGE, "weapon", "personage.quest.smith.2", 2, 1),
         task(QuestCatalog.Activity.FORGE, "armor", "personage.quest.smith.3", 2, 1),
         task(QuestCatalog.Activity.STATION, "repair", "personage.quest.smith.4", 1, 1),
         task(QuestCatalog.Activity.ORE, "", "personage.quest.smith.5", 5, 4),
         task(QuestCatalog.Activity.ORE, "coal", "personage.quest.smith.6", 4, 3),
         task(QuestCatalog.Activity.CRAFT, "shield_parts", "personage.quest.smith.7", 8, 4),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.smith.8", 10, 8),
         task(QuestCatalog.Activity.STONE, "", "personage.quest.smith.9", 24, 16)
      );
      add(
         Profession.MINER,
         task(QuestCatalog.Activity.STATION, "stonecut", "personage.quest.miner.0", 6, 4),
         task(QuestCatalog.Activity.AREA, "", "personage.quest.miner.1", 3, 2),
         task(QuestCatalog.Activity.BUILD, "", "personage.quest.miner.2", 14, 12),
         task(QuestCatalog.Activity.STONE, "", "personage.quest.miner.3", 26, 20),
         task(QuestCatalog.Activity.STONE, "soft", "personage.quest.miner.4", 12, 8),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.miner.5", 12, 8),
         task(QuestCatalog.Activity.CRAFT, "building", "personage.quest.miner.6", 8, 6),
         task(QuestCatalog.Activity.SURVEY, "", "personage.quest.miner.7", 5, 4),
         task(QuestCatalog.Activity.ORE, "", "personage.quest.miner.8", 4, 3),
         task(QuestCatalog.Activity.CRAFT, "shield_parts", "personage.quest.miner.9", 8, 4)
      );
      add(
         Profession.FARMER,
         task(QuestCatalog.Activity.CROP, "", "personage.quest.farmer.0", 12, 8),
         task(QuestCatalog.Activity.CROP, "wheat", "personage.quest.farmer.1", 10, 8),
         task(QuestCatalog.Activity.CROP, "carrots", "personage.quest.farmer.2", 8, 7),
         task(QuestCatalog.Activity.CROP, "potatoes", "personage.quest.farmer.3", 8, 7),
         task(QuestCatalog.Activity.FARM, "plant", "personage.quest.farmer.4", 10, 8),
         task(QuestCatalog.Activity.FARM, "milk", "personage.quest.farmer.5", 2, 1),
         task(QuestCatalog.Activity.FARM, "shear", "personage.quest.farmer.6", 2, 1),
         task(QuestCatalog.Activity.CRAFT, "food", "personage.quest.farmer.7", 4, 3),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.farmer.8", 8, 6),
         task(QuestCatalog.Activity.SURVEY, "", "personage.quest.farmer.9", 5, 3)
      );
      add(
         Profession.ENCHANTER,
         task(QuestCatalog.Activity.ENCHANT, "table", "personage.quest.enchanter.0", 1, 1),
         task(QuestCatalog.Activity.ENCHANT, "anvil", "personage.quest.enchanter.1", 1, 1),
         task(QuestCatalog.Activity.ENCHANT, "grindstone", "personage.quest.enchanter.2", 1, 1),
         task(QuestCatalog.Activity.ORE, "lapis", "personage.quest.enchanter.3", 3, 2),
         task(QuestCatalog.Activity.CRAFT, "book", "personage.quest.enchanter.4", 5, 4),
         task(QuestCatalog.Activity.ORE, "", "personage.quest.enchanter.5", 4, 3),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.enchanter.6", 10, 7),
         task(QuestCatalog.Activity.STONE, "", "personage.quest.enchanter.7", 24, 16),
         task(QuestCatalog.Activity.CRAFT, "shield_parts", "personage.quest.enchanter.8", 7, 4),
         task(QuestCatalog.Activity.SURVEY, "", "personage.quest.enchanter.9", 5, 3)
      );
      add(
         Profession.ALCHEMIST,
         task(QuestCatalog.Activity.BREW, "", "personage.quest.alchemist.0", 3, 3),
         task(QuestCatalog.Activity.BREW, "base", "personage.quest.alchemist.1", 3, 2),
         task(QuestCatalog.Activity.BREW, "effect", "personage.quest.alchemist.2", 3, 2),
         task(QuestCatalog.Activity.FORGE, "apple", "personage.quest.alchemist.3", 1, 1),
         task(QuestCatalog.Activity.FORGE, "arrows", "personage.quest.alchemist.4", 1, 1),
         task(QuestCatalog.Activity.STONE, "soft", "personage.quest.alchemist.5", 10, 8),
         task(QuestCatalog.Activity.CRAFT, "glass", "personage.quest.alchemist.6", 4, 3),
         task(QuestCatalog.Activity.ORE, "gold", "personage.quest.alchemist.7", 3, 2),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.alchemist.8", 10, 7),
         task(QuestCatalog.Activity.SURVEY, "", "personage.quest.alchemist.9", 5, 3)
      );
      add(
         Profession.CARTOGRAPHER,
         task(QuestCatalog.Activity.MAP, "new", "personage.quest.cartographer.0", 2, 1),
         task(QuestCatalog.Activity.MAP, "scale", "personage.quest.cartographer.1", 1, 1),
         task(QuestCatalog.Activity.MAP, "lock", "personage.quest.cartographer.2", 1, 1),
         task(QuestCatalog.Activity.BANNER, "craft", "personage.quest.cartographer.3", 2, 1),
         task(QuestCatalog.Activity.BANNER, "pattern", "personage.quest.cartographer.4", 1, 1),
         task(QuestCatalog.Activity.SURVEY, "", "personage.quest.cartographer.5", 6, 4),
         task(QuestCatalog.Activity.CRAFT, "book", "personage.quest.cartographer.6", 6, 4),
         task(QuestCatalog.Activity.STONE, "soft", "personage.quest.cartographer.7", 10, 7),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.cartographer.8", 10, 7),
         task(QuestCatalog.Activity.ORE, "", "personage.quest.cartographer.9", 4, 3)
      );
      add(
         Profession.MERCHANT,
         task(QuestCatalog.Activity.TRADE, "", "personage.quest.merchant.0", 3, 2),
         task(QuestCatalog.Activity.TRADE, "sell", "personage.quest.merchant.1", 3, 2),
         task(QuestCatalog.Activity.TRADE, "buy", "personage.quest.merchant.2", 2, 1),
         task(QuestCatalog.Activity.TRADE, "wandering", "personage.quest.merchant.3", 1, 1),
         task(QuestCatalog.Activity.CRAFT, "food", "personage.quest.merchant.4", 4, 3),
         task(QuestCatalog.Activity.CRAFT, "building", "personage.quest.merchant.5", 6, 4),
         task(QuestCatalog.Activity.SURVEY, "", "personage.quest.merchant.6", 6, 4),
         task(QuestCatalog.Activity.ORE, "", "personage.quest.merchant.7", 4, 3),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.merchant.8", 10, 7),
         task(QuestCatalog.Activity.STONE, "soft", "personage.quest.merchant.9", 12, 8)
      );
      add(
         Profession.NOBLE,
         task(QuestCatalog.Activity.DOCUMENT, "", "personage.quest.noble.0", 1, 1),
         task(QuestCatalog.Activity.CIVIC, "", "personage.quest.noble.1", 1, 1),
         task(QuestCatalog.Activity.CRAFT, "book", "personage.quest.noble.2", 5, 4),
         task(QuestCatalog.Activity.SURVEY, "", "personage.quest.noble.3", 6, 4),
         task(QuestCatalog.Activity.BUILD, "", "personage.quest.noble.4", 14, 12),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.noble.5", 10, 7),
         task(QuestCatalog.Activity.STONE, "", "personage.quest.noble.6", 24, 16),
         task(QuestCatalog.Activity.CRAFT, "building", "personage.quest.noble.7", 7, 5),
         task(QuestCatalog.Activity.CRAFT, "food", "personage.quest.noble.8", 4, 3),
         task(QuestCatalog.Activity.ORE, "", "personage.quest.noble.9", 4, 3)
      );
      add(
         Profession.BARD,
         task(QuestCatalog.Activity.HORN, "", "personage.quest.bard.0", 3, 2),
         task(QuestCatalog.Activity.HORN, "sing", "personage.quest.bard.1", 2, 2),
         task(QuestCatalog.Activity.HORN, "seek", "personage.quest.bard.2", 2, 1),
         task(QuestCatalog.Activity.HORN, "feel", "personage.quest.bard.3", 2, 1),
         task(QuestCatalog.Activity.SURVEY, "", "personage.quest.bard.4", 6, 4),
         task(QuestCatalog.Activity.CRAFT, "food", "personage.quest.bard.5", 4, 3),
         task(QuestCatalog.Activity.CRAFT, "book", "personage.quest.bard.6", 5, 4),
         task(QuestCatalog.Activity.WOOD, "", "personage.quest.bard.7", 10, 7),
         task(QuestCatalog.Activity.CRAFT, "building", "personage.quest.bard.8", 6, 4),
         task(QuestCatalog.Activity.STONE, "", "personage.quest.bard.9", 20, 14)
      );
   }

   public static enum Activity {
      STONE,
      ORE,
      WOOD,
      CRAFT,
      FORGE,
      STATION,
      CROP,
      BREW,
      FARM,
      TRADE,
      MAP,
      BANNER,
      ENCHANT,
      DOCUMENT,
      CIVIC,
      COMBAT,
      TARGET,
      HORN,
      SURVEY,
      BUILD,
      AREA,
      /** Killing a mob; the detail is its entity id. Only add-on quests use it. */
      KILL,
      /** An add-on's own objective, advanced through the API. */
      CUSTOM;

      /** The built-in objective {@code personage:<name>}, or {@code null}. */
      static Activity byName(String name) {
         for (Activity activity : values()) {
            if (activity != CUSTOM && activity.name().toLowerCase(Locale.ROOT).equals(name)) {
               return activity;
            }
         }
         return null;
      }
   }

   public static final class Board {
      long date = Long.MIN_VALUE;
      public List<String> offered = new ArrayList<>();
      Map<String, Integer> accepted = new LinkedHashMap<>();
      Map<String, Integer> acceptedGoals;
   }

   public record Entry(
      String id,
      RpText label,
      String profession,
      int progress,
      int goal,
      boolean accepted,
      boolean complete,
      RpText instructions,
      String requirement,
      int baseReward
   ) {
   }

   public record Quest(String id, Profession profession, QuestCatalog.Task task, int goal, int rank, int reward, int minLevel) {
      int legacyGoal() {
         return this.task.base + this.task.step * this.rank;
      }
   }

   private record Task(QuestCatalog.Activity activity, String detail, String label, int base, int step, Profession.Stat stat, int threshold, RpText name, RpText help) {
      boolean matches(QuestCatalog.Activity action, String subject) {
         if (this.activity != action) {
            return false;
         } else if (!this.detail.isEmpty() && !this.detail.equals(subject)) {
            if (action == QuestCatalog.Activity.CRAFT) {
               switch (subject) {
                  case "planks":
                     if (this.detail.equals("building") || this.detail.equals("shield_parts")) {
                        return true;
                     }
                     break;
                  case "glass_pane":
                     if (this.detail.equals("building") || this.detail.equals("glass")) {
                        return true;
                     }
               }
            }

            return false;
         } else {
            return true;
         }
      }

      /** Built-in titles are translation keys; add-on quests bring their own text. */
      RpText title() {
         if (this.name != null) {
            return this.name;
         }
         return this.activity == QuestCatalog.Activity.CUSTOM ? RpText.literal(this.label) : RpText.tr(this.label);
      }

      boolean available(RpData.Hero hero) {
         return this.stat == null || hero.stat(this.stat) >= this.threshold;
      }
   }
}
