# PersonAGE

A roleplay mod for **Minecraft Java Edition 26.3** (Fabric), made by **Hristrix**.

PersonAGE gives every player an RP character with a class, stats, skill trees and talents, daily quests and RP XP,
and lets players found and run cities with consuls, elections and polls. It also adds the Copper Hammer and two
merchant horns.

## Contents

1. [At a glance](#at-a-glance)
2. [Installation](#installation)
3. [Playing](#playing)
4. [Languages](#languages)
5. [Server configuration](#server-configuration)
6. [Worlds and saved data](#worlds-and-saved-data)
7. [PersonAGE API (for other mods)](#personage-api-for-other-mods)
8. [Building from source](#building-from-source)
9. [Project layout](#project-layout)
10. [Testing](#testing)
11. [Technical notes](#technical-notes)

## At a glance

| | |
|---|---|
| Author | Hristrix |
| Mod ID / version | `personage` `1.9.2+mc26.3` |
| Bundled API | `personage_api` `1.2.0+mc26.3` (nested jar) |
| Minecraft | 26.3 exactly |
| Java | 25 or newer |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.169.0+26.3, **bundled** in the jar |
| Java package / Maven group | `com.hristrix.personage` / `com.hristrix` |
| Licence | All rights reserved (see `LICENSE`) |

## Installation

The mod has to be installed on **both the server and every client**. The screens, the HUD and the key binding are
client-side; the server enforces the rules and stores the character data.

1. Install Java 25 or newer.
2. Install Fabric Loader 0.20.1 or newer for Minecraft 26.3 with the installer from https://fabricmc.net/use/
   ("Client" for players, "Server" for a dedicated server).
3. Copy `personage-standalone-1.9.2+mc26.3.jar` into the `mods` folder of every client and of the server.

That one jar is all you need: Fabric API and the PersonAGE API are nested inside it and loaded automatically. If a
separate Fabric API jar is also installed, Fabric Loader uses the newer of the two.

**Optional:** MoreTools (`moretools`). When it is present, its tools get the same mining integration as vanilla
tools. When it is absent, the log shows one harmless line at startup:
`Error loading class: pw/smto/moretools/item/BaseToolItem`.

## Playing

### Controls and commands

* **K** opens and closes the RP menu: character creation, stats, skill trees, journal and city panel.
* Every key is a normal key binding under *Options → Controls → Key Binds → PersonAGE*, and the menu shows the key you
  chose. All keys except the menu key are unset until you choose one.
* *Open skills*, *Open city* and *Open journal* open the menu on that tab. With the menu open they switch tabs, and
  pressing the key of the current tab closes the menu.
* *Warrior invisibility on/off* does the same as `/rp passive invis`: it switches the Warrior's automatic
  invisibility talent on or off.
* `/rp` shows your character. Player subcommands: `point`, `passive invis`, and `city` with `found`,
  `invite`, `accept`, `leave`, `vote`, `transfer`, `kick`.
* `/rp admin …` (`xp`, `xptest`, `quest`, `retire`, `zone`, `site`, `landmark`, `encounter`) needs operator
  permission level 2.

### Interface

All RP screens share one layout system:

* The Forged Ledger theme uses a copper frame, recessed panels, gold selections and a distinct ivory keyboard-focus
  outline. Larger windows show a persistent skill description, larger stat totals and a save-and-close footer.
* Each screen is split into fixed areas (header, tab column, content, action row, status line), so text, buttons
  and icons never overlap, down to the smallest Minecraft window (320×240 GUI pixels).
* All buttons share one style. Tabs and segmented choices (main/second tree, spec I/II, poll choices) show the
  current choice in gold.
* Text that does not fit is shortened with "…"; hover it to see the full text. In a narrow window the stats tab
  column shows icons only, with the tab names on hover.
* Server messages in the city panel and errors on the character screen have their own line.
* The journal has XP and Quests tabs, with pages when a list is longer than the window.
* In the smallest windows, the start-zone map on the last character-creation page may be stretched vertically by up
  to 25% so that its markers stay apart.

## Languages

Text is shown in each player's **Minecraft language** (*Options → Language*):

* `bg_bg` (Български): the original wording.
* `en_us` (English): also used for any language the mod has no file for.

The server sends translation keys rather than finished text, so players on the same server can use different
languages.

Equipment actions, stat abbreviations and summaries, compass directions, and admin-command feedback also use
translation keys. Horn and summoned-mob names reuse Minecraft's translations. Quest stat requirements keep their
translation keys across the network; older plain-text requirements remain readable.

All texts are in `src/main/resources/assets/personage/lang/`: menus, chat and overlay messages, quests, skill-tree
descriptions, tooltips, class names, colours and the merchant horns. The skill-tree file
(`personage-skill-trees.json`) holds keys such as `personage.skill.warrior.0.4`, not text.

* **Change a wording without rebuilding:** give clients a resource pack with `assets/personage/lang/bg_bg.json` (or
  another language) containing only the keys you want to override.
* **Add a language:** copy `en_us.json`, translate the values and keep every `%s`. Write a literal percent sign as
  `%%`.

## Server configuration

The server reads **`config/personage-server.json`**. It is created with the default values the first time a world
starts, and each setting has a comment in the file. Restart the server after editing it. A typo, an unknown setting
or an out-of-range value stops the server with a message naming the setting, so a bad file is never silently
ignored. In singleplayer the file is in the game's own `config/` folder.

| Setting | Default | Meaning |
|---|---|---|
| `xpMultiplier` | 3 | Every RP XP reward is multiplied by this |
| `timeZone` | `Europe/Sofia` | Time zone of the RP day and of the dates in the city panel |
| `dayResetHour` | 4 | Hour (0–23) when daily quests, marks and playtime reset |
| `playtimeRewardIntervalSeconds` | 90 | Seconds of active play per playtime reward |
| `playtimeReward` | 19 | Base XP per playtime reward (before the multiplier) |
| `idleAfterSeconds` | 40 | No action for this long counts as AFK |
| `starterBonusMaxLevel` | 30 | Characters below this level get the starter XP bonus |
| `questReward` | 2400 | Base XP of a built-in daily quest (add-on quests keep their own) |
| `characterNameMinLength` / `characterNameMaxLength` | 3 / 28 | Allowed length of RP names (also used for city names) |
| `characterMinHeight` / `characterMaxHeight` | 160 / 200 | Allowed character height in cm |
| `characterDefaultHeight` | 175 | Height pre-filled on the character screen |
| `specSwitchCooldownMinutes` | 120 | Wait between two talent spec switches |
| `cityBaseCapacity` | 5 | City places before the consul's Aristocrat talent bonus |
| `cityInviteRange` | 20 | Blocks within which a consul can invite or hand over the post |
| `consulTransferSeconds` | 120 | Time to accept an offered consul post |
| `consulElectionHours` | 24 | Length of a consul election |
| `combatTagSeconds` | 15 | How long a player stays "in combat" after a hit |
| `spawnSearchRadius` | 6000 | How far from a start zone's centre a safe spawn may be |
| `serverLanguage` | `bg_bg` | Language for text the server writes itself (see below) |

The settings the screens need (name and height limits, invite range, time zone, XP multiplier) are sent to every
client, so clients need no config file. `serverLanguage` is used only where there is no player language: quest
labels returned to other mods through the API, and the message shown to a player who joins without the mod.

Skill and talent numbers (percentages, cooldowns, summon limits) are not configurable, because they are written into
the skill descriptions.

## Worlds and saved data

All RP data lives in **`<world>/personage/characters.json`**.

1. **Back up the world folder** before updating the mod, and keep a separate copy of `personage/characters.json`.
2. Saves in the old schema 1 format are migrated automatically on load; the original is kept as
   `personage/characters.pre-0.2.json`.
3. If `characters.json` cannot be read, the server stops with "Invalid RP save" and leaves the file untouched.
   Restore it from your backup.
4. Use the same PersonAGE build on the server and every client. The network channels (`personage:request_v5`,
   `personage:state_v5`, `personage:city_193`) are checked on join, and a mismatched client is turned away with a
   clear message.
5. City notices for offline players are saved as translation keys (`personage-text:{...}`), so they appear in the
   reader's language.

## PersonAGE API (for other mods)

PersonAGE can be extended without changing it. **[docs/EXTENDING.md](docs/EXTENDING.md)** is the full guide.

| Add | How |
|---|---|
| Daily quests | JSON in a data pack (`data/<namespace>/personage/quests/`), or Java |
| Character classes with a skill tree | entrypoint `personage:content` |
| Tabs in the RP menu | entrypoint `personage:client_content` |
| Own rules, XP, zones, quest progress | `RpApi` on the server |

The API is a separate nested mod, `personage_api` (package `com.hristrix.personage.api`), so mods can depend on it
without depending on the full mod. Declare `>=1.2.0 <2.0.0` for the features above. Mods made for 1.1 keep working.

## Building from source

Requirements: JDK 25, and an internet connection for the first build (it downloads Gradle 9.6.1, Minecraft 26.3,
Fabric Loom and the dependencies). Later builds can use `--offline`.

```
# Windows
gradlew.bat build
# Linux / macOS
./gradlew build
```

| Output | Contents |
|---|---|
| `build/libs/personage-standalone-1.9.2+mc26.3.jar` | The mod to install (includes Fabric API and the API mod) |
| `build/libs/personage-standalone-1.9.2+mc26.3-sources.jar` | Mod sources |
| `api/build/libs/personage-api-1.2.0+mc26.3.jar` | The API alone, for mods that compile against it |

Development launches: `gradlew runClient` and `gradlew runServer` (`runServer` starts a world only after you accept
the EULA in `run/eula.txt`).

## Project layout

```
api/                                     personage_api mod: RpApi, content/ (classes, quests), client/ (menu tabs)
docs/EXTENDING.md                        guide for add-on authors
src/main/java/com/hristrix/personage/    the mod
  RpMod                                  server entrypoint
  ability/                               passive talents, potions, horns
  character/                             classes, skill trees, XP and levels, start zones
  city/                                  cities, elections, polls
  client/                                client entrypoint (RpClient), key bindings (RpKeys)
    screen/                              character screen, RP menu, city panel
    ui/                                  theme, layout and widgets, add-on tabs
  command/                               /rp
  content/                               loads add-on classes and quests, and data pack quests
  data/                                  save file and server settings
  gameplay/                              item rules, XP actions, automation
  integration/                           the API implementation and the dungeon bridge
  mixin/                                 65 mixins
  network/                               packets
  quest/                                 quest catalogue and daily board
  text/                                  translatable text
src/main/resources/assets/personage/     items, models, textures, lang files
src/test/java/com/example/personage/     example add-on, loaded by the tests
src/test/java/com/hristrix/personage/    Fabric Loader JUnit tests
src/gametest/                            client game test
```

The screens divide space with `Rect`/`Cut`/`Flow`, draw and check with `Ui`, and use `RpButton` for buttons. A few
test hooks (`showForAudit`, `layoutIssues`, …) are called only by the game test.

## Testing

### Automated tests

`gradlew build` runs them: `test` on the client side and `testServer` on the dedicated-server side. They need no
world and no EULA. All pass on 26.3 with Fabric Loader 0.20.1 and Java 25:

| Test | Client | Server |
|---|---|---|
| All 65 mixins apply to their 26.3 targets (every injector is `require = 1`; MoreTools skipped as optional) | 65/65 | 61/61 (4 are client-only) |
| `personage_api` loads as a separate mod at 1.2.0+mc26.3; `personage:api` provider found; Fabric API present | pass | pass |
| `characters.json`: empty start, round trip (Cyrillic, heroes, cities, zones), atomic write, schema-1 migration and backup, corrupt file left untouched | pass | pass |
| Level curve (golden values and consistency up to level 50) | pass | pass |
| City colour names, values and order accepted by the server | pass | n/a |
| Translations: `bg_bg` and `en_us` have the same 823 keys and placeholders, no lone `%`; every key used in code, skill trees and quests exists; city notices and quest requirements retain translation keys | pass | pass |
| Example add-on: class, quest and data pack quest load; a character with an add-on class is saved, and kept if the add-on is removed; invalid content is rejected with a reason | pass | pass |
| Example add-on: menu tab and its key binding are found, a duplicate is refused | pass | n/a |
| `personage-server.json`: defaults, write/read round trip, edited and missing values, rejection of typos, out-of-range values, min > max, unknown time zones and missing languages | pass | pass |

### Client game test

```
gradlew runClientGameTest -PacceptMinecraftEula=true
```

Opens a real Minecraft window and plays through the RP screens in singleplayer (in Bulgarian) and against a
dedicated server (in English). It starts worlds, so it runs only after you accept the
[Minecraft EULA](https://aka.ms/MinecraftEULA) explicitly. Screenshots go to
`build/run/clientGameTest/screenshots`.

It covers character creation, numeric field input (typing and pasting), every RP menu tab, founding a city, all 16
city colours and arrow-key wraparound, skill draft investment/refund by mouse and wheel, keyboard investment,
K-to-close and footer-button server commits, protection of committed points, items in the hotbar, saving on world close, and a
layout check: at four window sizes (320×240, 427×240, 550×310,
534×300) and in both languages it opens every page with worst-case data and checks that nothing overlaps or leaves
the window. Last run: 0 problems.

Fabric's 26.3 test input sends keys without modifiers, so the test sends Ctrl+A / Ctrl+V as real `KeyEvent`s to the
focused screen, using the Latin letter so it works with any keyboard layout. It retries setting the clipboard,
which Windows can briefly lock.

### Not yet verified

* Most gameplay systems in real play: combat, mining, brewing and crafting passives, quest progress, summons, horn
  use and its cooldown overlay, the Copper Hammer's 3×3 mining, and name tags and heights as other players see them.
  Their mixins are proven to apply, but they have not been played through.
* Several clients on one server at once, and the dungeon-mod integration through the API.
* Long-running real worlds; only synthetic saves were tested, so keep backups (see
  [Worlds and saved data](#worlds-and-saved-data)).

## Technical notes

* **Brewing:** the automation and Alchemist passives look up `RecipeType.BREWING`. The brew-time passive changes
  the 400-tick base, which vanilla divides by the fuel speed multiplier.
* **Numeric fields:** `NumericEditBox` filters input: height takes up to 3 digits and city number fields up to 5.
  Invalid input is rejected whole.
* **City colours:** the colour wheel uses `TextColor` with 16 colours, stored by name (`"dark_aqua"` etc.).
* **Shields:** "axe disables shield" checks the `#minecraft:axes` item tag.
* **Classes** travel between server and client by internal name (`WARRIOR`, …), not by display label.
* **Mixins:** the horn cooldown HUD hooks `Hud.extractSlot`; the Thorns hook targets the victim-armour lambda in
  `EnchantmentHelper.doPostAttackEffectsWithItemSourceOnBreak`; block drops accept `ItemInstance`, so an
  `ItemStackTemplate` passed by another mod still gets the Miner fortune passive.
