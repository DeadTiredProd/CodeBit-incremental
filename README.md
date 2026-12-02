# Code Bits - Android Game

A simple top-down survival game written in **Java** for Android.

## How to Build the APK

### Android Studio
1. Open the `CodeBitsGame` folder in Android Studio
2. Wait for Gradle sync
3. Build → Build Bundle(s) / APK(s) → Build APK(s)

### Command Line
```bash
./gradlew assembleDebug
```
APK location: `app/build/outputs/apk/debug/app-debug.apk`

## Updating from GitHub

SETTINGS > **UPDATE FROM GITHUB** downloads the APK attached to the latest GitHub Release of
`DeadTiredProd/CodeBit-incremental` and opens Android's installer. To publish an update:

1. Build the APK (`./gradlew assembleDebug`).
2. Create a GitHub Release with a tag and attach the `.apk` as an asset.
3. Build with the **same signing key** as the installed app. Android refuses an update signed with a different key.

Each time the game opens it checks GitHub in the background. If a newer release is found, an
**UPDATE AVAILABLE** prompt appears on the main menu. UPDATE NOW downloads it and opens the installer.
LATER hides the prompt until the next time the game opens.

If the repo has no release yet, the button reports "No GitHub release found yet". If the installed app
is already newer than the latest release, it reports "Already up to date".

## Game Features

- Player is a circle fixed in the center of the screen
- Enemies spawn from the edges and move toward the player
- Auto-attacks the nearest enemy
- Difficulty increases over time
- Enemies drop **Code Bits**
- Permanent upgrades between runs

## Boss System

| Type       | Interval     | Appearance     | Notes                                      |
|------------|--------------|----------------|--------------------------------------------|
| Mini Boss  | Every 30s    | Purple, larger | Must be killed to allow a real Boss        |
| Boss       | Every 60s    | Orange, big    | Only spawns if previous Mini Boss was killed. Otherwise another Mini Boss spawns |

Main Bosses come in three variants, cycling in order (Toxic Boss, Healer Boss, Colossus Boss, Toxic Boss, ...).
All Main Bosses are buffed: +50% health and contact damage, and their poison and heal are 50% stronger.
The numbers in the table below include the buff.

| Variant  | Behaviour                                                                                   |
|----------|---------------------------------------------------------------------------------------------|
| Toxic    | Circles the player at a fixed distance. Every 6s throws a poison orb at the player. A hit starts poison lasting 4s, dealing 9 HP/s at level I (+50% per level). Ignores shield. |
| Healer   | Spawns somewhere on the map and never moves. Heals enemies inside a 260px aura by 4.5% of their max health per second. |
| Colossus | Giant with 6x health and a shield pool worth half its health. Slow at full health (0.4x speed), up to 2.0x as its health drops. |

- Killing a Mini Boss sets a flag that unlocks the next Boss spawn.
- If the Mini Boss is still alive (or was not killed) when the Boss timer hits, a second Mini Boss spawns instead.

## Run Drops (removed when the run ends)

Drops last for one run only. They are cleared when the run ends, so the next run starts from base stats.

**Runs are saved.** A run in progress survives closing the app, switching apps, or going to the main menu. The menu button then reads **CONTINUE RUN**. Only a death ends a run. Shots in flight at the moment of closing are not saved.

**Mini-Boss drop:** one random stat boost per kill, +25% per stack.

| Stat              |
|-------------------|
| Attack            |
| Attack Speed      |
| Projectile Speed  |
| Max Health        |
| Max Shield        |

**Main Boss drop:** one random Legendary per kill. Each stacks within the run.

| Legendary | Effect                                                                                  |
|-----------|-----------------------------------------------------------------------------------------|
| Bounce    | Shots bounce off the screen edges. Each stack adds one bounce before a shot disappears. |
| Pierce    | Shots pass through enemies, dealing one hit to each. Each stack adds one more enemy.    |
| Splitter  | Each volley fires one extra stream per stack, spaced evenly around the player.          |

**Synergies** turn on when both legendaries of a pair are owned:

| Synergy   | Pair              | Effect                                                                 |
|-----------|-------------------|------------------------------------------------------------------------|
| Ricochet  | Bounce + Pierce   | A bounce clears the shot's memory, so it can hit enemies it already passed |
| Crossfire | Bounce + Splitter | Each extra splitter stream gets +1 bounce                              |
| Barrage   | Pierce + Splitter | Each extra splitter stream gets +1 pierce                              |

## Upgradable Stats (10 levels each)

| Stat                | Base Value | Effect                                              |
|---------------------|------------|-----------------------------------------------------|
| Health              | 100        | Maximum hit points                                  |
| Shield              | 40         | Maximum shield points                               |
| Attack              | 12         | Damage per projectile                               |
| Attack Speed        | 1.0        | Attacks per second                                  |
| Projectile Speed    | 600        | How fast player projectiles travel                  |
| Shield Regen        | 2.0 /s     | Shield points regenerated per second                |
| Shield Regen Delay  | 3.0 s      | Time after taking damage before shield starts regen |
| Greed               | 1.0x       | Multiplier on Code Bits earned per kill             |
| Crit Chance         | 0%         | Chance each hit is a critical hit (+1% per level, max level 100) |
| Crit Damage         | 2.0x       | Damage multiplier on a critical hit (+1x per level, max level 10 = 12x) |

- Greed costs 5× the normal upgrade price for the same level
- Crit Chance goes up to level 100 and Crit Damage up to level 10. Both use a gentler cost curve
- Each critical hit adds 0.0001 to the damage multiplier (once the multiplier is unlocked)
- Most stats: higher level = higher value (×1.5 each level)
- **Regen Delay**: higher level = *shorter* delay (÷1.5 each level)

## Controls

- Fully automatic combat
- After death → upgrade shop
- Tap upgrades to spend Code Bits
- Drag inside the shop border to scroll the upgrade list
- Tap an upgrade to buy it once. Hold it to keep buying
- Tap **START NEXT RUN** to begin again
