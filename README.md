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

- Most stats: higher level = higher value (×1.5 each level)
- **Regen Delay**: higher level = *shorter* delay (÷1.5 each level)

## Controls

- Fully automatic combat
- After death → upgrade shop
- Tap upgrades to spend Code Bits
- Tap **START NEXT RUN** to begin again
