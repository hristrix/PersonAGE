# PersonAGE — The Forged Ledger

An interactive GUI and frame concept based on the existing native PersonAGE interface. Open **[index.html](index.html)** directly in a browser. It works offline and needs no install or build. The matching native implementation is now in `src/main/java/com/hristrix/personage/client/`; the browser remains an independent preview with sample data.

Start with **[the skills preview](previews/01-skills.png)**. Additional captures show [combat](previews/02-combat.png), [city](previews/03-city.png), [journal](previews/04-journal.png), [creation](previews/05-creation.png), [a compact browser layout](previews/06-compact-browser.png), and [Bulgarian skill content](previews/07-bulgarian-skills.png).

## Direction

Keep the native leather dossier identity and Minecraft item language. Give the frame a stepped copper rim, larger corner fittings, a recessed inner edge, and restrained stitching. Use warm ivory for reading, gold for selection and important actions, sage for available progression, and muted red for destructive actions. The slight olive cast separates panel depth from the copper frame.

The header separates character identity from level and XP. Navigation has an unmistakable selected edge. Skill paths sit on an inset surface; a persistent description below the tree makes inspection easier when space permits. Stat totals have stronger hierarchy and explicit base/allocated values. City actions are grouped by purpose, with departure and disbanding below a divider. Journal entries retain actions alongside their progress and rewards.

This is a concept, not evidence that the native implementation is already better. “No downgrade” is the implementation acceptance condition below.

## What was inspected

The study used `RpTheme`, `RpButton`, `StatsScreen`, `CharacterScreen`, `CityPanel`, `SkillIcons`, `SkillTrees`, `Profession`, `SpawnZone`, and `LayoutAudit`, plus the English/Bulgarian catalogs and existing game-test screenshots at 550×310 and 320×240 GUI pixels. Baseline screenshots can be expanded inside the browser preview. Their chat-verification and social-interaction notifications are Minecraft overlays, not PersonAGE controls or a theme defect.

The native design already supplies fixed layout regions, ellipsis with full-text tooltips, icon-only narrow navigation, explicit status rows, pagination, and coherent button states. These remain requirements. The proposed changes address the similarly weighted brown surfaces, large unused regions, small corner details, and the need to inspect skill effects by tooltip alone on wide screens.

## Frame and theme specification

| Element | Proposed native treatment |
| --- | --- |
| Outer silhouette | Square, pixel-aligned copper frame; no rounded web-style cards |
| Rim | 1 GUI px shadow, 1 px dark outline, 1 px copper highlight, 1 px inner shadow; fit within current frame insets |
| Corners | 7×7 GUI px fittings with 1 px highlight and a recessed centre; remain outside content bounds |
| Stitching | 1 px marks at a 5 px cadence along top/bottom; decorative only |
| Header | Slightly lighter leather, thin copper divider, native item crest |
| Content | Solid dark background behind text; optional low-contrast texture elsewhere |
| Cards | Single thin border; lighter inset fill; avoid gold borders on every idle control |
| Selected tab | Gold left edge, selected fill, unchanged icon and readable label |
| Keyboard focus | Separate ivory outline, visible on selected and unselected controls |
| Skills | Existing item icons and rank pips; clear locked, available, invested, and draft states; ultimate has a second rim |
| Typography | Native Minecraft font at its current readable scale in the game. Browser serif headings are a concept treatment, not a requirement to replace the native font |

| Token | Colour | Purpose |
| --- | --- | --- |
| Ink | `#171816` | Deep inset and shadow |
| Leather | `#24231F` | Main content |
| Panel | `#2D2B24` | Raised content groups |
| Line | `#575044` | Quiet dividers |
| Copper | `#B08558` | Frame and control outlines |
| Gold | `#E4BD76` | Selected state and principal action |
| Paper | `#EFE6D2` | Primary text |
| Muted | `#B4AD9C` | Secondary text |
| Green | `#99C6AD` | Available / positive state |
| Red | `#E5A292` | Destructive state |

Use the existing `GuiGraphicsExtractor` primitives and `Rect`/`Cut`/`Flow` layout. Frame drawing should remain a shared `RpTheme` concern. Native gradients, new fonts, animated effects, and high-resolution textures are unnecessary to deliver this direction. Keep ornamentation outside hit targets and do not use colour as the only state cue.

## No-downgrade acceptance conditions

