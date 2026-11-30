# QuestHUD

Hypixel quest progress on your HUD, for Forge 1.8.9 with [OneConfig](https://polyfrost.org/projects/oneconfig).

```
Quests SkyWars
D SkyWars Solo Wins 1/3
W SkyWars Kills 87/150
D Mini SkyWars Wins ✔
Challenges 3/10
Rush ✔
Feeding the Void
```

- Lists the quests for the game you are in (or in its lobby), plus everything active when you are in the main lobby.
- Daily, weekly and monthly quests, each one toggleable.
- Progress as `3/5`, `60%` or a bar; optional base XP reward.
- Completed quests stay ticked off until they reset (Hypixel resets on US Eastern time).
- Challenges: how many of today's 10 you have used, and the current game's
  challenges ticked off once done. Needs the API key.
- Moves, scales and themes like any other OneConfig HUD.

## Setup

1. Drop `QuestHUD-1.8.9-forge-<version>.jar` into `mods/`. OneConfig installs itself on first launch.
2. Get an API key at [developer.hypixel.net](https://developer.hypixel.net/dashboard).
3. `/questhud`, paste the key under **Hypixel API**.

Without a key the HUD still lists quests as Hypixel activates them (from the
"Automatically activated: ..." chat line), but it cannot show counts.

## How it updates

The Hypixel API only records progress after the server saves it, which in
practice means at the end of a game. QuestHUD asks again:

- a few seconds after every server switch (a game ending drops you in a lobby),
- a few seconds after a quest activates,
- every few minutes while you stay put (configurable, 1–15),
- on `/questhud refresh`.

One request per refresh, never more than once every 15 seconds.

## Challenges

The player API keeps challenge completions in twelve rotating day buckets
(`day_a` to `day_l`), one per day counted from 2015-10-11 midnight Eastern.
That scheme comes from a 2017 post by Hypixel staff; if Hypixel ever changes
it, the count reads 0 rather than something wrong-looking. The daily cap is a
setting in case Hypixel changes it.

## Commands

| Command | |
|---|---|
| `/questhud` | settings |
| `/questhud refresh` | fetch now |
| `/questhud list` | today's challenge count and every active quest, all games, in chat |

## Building

Needs JDK 17 to run Gradle and a JDK 8 (with `tools.jar`) for the Minecraft toolchain.

```sh
./gradlew build
# versions/1.8.9-forge/build/libs/QuestHUD-1.8.9-forge-<version>.jar
```

If Gradle picks up a Java 8 JRE instead of a JDK, point it at one in
`~/.gradle/gradle.properties`:

```properties
org.gradle.java.installations.paths=/path/to/jdk8
```

Built on Polyfrost's [OneConfig example mod](https://github.com/Polyfrost/OneConfigExampleMod).
