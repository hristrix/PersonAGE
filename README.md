# PersonAGE 1.9.2 for Minecraft Java 26.3 (Fabric)

**PersonAGE** (`com.hristrix.personage`) is a separate mod made from the Fabric mod **Minecraft RP IV 1.9.2**
(`mcrpiv`, for Minecraft 1.21.10 / Java 21), ported to **Minecraft Java Edition 26.3** on **Java 25**. It has its own
mod id, item and resource namespace, API id, network channels, config file and save folder, so it shares no data with
RP IV. Gameplay, UI, textures, recipes and the save format are kept as they were in RP IV 1.9.2. All player-facing
text lives in language files: Bulgarian (the original 1.9.2 wording) and English. The main server settings live in a
config file (see "Languages" and "Server configuration"). Apart from that, the
code changes only follow Minecraft and Fabric API changes (see "Port notes").

| | |
|---|---|
| Mod ID / version | `personage` `1.9.2+mc26.3` |
| Bundled API | `personage_api` `1.1.0+mc26.3` (nested jar) |
| Minecraft | 26.3 exactly |
| Java | 25 or newer |
| Fabric Loader | 0.20.1 or newer |
| Fabric API | 0.169.0+26.3, **bundled** in the jar |
| Java package / Maven group | `com.hristrix.personage` / `com.hristrix` |
| Licence | All rights reserved (see `LICENSE`, unchanged from RP IV) |

## Installation

The mod has to be installed on **both the server and every client**. The custom screens, the HUD and the key
binding are client-side, and the server enforces the rules and stores the character data.

1. Install Java 25 or newer.
2. Install Fabric Loader 0.20.1 or newer for Minecraft 26.3. Use the Fabric installer from https://fabricmc.net/use/,
   choosing "Client" for players and "Server" for the dedicated server.
3. Copy `personage-standalone-1.9.2+mc26.3.jar` into the `mods` folder of the client and of the server.

Only that one jar is needed. Fabric API and the PersonAGE API are nested inside it, and Fabric Loader loads them
automatically. If a separate Fabric API jar is also installed, Fabric Loader uses the newer of the two, which is fine.
Do **not** install Minecraft RP IV (`minecraft-rp-iv-*.jar`) next to it: both mods change the same game behaviour.

MoreTools (mod id `moretools`) is optional. If it is present, its tools get the same mining
integration as in 1.9.2. If it is absent, the log shows one harmless line at startup:
`Error loading class: pw/smto/moretools/item/BaseToolItem`.

## Controls

* **K** opens the RP menu: character creation, stats, skill trees, quests and city panel. It can be rebound under
  *Options → Controls → Key Binds → PersonAGE*.
* `/rp` shows your character. Player subcommands: `point`, `passive`, `invis` and the city commands `found`,
  `invite`, `accept`, `leave`, `vote`, `transfer`, `kick`.
* `/rp admin …` (`xp`, `xptest`, `quest`, `retire`, `zone`, `site`, `landmark`, `encounter`) needs operator
  permission level 2, as before.

## Interface

The RP screens (character creation, stats, skill trees, journal and city panel) were rebuilt on one layout
system. They show the same information and offer the same actions as 1.9.2, and they send the same requests to
the server:

* Every screen is divided into separate areas (header, tab column, content, action row, status line), so text,
  buttons and icons cannot overlap. This holds down to the smallest Minecraft window (320×240 GUI pixels).
* All buttons share one style. Tabs and segmented choices (main/second tree, spec I/II, poll choices) show the
  current choice in gold.
* Text that does not fit is cut with "…", and hovering it shows the full text. When the window is narrow, the
  stats tab column shows icons only, and the tab names appear on hover.
* Server messages in the city panel and errors on the character screen have their own line, so they never cover
  other content.
* The journal has XP and Quests tabs, with pages when the list is longer than the window.
* On the smallest windows, the start-zone map on the last character-creation page may be stretched vertically by
  up to 25% so that its markers stay apart.

## Languages

The mod shows its text in each player's **Minecraft language** (*Options → Language*):

* `bg_bg` (Български) is the original 1.9.2 Bulgarian wording, unchanged.
* `en_us` (English) is a new translation. Minecraft also uses it for any language the mod has no file for.

So a player whose game is set to English now sees the RP menus in English, and a player set to Bulgarian sees them
exactly as in 1.9.2. The server sends translation keys, not finished text, so players on the same server can use
different languages.