| Area | Preserve in a native implementation |
| --- | --- |
| Character header | Full RP identity, level, both classes, height, numeric XP and meter; max-level presentation |
| Combat | STR/AGI/VIT/WIT, total/base/allocated breakdown, remaining points, allocation cap, draft-only undo, save-on-close |
| Skills | All ten class trees, shared and both branch lanes, all 13 standard nodes, Bard exceptions, native item mappings, rank pips, requirements, full effects, summon timers, primary/secondary gating |
| Input | Left-click/Enter to invest, right-click to refund new points, wheel allocation, keyboard focus/narration, K/Escape close-and-save |
| Specializations | Both specs, active marker, confirm-points prerequisite, server-controlled cooldown and activation |
| City | No-city/founding/invitation states; consul/citizen permissions; nearby invites; population, kicks, pending invitations and history; name and all 16 colours; transfer; abdication; leave/disband confirmations; votes, polls, archive, results and elections |
| Journal | XP-source rows with earned/limit/remaining values, claim/no-XP actions, starter bonus, active/paused playtime, dungeon/totem status; quest accept/abandon/done/repeat, complete descriptions and requirements, counters, paging, second-class entry point |
| Creation | Identity validation from server limits; all classes and descriptions; legal secondary combinations; Warrior melee/ranged starting profile; back/next; all 18 zone markers and atlas choices; final review; second-class-only flow |
| Feedback | Reserved status/error regions, pending and disabled controls, server errors and waiting states; no text over controls |
| Languages | All native English and Bulgarian text/placeholder behavior; longest names and tooltips; no smaller font to force translations to fit |
| Performance | No per-frame asset loading, no new network requests, no animation dependency; reuse native item rendering |

The browser prototype demonstrates the visual treatment and representative interactions. It is not a full client implementation. City dialogs are clearly labeled examples. Only Warrior and Miner skill trees are interactive. Skill text and core labels come from the real catalogs, while other presentation text is English. XP, rewards, identity, progress, city population, and timings are sample values. Creation does not create a character, and the city previews never contact a server. Local point changes last only until reset/reload.

Some model-rendered native icons use flat item placeholders in this browser study: a helmet for the city bell, a chestplate for the shield, and existing sprites for Miner block/model icons. The native implementation must keep `SkillIcons.icon()` and `RpTheme.icon()` mappings, including the enchanted-book glint. The extracted item sprites remain Minecraft assets; the atlas is the existing PersonAGE asset. No new asset ownership is implied.

## Compact native layout

Keep the current maximum dossier size (540×300 GUI px), character screen size (480×250), and 4 px outer clearance as the starting constraints. Size decoration within the existing content insets rather than increasing the minimum window.

At 550×310 and 534×300, retain labeled navigation and the complete two-lane skill tree. Show the persistent skill inspector only when the current font-measured layout has room. At 427×240 and 320×240, retain the native 22 px icon navigation with full-label tooltips, 25 px skill nodes, and the current two-lane layout. Hide optional narrative subtitles and the persistent inspector before consuming functional space; full descriptions remain in wrapped tooltips. Allow segmented controls to wrap using `Flow`. Keep both stat rows, all tree nodes, required buttons, paging, and status lines accessible without panning.

The browser reflows into a taller page at narrow widths so the concept can be reviewed on a phone. **A 320 px browser viewport is not a 320×240 Minecraft GUI test**, and its stacked skill tree is not the proposed compact native tree. The native implementation must retain its bounded-screen layout rather than copying the browser CSS.

Before release, rerun the existing bilingual `LayoutAudit` at all four native sizes, every screen/page/class and worst-case text. Visually inspect real screenshots for readable text, full tooltips, node/path alignment, and frame clearance. Exercise keyboard narration, active/disabled/hover/focus states, long server messages, all city roles and pending states, and close/save behavior against the server. Compare item sizes, click counts, and visible information with the baseline. Do not call the redesign an upgrade until these checks pass.

## Browser review

`previews/review.json` records the browser review. `review.mjs` uses Node built-ins and a local Chrome DevTools session on port 9334. It captures the five example screens and checks draft investment/refund, locks, stats, confirmations, quest pagination, all 18 zone markers, identity validation, local save-on-close, image loading, and horizontal bounds across six widths in both content languages.

The original browser review did not run native Java/game tests. See the native implementation notes below for subsequent work and validation.

## Native implementation

The native screens now share the copper frame, corner fittings, recessed panels, selected navigation edge, ivory focus outline, and gold primary actions. The dossier adds larger stat totals with base/allocated values, a persistent skill inspector when space permits, explicit locked/draft skill markers, quest progress meters, and a save-and-close footer in taller windows. Character creation has a three-step progress strip and class icons with description tooltips. City actions retain their role checks and separate departure actions.

Compact windows retain the native tree and icon navigation, with full descriptions in tooltips. Both English and Bulgarian include the new labels. The implementation uses existing drawing primitives and item icons, without additional assets or network messages.

Input handlers use Minecraft's named key and mouse constants for the 26.3 SDL input backend. The game test covers draft investment/refund by click and wheel, keyboard investment, K-to-close and footer-button server commits, protection of committed points, and all 16 city colour sectors plus keyboard wraparound. City action sizing accounts for the dossier footer so the larger controls remain available at 550×310 and 534×300 GUI pixels.

Validated on 15 December 2026 with `gradlew build runClientGameTest -PacceptMinecraftEula=true --offline`: build and client/server unit suites passed; the real client game test reported zero failures. The English and Bulgarian layout audits each reported zero problems at 320×240, 427×240, 550×310 and 534×300 GUI pixels. Full-size and compact screenshots were reviewed for text, tree alignment, frame clearance and city control spacing. Fresh captures are in `build/run/clientGameTest/screenshots`; the build log is `build/gui-validation.log`.

Keyboard narration and every live multiplayer city workflow still need a manual playthrough; layout checks use synthetic city roles and pending states. The checks above do not establish full gameplay coverage.
