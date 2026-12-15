# PersonAGE

**Create a character, choose two classes, and build a life on your server: as a warrior, a smith, a travelling bard or the consul of your own city.**

PersonAGE is a roleplay progression mod for Fabric. Your character has their own name, height, stats, skill trees and RP level, separate from vanilla experience. What you can wield, craft and brew depends on who you are, so players have a reason to rely on each other.

Press **K** in game to open the RP menu. You can change the key, and set keys for skills, city, journal and the Warrior's invisibility talent, in the Controls settings.

## Your character

- Choose an RP name and height, a main class, a secondary class and a starting region.
- Grow four stats: **Strength, Agility, Vitality** and **Wit**.
- Weapons, armour, tools and enchantments can require stats, an RP level or a class. Tooltips show what you need.
- Reach up to **RP level 50**.
- Keep two skill specs and switch between them. By default there is a 2-hour wait between switches.

## Ten classes

Each class has a profession side and a combat or support side, with talents and ultimates.

| Class | What they do |
|---|---|
| **Warrior** | Melee or archery specialist |
| **Smith** | Crafts and repairs gear, and fights as a tank |
| **Miner** | Better mining, and hammer combat |
| **Farmer** | Better harvests and breeding, and fights with a hoe |
| **Enchanter** | Enchanting, and harmful potions in battle |
| **Alchemist** | Brewing, and healing potions |
| **Cartographer** | Maps, fast travel and long-range shots |
| **Merchant** | Villager trade, and summoned Vexes and a Ravager |
| **Aristocrat** | Founds and governs cities, and fights on horseback |
| **Bard** | Heals and strengthens allies with goat horns |

Aristocrat and Bard can only be chosen as a main class.

## Quests and the journal

- Up to ten daily quests are offered, based on your classes. You can complete five per day.
- Earn RP XP from quests, class work, mining and active playtime, then claim it in your journal.

## Cities

- An Aristocrat can found a city, name it, pick its colour and become its **consul**.
- Consuls invite citizens, run polls and can hand over their post.
- Citizens vote in polls and consul elections.

## New items

- **Copper Hammer:** mines a 3×3 area. Crafted from three copper pickaxes and two sticks.
- **Horn of the Vexes** and **Horn of the Ravager:** summoning horns for Merchants who have the right talents.

## Languages

English and Bulgarian. Each player sees the mod in their own Minecraft language, even on the same server. You can add or change translations with a resource pack.

## Installation

- Minecraft Java Edition **26.3**
- **Fabric Loader 0.20.1** or newer
- **Java 25** or newer
- Install the same PersonAGE version on **the server and every client**

Fabric API is included in the jar.

## For server owners

Settings are in `config/personage-server.json`, which is created the first time a world starts. You can change the XP rate, daily reset time, quest rewards, name and height limits, city size, election length and more. Every setting is explained in the file.

Two defaults to check: the time zone is `Europe/Sofia`, and `serverLanguage` is Bulgarian (`bg_bg`). The second one only affects text the server writes itself, such as the message shown to someone who joins without the mod.

Characters and cities are saved in `<world>/personage/characters.json`. Back up your world before every update.

## For mod developers

PersonAGE is built to be extended:

- Add daily quests with a JSON file in a data pack. No code needed.
- Add new character classes with their own skill trees.
- Add your own tabs to the RP menu.
- Read characters, award XP and apply your own rules through the API.

## Feedback

Found a bug or have an idea? Join us on [Discord](https://discord.gg/Gp2z6rt5Pk).

Developed by **Hristrix**.