The texts are in `src/main/resources/assets/personage/lang/`: menus, chat and overlay messages, quest titles and
instructions, skill-tree descriptions, horn and item tooltips, class names, colours and the two merchant horns. The
skill-tree file (`personage-skill-trees.json`) now holds keys such as `personage.skill.warrior.0.4`, not text.

To change a wording without rebuilding, put a resource pack on the clients with
`assets/personage/lang/bg_bg.json` (or another language) containing only the keys you want to override. To add a
language, copy `en_us.json`, translate the values and keep every `%s`; write a literal percent sign as `%%`.

## Server configuration

The server reads **`config/personage-server.json`**. It is created with the 1.9.2 values the first time a world starts,
so an untouched install behaves exactly as before. Each setting has a comment in the file. Restart the server after
editing it. A typo, an unknown setting or an out-of-range value stops the server with a message that names the
setting, so a bad file is never silently ignored. In singleplayer the file is in the game's own `config/` folder.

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
client, so clients need no config file. `serverLanguage` is used only where there is no player language: the quest
labels that the PersonAGE API returns to other mods (Bulgarian by default, as before) and the message shown to a player
who joins without the mod.

The skill and talent numbers (percentages, talent cooldowns, summon limits) are not in the config. They are written
into the skill descriptions, so changing them in one place would make the descriptions wrong.

## Worlds and saved data (read before using an existing world)

All RP data lives in **`<world>/personage/characters.json`**, in the same JSON format as RP IV 1.9.2.

1. **Back up the whole world folder first.** Keep a copy of `personage/characters.json` separately as well.
2. PersonAGE does not read RP IV's `<world>/mcrpiv/characters.json`, and RP IV items (`mcrpiv:copper_hammer`, the
   `mcrpiv:merchant_*` horns) are not PersonAGE items, so a world that used RP IV starts PersonAGE with no characters
   and loses those items. Moving an RP IV world to PersonAGE has not been tested; try it only on a copy.
3. Saves older than schema 2 (from RP IV 0.1.x) are still migrated automatically. The original is kept as
   `personage/characters.pre-0.2.json`.
4. If `characters.json` cannot be read, the server stops with "Invalid RP save" and does not overwrite the file.
   Restore it from the backup.
5. Use the same PersonAGE build on the server and every client. Its network channels (`personage:request_v5`,
   `personage:state_v5`, `personage:city_193`) are checked on join, so a mismatched client is turned away with a clear
   message instead of misreading data.
6. City notices waiting for offline players are saved as translation keys (`personage-text:{...}`), so they appear in
   the reader's language.

## Building from source

Requirements: JDK 25 and an internet connection on the first build, which downloads Gradle 9.6.1, Minecraft 26.3,
Fabric Loom and the dependencies. Later builds can use `--offline`.

```
# Windows
gradlew.bat build
# Linux / macOS
./gradlew build
```

Outputs:

* `build/libs/personage-standalone-1.9.2+mc26.3.jar` is the mod to install. It contains Fabric API and the API mod.
* `build/libs/personage-standalone-1.9.2+mc26.3-sources.jar` contains the mod sources.
* `api/build/libs/personage-api-1.1.0+mc26.3.jar` is the API on its own, for mods that compile against it.

`gradlew build` also runs the automated tests (`test` on the client side, `testServer` on the dedicated-server side).
These tests need no world and no EULA.

