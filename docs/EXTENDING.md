# Extending PersonAGE

Other mods and data packs can add to PersonAGE without changing it:

| What | How | Code needed |
|---|---|---|
| [Daily quests](#daily-quests) | JSON file in a data pack, or Java | no |
| [Character classes](#character-classes) with a skill tree | Java | yes |
| [Menu tabs](#menu-tabs) | Java, client side | yes |
| [Rules, XP, cities and zones](#the-server-api) | Java, server side | yes |

A complete add-on that uses the first three is in this repository and is loaded by the tests:
[ExampleContent](../src/test/java/com/example/personage/ExampleContent.java) (class and quest),
[ExampleTab](../src/test/java/com/example/personage/ExampleTab.java) (menu tab) and its
[resources](../src/test/resources).

## Setting up a mod

Compile against `personage-api-1.2.0+mc26.3.jar` (`gradlew build` puts it in `api/build/libs/`). Only use the
`com.hristrix.personage.api` packages. Everything else is internal and can change in any version.

```groovy
dependencies {
    compileOnly files('libs/personage-api-1.2.0+mc26.3.jar')
}
```

In `fabric.mod.json`, list only the entry points you use:

```json
"entrypoints": {
  "personage:content": ["com.example.personage.ExampleContent"],
  "personage:client_content": ["com.example.personage.ExampleTab"]
},
"depends": {
  "personage_api": ">=1.2.0 <2.0.0"
}
```

Install an add-on with classes or Java quests on **the server and every client**. All ids must use your own namespace,
not `personage`.

## Daily quests

### In a data pack

Create `data/<namespace>/personage/quests/<name>.json`:

```json
{
  "class": "personage:warrior",
  "title": "Thin the horde",
  "description": "Defeat 20 zombies.",
  "objective": "personage:kill",
  "detail": "minecraft:zombie",
  "goal": 20,
  "reward": 2400,
  "min_level": 5
}
```

| Field | Required | Meaning |
|---|---|---|
| `class` | yes | Class that is offered the quest |
| `title` | yes | Plain text or a translation key |
| `description` | no | Plain text or a translation key; the title if left out |
| `objective` | yes | See the table below |
| `detail` | no | Narrows the objective; leave it out to count everything |
| `goal` | yes | 1 to 100000 |
| `reward` | yes | Base XP, before the server's `xpMultiplier` |
| `min_level` | no | Lowest RP level that is offered the quest; 1 if left out |

Files are read when the world starts and on `/reload`. A file with a mistake is skipped, and the server log says which
one and why. With a translation key, players need a resource pack or mod that contains the text.

Class ids are `personage:` followed by `warrior`, `smith`, `miner`, `farmer`, `enchanter`, `alchemist`,
`cartographer`, `merchant`, `noble` (Aristocrat) or `bard`, or the id of an add-on class.

### Objectives

| Objective | Counts | Possible `detail` |
|---|---|---|
| `personage:kill` | Mobs killed | Entity id, such as `minecraft:zombie` |
| `personage:stone` | Natural blocks mined | `soft` (sand, gravel, clay), `hard` |
| `personage:ore` | Natural ore mined | Ore name without `_ore`, such as `coal` or `gold` |
| `personage:wood` | Logs chopped | |
| `personage:area` | Area mining with a hammer or similar tool | |
| `personage:crop` | Ripe crops harvested | Block name, such as `wheat`, `carrots`, `potatoes` |
| `personage:farm` | Farm work | `plant`, `breed`, `milk`, `shear` |
| `personage:craft` | Items crafted | `arrow`, `book`, `building`, `food`, `glass`, `shield_parts` |
| `personage:forge` | Equipment crafted | `armor`, `weapon`, `tool`, `apple`, `arrows` |
| `personage:station` | Workstation use | `repair`, `upgrade`, `stonecut` |
| `personage:brew` | Potions brewed | `base`, `effect` |
| `personage:enchant` | Enchanting | `table`, `anvil`, `grindstone` |
| `personage:trade` | Trades | `buy`, `sell`, `wandering` |
| `personage:map` | Cartography | `new`, `scale`, `lock` |
| `personage:banner` | Banners | `craft`, `pattern` |
| `personage:combat` | Valid combat opponents, each counted once a day | `melee`, `ranged` |
| `personage:target` | Target block hits | |
| `personage:horn` | Goat horns played | `sing`, `seek`, `feel` |
| `personage:document` | Different books of 40 or more characters signed by an Aristocrat | |
| `personage:civic` | City work by an Aristocrat | |
| `personage:survey` | New chunks explored and landmarks visited | |
| `personage:build` | Blocks placed while building | |

These follow the same rules as the built-in quests. Some actions count only once a day, and some need the stats or
class that PersonAGE normally asks for.

Any objective in your own namespace also works, for example `example:pray`. Your mod then reports the progress on the
server:

```java
RpApi.get(server, RpApi.VERSION).progressQuest(player, Identifier.fromNamespaceAndPath("example", "pray"), 1);
```

### In Java

```java
registrar.registerQuest(
   QuestDefinition.builder(Identifier.fromNamespaceAndPath("example", "clear_the_road"), RANGER)
      .title("quest.example.clear_the_road")
      .description("quest.example.clear_the_road.description")
      .objective(Identifier.fromNamespaceAndPath("personage", "kill"), "minecraft:zombie")
      .goal(15)
      .reward(2400)
      .build()
);
```

## Character classes

Implement `PersonageContent` and register the class. It then appears on the character screen, in the skills tab and
in the journal like a built-in one.

```java
public final class ExampleContent implements PersonageContent {
   public static final Identifier RANGER = Identifier.fromNamespaceAndPath("example", "ranger");

   @Override
   public void register(ContentRegistrar registrar) {
      registrar.registerClass(
         CharacterClass.builder(RANGER)
            .description("class.example.ranger.description")
            .icon(Identifier.withDefaultNamespace("spyglass"))
            .stats(RpApi.Stat.AGI, RpApi.Stat.WIT)
            .skills(new SkillTree(sharedSkills, upperPath, lowerPath))
            .build()
      );
   }
}
```

* **Name:** the translation key is `class.<namespace>.<path>`, here `class.example.ranger`.
* **Stats:** the main stat starts at 11, the supporting stat at 5 and the others at 3.
* **Main class only:** call `.mainClassOnly()` to keep it out of the second-class list.
* **Skill tree:** three shared skills, then two paths of five skills each. The last skill of a path is its ultimate.
* **Skill text:** one translation per skill. The first line is the name, the rest the description. Write a literal
  percent sign as `%%`.

**PersonAGE shows the skills and stores the points, but your mod has to give them their effect.** Ask for the rank
wherever the effect belongs:

```java
// Lane 0 is the shared skills, 1 the upper path, 2 the lower path.
int rank = RpApi.get(server, RpApi.VERSION).skillRank(player, ExampleContent.RANGER, 0);
if (rank >= 1) {
   // The first shared skill is active; ranks 1 to 5 belong to it.
}
```

| Ranks | Skill |
|---|---|
| 1–5, 6–10, 11–15 | Shared skills 1 to 3 (lane 0) |
| 16–20, 21–25, 26–30, 31–34 | Path skills 1 to 4 (lane 1 or 2) |
| 35 | Ultimate (lane 1 or 2) |

**Never change a class id after release**, because it is stored in the save file. If the add-on is removed, its
characters still load and keep their class and points until it is installed again. If an add-on's content cannot be
loaded, the game stops at startup and names the mod, so that nobody plays with half of it.

`RpApi.Character.primary()` and `secondary()` are `null` for add-on classes. Use `RpApi.primaryClass` and
`secondaryClass`, which work for every class.

## Menu tabs

Implement `PersonageClientContent` and register a `MenuTab`. It appears after the built-in tabs and uses the same
style:

```java
@Override
public void build(TabCanvas canvas) {
   canvas.text(0, 0, canvas.width(), this.title(), Tone.HEADING);
   canvas.card(0, 14, canvas.width(), 40);
   canvas.text(6, 20, canvas.width() - 12, () -> Component.translatable("tab.example.notes.clicks", this.clicks), Tone.NORMAL);
   canvas.button(6, 32, 100, 16, Component.translatable("tab.example.notes.add"), () -> {
      this.clicks++;
      canvas.rebuild();
   });
}
```

* Positions start at the top left of the tab's own area. Use `canvas.width()` and `canvas.height()`: the area can be
  as small as about 280×160.
* `build` runs again when the window is resized, so keep state in fields.
* Use `add` for your own widgets and `paint` for custom drawing.
* To give the tab its own key, override `keyBinding()` to return `true` and translate `key.<namespace>.<path>`, here
  `key.example.notes`. The key is listed with PersonAGE's own and is unset until the player chooses one. It opens the
  menu on your tab, switches to it, and closes the menu again.
* A tab runs on the client only. Send your own packets if it needs data from the server.
* A tab that throws an error shows a message instead, and the rest of the menu keeps working.

## The server API

`RpApi.get(server, RpApi.VERSION)` gives access to characters, cities, XP, zones and quests of a running world. Call
it on the server thread. `registerRules` lets you change XP rewards, daily caps, item requirements and permissions.
The methods are in [RpApi](../api/src/main/java/com/hristrix/personage/api/RpApi.java).

## Compatibility

Within 1.x, the API only gains methods and never loses any, so a mod built for 1.1 or 1.2 keeps working. New features
raise the middle number: require the version that has what you use.
