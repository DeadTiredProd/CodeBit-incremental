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

Main Bosses come in three variants, cycling by number (I Toxic, II Healer, III Colossus, IV Toxic, ...):

| Variant  | Behaviour                                                                                   |
|----------|---------------------------------------------------------------------------------------------|
| Toxic    | Every 6s throws a poison cloud at the player (1.5s warning). Poison lasts 4s and deals 6 HP/s at level I, +50% per level. Ignores shield. |
| Healer   | Spawns somewhere on the map and never moves. Heals enemies inside a 170px aura by 3% of their max health per second. |
| Colossus | Giant with 4x health and a shield pool worth half its health. Slow at full health (0.4x speed), up to 2.0x as its health drops. |

- Killing a Mini Boss sets a flag that unlocks the next Boss spawn.
- If the Mini Boss is still alive (or was not killed) when the Boss timer hits, a second Mini Boss spawns instead.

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
| Crit Damage         | 2.0x       | Damage multiplier on a critical hit (+0.1x per level, max level 100) |

- Greed costs 5× the normal upgrade price for the same level
- Crit Chance and Crit Damage go up to level 100 and use a gentler cost curve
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
