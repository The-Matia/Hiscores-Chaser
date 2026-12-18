# Hiscores Chaser (RuneLite plugin)

Sends a chat message when your live XP passes another player on the OSRS hiscores.

> [Hiscores Chaser] You overtook SomePlayer in Mining! New rank: #12,345. Next rank in 4,210 xp.

## How it works
1. On your first XP drop in a tracked skill, it downloads your hiscore rank (`index_lite.json`)
   and the ~50 players directly above you (public ranking pages).
2. As you play, your live in-game XP is compared with theirs. Each player passed = one rank gained.
3. Data is refreshed every N minutes (default 30) while you're gaining XP, or when it runs out of players above you.

## Options
- Show XP to next rank (toggle) / show overtaken player's name (toggle)
- Min XP between messages (per skill; overtakes in between are batched into one message)
- Min seconds between messages (per skill)
- Per-skill on/off toggles (Overall + every skill)
- Hiscore table (auto-detects ironman types) and refresh interval

## Running it
Open in IntelliJ as a Gradle project and run `HiscoresChaserPluginTest.main` (add `--developer-mode`
to the program arguments), or `gradle build`. For the Plugin Hub, see the RuneLite plugin-hub README.

## Caveats
- Hiscores only update when Jagex refreshes them (usually on logout), so "rank" is an estimate
  based on a snapshot of the players above you; they keep gaining XP too.
- Neighbours come from parsing the hiscore ranking HTML, so a site redesign could break it.
- Disabled on Deadman, Seasonal, Tournament and no-save worlds.
- Only external host contacted: secure.runescape.com (official hiscores).