The client game test in `src/gametest` opens a Minecraft window. It plays through the RP screens in singleplayer
and against a dedicated server. It starts worlds, so it only runs after you accept the
[Minecraft EULA](https://aka.ms/MinecraftEULA) explicitly:

```
gradlew runClientGameTest -PacceptMinecraftEula=true
```

Screenshots are written to `build/run/clientGameTest/screenshots`. Development launches: `gradlew runClient`,
`gradlew runServer`. `runServer` only starts a world after you accept the EULA in `run/eula.txt`.

Project layout:

* `src/main/java/com/hristrix/personage` is the mod: `RpMod` (server entrypoint), `RpApiProvider` (API entrypoint),
  `mixin/` (65 mixins).
* `src/main/java/com/hristrix/personage/client` contains the client entrypoint `RpClient` and the screens. The
  screen layout uses `Rect`/`Cut`/`Flow` to divide space, `Ui` to draw and check it, and `RpButton` for buttons.
  The screens have a few test hooks (`showForAudit`, `layoutIssues`, …) that only the game test calls.
* `api/` is the `personage_api` mod (`com.hristrix.personage.api.RpApi`, `com.hristrix.personage.api.DungeonXpApi`).
  It is a separate, nested jar so that other mods can depend on `personage_api` 1.1.x.
* `src/test/java` holds the Fabric Loader JUnit tests; `src/gametest` holds the client game test.

## For mods using the PersonAGE API

Mods use the API through mod id `personage_api` (version line 1.1.x), package `com.hristrix.personage.api` and the
`personage:api` entrypoint. A mod written for the RP IV API (`mcrpiv_api`, package `bg.mcrp.api`) must switch to these names and be
recompiled for 26.3, because Minecraft renamed `ResourceLocation` to `Identifier` and it appears in
`DungeonXpApi.register(...)` and in the API records. The API's classes and methods are otherwise the same as RP IV API
1.1.

## Port notes

The RP IV 1.9.2 jar was decompiled and remapped to Mojang names, then updated for 26.3. The main changes are listed
here; none of them changes gameplay.

* Name: the Java package `bg.mcrp` became `com.hristrix.personage`, and the mod id `mcrpiv` became `personage`
  (likewise the API id, item and resource namespace, translation keys, mixin config, network channels, config file,
  save folder and jar names). Class names and behaviour are unchanged.

* Renames: `ResourceLocation` → `Identifier`, `GuiGraphics` → `GuiGraphicsExtractor` (render → extract methods),
  screens through `minecraft.gui`, `EntityType` constants → `EntityTypes`, status messages →
  `sendSystemMessage`/`sendOverlayMessage`, permission level 2 → `Permissions.COMMANDS_GAMEMASTER`.
* Brewing: `PotionBrewing` was replaced by brewing recipes. The automation and Alchemist passives now look up
  `RecipeType.BREWING`. The brew time passive still changes the 400-tick base, which vanilla now divides by the
  fuel speed multiplier.
* Text input: `EditBox.setFilter` no longer exists. `NumericEditBox` restores the original filters: height takes up
  to 3 digits and city number fields up to 5. Invalid input is rejected whole, as before.
* City colours: the colour wheel uses `TextColor`, with the same 16 colours, order and stored names (`"dark_aqua"`
  etc.), so existing cities keep their colours.
* Shields: `AxeItem` no longer exists, so "axe disables shield" checks the `#minecraft:axes` item tag.
* Text and settings: every Bulgarian string in the code, the skill-tree file and the two horn instruments was moved
  to `bg_bg.json` unchanged, with an English translation in `en_us.json`. Classes now travel between server and
  client by their internal name (`WARRIOR`, …), not by their Bulgarian label. The constants listed under "Server
  configuration" now come from `config/personage-server.json`.
* Mixins: all 65 were re-targeted to 26.3 method names and signatures. Selected cases: the horn cooldown HUD hooks
  `Hud.extractSlot`; the Thorns hook targets the victim-armour lambda in
  `EnchantmentHelper.doPostAttackEffectsWithItemSourceOnBreak`; block drops accept `ItemInstance` (an
  `ItemStackTemplate` passed by another mod still gets the Miner fortune passive).

## Test results (26.3, Fabric Loader 0.20.1, Java 25)

Automated tests, all passing:

| Test | Client side | Server side |
|---|---|---|
| All 65 mixins applied to their real 26.3 targets (every injector is `require = 1`; MoreTools skipped because it is optional) | 65/65 | 61/61 (the 4 client mixins don't apply) |
| `personage_api` loads as a separate mod, version 1.1.0+mc26.3, matches `>=1.0.0 <2.0.0`; `personage:api` provider found; Fabric API present | pass | pass |
| `characters.json`: empty start, round trip (Cyrillic, heroes, cities, zones), atomic write, schema-1 migration and backup, corrupt file left untouched | pass | pass |
| Level curve (golden values and consistency up to level 50) | pass | pass |
| City colour names, values and order identical to 1.9.2 and accepted by the server | pass | n/a |
| Translations: `bg_bg` and `en_us` have the same 724 keys with the same placeholders, no lone `%`; every key used in the Java sources, the skill trees and the quest catalogue exists; Bulgarian output is identical to the 1.9.2 text; saved city notices encode/decode, and old plain-text notices still read | pass | pass |
| `personage-server.json`: defaults equal the 1.9.2 constants; written file reads back the same; edited values are used and missing ones default; typos, out-of-range values, min > max, unknown time zones and missing languages are rejected | pass | pass |

As a check that the mixin test is meaningful, breaking one injection point on purpose made it fail with Mixin's
"Critical injection failure".

Runtime runs (the EULA was accepted for these local test runs only). All of them, and the automated tests above,
were repeated on the PersonAGE build after the rename:

* **Standalone jar on a production Fabric server.** This was a plain Fabric server with only this jar in
  `mods/` and no separate Fabric API or RP API, not a development environment. 45 mods resolve, including the
  nested `fabric-api 0.169.0+26.3` and `personage_api 1.1.0+mc26.3`. A new world generates with the `personage`
  datapack enabled and no errors.
  * `personage:copper_hammer` and goat horns with `personage:merchant_vex` / `personage:merchant_ravager` resolve from
    the live registries. A made-up instrument id is rejected, which shows the lookup is real. They are still
    there after a restart.
  * A schema-1 `characters.json` placed in the world is loaded on startup, migrated (Archer → Warrior + ranged,
    Builder → Miner, removed stats dropped) and backed up to `characters.pre-0.2.json`. It is saved as schema 2
    on shutdown, with the Cyrillic text intact.
  * Server configuration: the first start writes `config/personage-server.json` with defaults and comments. After
    changing `xpMultiplier` the server logs `Loaded .\config\personage-server.json` and starts normally. With
    `"dayResetHour": 24` it refuses to start and says `Invalid .\config\personage-server.json: dayResetHour must be
    between 0 and 23, got 24`.
* **Client game test** (`runClientGameTest`, development environment, real window, mouse clicks and key presses).
  The singleplayer part runs with the game language set to Bulgarian and clicks the Bulgarian labels; the game
  then switches to English and the dedicated-server part clicks the English labels:
  * Language: in Bulgarian the dossier title and a percent value render as in 1.9.2; in English the same screen
    shows the English text.
  * Singleplayer: the character screen opens on join. The Cyrillic name is typed and the class chosen (Noble)
    with the mouse.
  * Height field: select-all + typing `1a8x05` gives `180`, pasting `17z` is rejected as a whole, pasting
    `172` replaces the selection, and Backspace + `9` gives `179`. The server stores
    `Иван Тестов | 179 | NOBLE | MINER`.
  * K opens the RP menu, and the combat, skills, journal/quests and city tabs all render. A city (`Пловдив`) is
    founded with the colour wheel and stored as `gold`. The poll "minutes" field keeps 5 digits
    (`12a34567` → `12345`). The Copper Hammer and horn render in the hotbar, and `characters.json` is written
    when the world closes.
  * Dedicated server over a real network connection: the character screen arrives and a character is created
    through the English UI (`Мария | 175 | WARRIOR | MINER` stored on the server). Quest titles sent by the
    server appear in English on this client.
  * Layout check: at four window sizes (GUI 320×240, 427×240, 550×310 and 534×300), in Bulgarian and in English,
    the test opens every page of the character screen, every stats tab (for every class as primary, and both skill
    trees) and all 14 city-panel pages. It uses long worst-case data: long names, cities, quests and server
    messages, full and empty lists, and both open and closed polls. On each page it checks that no two texts,
    icons or buttons overlap and that nothing extends outside the window. The result was 0 problems in every case.
  * The screenshots were checked by eye at 320×240 and 550×310 in both languages: frames, text, icons, colour
    wheel, start-zone map and city panel all draw correctly. In the English screenshots, the vanilla "chat messages
    can't be verified" and social-interactions notices appear over the top right corner; these come from the game
    when joining a dedicated server, not from this mod.
* Textures and recipes are byte-identical to 1.9.2. The language files, skill trees and the two horn instruments
  changed only to hold translation keys (the Bulgarian wording is the 1.9.2 wording); all JSON formats match
  the vanilla 26.3 formats.

Note on the client game test: Fabric's 26.3 test input sends key events without modifier keys, so Ctrl+A / Ctrl+V
cannot be pressed through it. The test sends those two shortcuts as real `KeyEvent`s to the focused screen
instead. It sends the Latin letter directly, so the test works whatever keyboard layout Windows is using (for
example Cyrillic). A vanilla text field behaves the same way under that method, which confirms the method itself is sound. On Windows the clipboard can
be briefly locked by another program, so the test retries setting it before pasting.

### Not yet verified

These need people playing, or a longer play session:

* Most gameplay systems were not played through: combat, mining, brewing and crafting passives, quest progress,
  summons and horn use (including the horn cooldown overlay), the Copper Hammer's 3×3 mining, and name tags and
  heights as other players see them. Their mixins are proven to apply to the right 26.3 methods, and the code
  changes in them are limited to Minecraft API renames, but they have not been exercised in play.
* Several clients on one server at once, and the dungeon-mod integration through the API (that mod must be
  ported to 26.3 first).
* Using a real existing world, including one that ran RP IV. Only synthetic saves were tested, so follow "Worlds
  and saved data" above.