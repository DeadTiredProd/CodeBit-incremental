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
- Difficulty increases over time (see **Timed Scaling**)
- Enemies drop **Code Bits**
- Permanent upgrades between runs
- Run-only drops: Stat Codes, Legendaries, and consumables (see **Run Drops**)

## Boss System

| Type       | Interval     | Appearance     | Notes                                      |
|------------|--------------|----------------|--------------------------------------------|
| Mini Boss  | Every 30s    | Purple, larger | Must be killed to allow a Main Boss        |
| Main Boss  | Every 60s    | Orange, big    | Only spawns if the previous Mini Boss was killed. Otherwise another Mini Boss spawns |

- Killing a Mini Boss sets a flag that unlocks the next Main Boss.
- If the Mini Boss is still alive (or was not killed) when the Main Boss timer hits, a second Mini Boss spawns instead.

**Main Boss base stats:** 700 health and 60 contact damage, before the time and boss-number scaling below.
Each Main Boss is buffed x1.5 on health, contact damage, poison and heal. Each Main Boss number after the first adds +50% health, contact damage and poison.

Main Bosses cycle in order: Toxic, Healer, Colossus, Toxic, ...

| Variant  | Spawn                  | Behaviour |
|----------|------------------------|-----------|
| Toxic    | Random spot on the map | Flies in until it circles the player at 240px. Every 6s throws a poison orb (first after 4s). A hit starts poison lasting 4s at 9 HP/s for the first Toxic (+50% per boss number). Ignores shield. Invulnerable for the first 3s after it spawns (shots pass through it). |
| Healer   | Random spot on the map | Never moves. Heals enemies inside its aura by 4.5% of their max health per second. The aura is 340px for the first Healer and grows 15% per boss number. Base health is tripled (+200%). |
| Colossus | Edge                   | Giant with 4x the health of a Main Boss and a shield pool worth half its health. The shield regenerates continuously (4% of its max per second) until it reaches 0, and then does not come back. Slow at full health (0.4x speed), up to 2.0x as its health drops. |

**Exploder** (regular enemy, about 15% of spawns): small and round. When killed by your shots, consumables or walls, it bursts into a 2-second zone. Enemies inside the zone are sped up for 3 seconds after they leave it, and their contact hits ignore your shield.

**Boss clear:** whenever a Main Boss spawns, every regular enemy on screen (Normal, Tank, Runner, Exploder) is cleared, with no rewards. Mini-Bosses are not cleared. Each regular enemy cleared adds +1 to the base health and base damage of Main Bosses for the rest of the run.

## Timed Scaling

- **Every 3 minutes:** enemy movement speed drops to half the peak it reached, then climbs again (the climb is 5 speed per second, was 7.5, so enemies are about a third slower near the 4 minute mark). The speed lost is added as a flat amount to every enemy's health, contact damage and reward (alive and new enemies). Speed and size are not changed. Regular enemies also shift to a new colour palette at each step, so you can see the change.
- **Every 4 minutes:** the arena zooms out 5% around the player over 3 seconds. Everything looks smaller and the play area grows. The zoom stops at 50%.

## Run Drops (removed when the run ends)

Drops last for one run only. They are cleared when the run ends, so the next run starts from base stats.

**Runs are saved.** A run in progress survives closing the app, switching apps, or going to the main menu. The menu button then reads **CONTINUE RUN**. Only a death ends a run. Shots in flight at the moment of closing are not saved.

**Stat Codes:** each Mini Boss killed by your shots drops 1 Stat Code. Tap **STAT** during a round to spend one (1 per purchase). The menu offers 3 random stats. Each stack adds +25%.

| Stat              | Effect per stack |
|-------------------|------------------|
| Attack            | +25% damage |
| Attack Speed      | +25% attacks per second |
| Projectile Speed  | +25% projectile speed |
| Max Health        | +25% max health |
| Max Shield        | +25% max shield |
| Turn Speed        | +25% turn speed |
| Crit Chance       | +25 percentage points |
| Crit Damage       | +25% crit damage multiplier |
| Shield Regen      | +25% shield regen per second |
| Regen Delay       | Delay shortened by about 20% (divided by 1.25) |
| Health Regen      | +1 HP per minute (flat) |
| Greed             | +25% Code Bits per kill |
| Dmg Multiplier    | +1.0 damage multiplier. Rare: each offer slot has a 5% chance to show it, at most one per menu |
| Dodge             | Dodge chance per stack, with diminishing returns: the first stacks add about 10 points each, and the total from stacks never reaches 49% (see **Dodge** below) |
| Accuracy          | +25 percentage points of accuracy (see **Accuracy** below) |

Stat Codes and run stat boosts are lost when you die.

**Crit tiers:** total crit chance above 100% spills into Super Crit, and Super Crit above 100% spills into Hyper Crit. Each tier caps at 100%. The three rolls are separate.
- **Crit** chance is the total, capped at 100%. A crit applies your crit damage multiplier.
- **Super Crit** chance is the total above 100%, capped at 100%. A super crit multiplies the final damage by 2.
- **Hyper Crit** chance is the total above 200%, capped at 100%. A hyper crit multiplies the final damage by 3.
- Super and Hyper apply after every other damage modifier.

**Main Boss drop:** one random Legendary per kill. Each stacks within the run.

| Legendary | Effect |
|-----------|--------|
| Bounce    | Shots bounce off the screen edges, at a varied angle (up to about 20 degrees). Each stack adds one bounce before a shot disappears. |
| Pierce    | Shots pass through enemies, dealing one hit to each. Each stack adds one more enemy. |
| Splitter  | Each volley fires one extra stream per stack, spaced evenly around the player. Accuracy above 100% pulls the streams in toward the aim: each extra stream needs another 100% to fully align (see **Accuracy** below). |
| Homing    | Each stack gives each shot a 10% chance to become a homing shot. A homing shot locks onto the nearest enemy and curves toward it (a turn rate of 360 degrees per second), and keeps the lock until that enemy dies. Each Homing stack allows one target pick per shot: the first lock uses one, and each later re-lock uses another. When the target dies and no picks are left, the shot keeps flying in its direction of momentum. Each stack adds another 10% chance. |

**Momentum:** every shot inherits a little of the character's turning. The character stays in place and only turns, so this is the momentum used. It pushes the shot sideways from the aim, capped at 8% of the shot's speed, so it is still subtle. The shot keeps this momentum until it bounces off an edge or an enemy, which clears it.

**Synergies** turn on when both legendaries of a pair are owned:

| Synergy   | Pair              | Effect |
|-----------|-------------------|--------|
| Ricochet  | Bounce + Pierce   | A bounce clears the shot's memory, so it can hit enemies it already passed |
| Crossfire | Bounce + Splitter | Each extra splitter stream gets +1 bounce. A shot bounces off an enemy it hits instead of stopping (uses one bounce) |
| Barrage   | Pierce + Splitter | When a shot pierces an enemy, it splits in two. The copy turns slightly away and cannot split again |
| Relay     | Homing + Bounce   | On each hit, a homing shot jumps to the nearest other enemy and keeps its momentum and direction. It can jump as many times as the character has Bounce stacks. When those jumps are used up, the shot disappears on its next hit instead of jumping |
| Double Tap | Homing + Pierce  | A homing shot deals damage twice on contact, as two separate hits (each with its own crit roll). The second only lands if the enemy survived the first. If the first hit kills the enemy, the second hit's damage is kept and added to the shot's next hit |
| Echo      | Homing + Splitter | Each re-lock (using one of the shot's Homing picks) fires a weaker echo (half damage) toward the nearest enemy other than the new target. Echoes do not echo, and a shot can only re-lock as many times as it has Homing stacks |

## Consumables (bought in the round)

Tap **SHOP** during a round to buy consumables for **1000 Code Bits** each. You can hold up to 3 of each (more with the hold upgrades). The round pauses while the shop is open.

Tap the **bag** button (top right) to open the inventory. Press an item, drag it onto the field, and let go to place it. Releasing it over the inventory, the HUD or the bag cancels. Up to **3 can be placed at once** (more with the Field Slots upgrade), across all types. Consumables are cleared when you die.

| Consumable      | Effect | Lasts |
|-----------------|--------|-------|
| Lightning Tower | Zaps the nearest enemy within 280px every 0.8s. The zap chains once to the nearest enemy within 200px. Each zap does 2x your damage. | 5s |
| Gas Tower       | Damages every enemy within 210px each second, at 0.6x your damage per second. | 5s |
| Spiked Wall     | A 260px wall across the line from you to where you dropped it. An enemy that touches it dies and counts as a kill. Breaks after 2 kills, plus 2 per Spiked Wall power upgrade. | Until broken |
| Auto Placed     | Drop it on the field to place an auto placer. Drag a tower (Lightning, Gas, Spiked Wall) from your inventory onto it: that tower is consumed and the placer takes on its type. The placer places one tower of that type right away, and pulls every replacement from your inventory of that type each time the last one it placed decays. When that inventory slot is empty at that moment, the placer decays. It cannot consume another Auto Placed. An unfed placer places nothing and waits on the field until you feed it. Costs 1,000,000 Code Bits in the run shop. Unlock it in the upgrade shop for 5,000,000 Code Bits. | Per tower |

Kills from consumables give the same rewards as a shot kill.

**Feedback:** a crit that kills leaves an X where the enemy died (white for crit, yellow for super crit, red for hyper crit). If the enemy died off screen, the X sits on the screen edge nearest to where it died. The X is half its old size and can be turned off with **CRIT INDICATOR** in settings. The X and the damage indicator each drift slowly in a random direction while they fade out over about 0.8 seconds. When both appear for the same hit, the X waits 0.05 to 0.15 seconds after the damage indicator so they don't overlap. The **DAMAGE INDICATOR** slider in settings shows each hit as a number (OFF / NUMBERS / DOT), with the same placement and timing as the X. DOT uses the shape and colour picked on the cosmetics **DOTS** tab. A successful dodge shakes your character and shows **DODGE** above it.

**Accuracy:** base accuracy is 50%. Below 100%, each shot fires at a random angle, up to 30 degrees either side at 0% (the deviation shrinks as accuracy rises). Above 100%, the excess pulls splitter streams in toward the aim, and each extra stream needs another 100% to fully align. Accuracy comes from the **Accuracy** stat code (+25 points per stack) and the **ACCURACY** upgrade in the upgrade shop, which adds 1 point per level up to level 50, bringing base accuracy to 100%.

**Dodge:** a contact hit can be dodged. Dodge chance comes from the Dodge upgrade (5% per level, max 50%) plus the Dodge stat code. Each Dodge stat code adds less than the one before, and the stat code's total approaches 49% without reaching it, so dodge chance never reaches 100%. A dodge needs at least the dodge cost in stamina, and it costs that much stamina when it succeeds. The enemy still disappears.

**UNLOCK ALL** (UPGRADE SHOP after death, and CHARACTER in the main menu) buys everything it can: the Damage Multiplier unlock, the Auto Placed unlock, and every missing level of the character stats (Health through Crit Damage, plus Accuracy, Dodge, Stamina and Dodge Cost), the consumable power and hold upgrades, Field Slots and the Auto Placed inventory. It costs the total of everything bought. Nothing already unlocked or maxed out is charged.

**Consumable upgrades** (UPGRADE SHOP, after death). Each row goes up to level 10. Costs rise with each level (400 Code Bits, then x1.6 per level).

| Upgrade | Per level |
|---------|-----------|
| Lightning Tower power | +1 chain jump, +20% AoE (targeting) range, +50% damage, +5s duration |
| Gas Tower power | +20% area, +50% damage, +5s duration |
| Spiked Wall power | +20% length, +2 kills before it breaks (the wall has no duration or chain) |
| Lightning / Gas / Wall Hold | +1 towers held of that type (base 3) |
| Field Slots | +1 consumable placed at once across all types (base 3) |

Each consumable has its own hold upgrade, so the three inventories grow separately.

## Upgradable Stats (10 levels each)

| Stat                | Base Value | Effect                                              |
|---------------------|------------|-----------------------------------------------------|
| Health              | 100        | Maximum hit points                                  |
| Shield              | 40         | Maximum shield points                               |
| Accuracy            | 50%        | Accuracy (+1 point per level, max level 50 = 100%). Below 100% shots deviate; above it, splitter streams converge |
| Attack              | 12         | Damage per projectile                               |
| Attack Speed        | 1.0        | Attacks per second                                  |
| Projectile Speed    | 600        | How fast player projectiles travel                  |
| Shield Regen        | 2.0 /s     | Shield points regenerated per second                |
| Shield Regen Delay  | 3.0 s      | Time after taking damage before shield starts regen |
| Greed               | 1.0x       | Multiplier on Code Bits earned per kill             |
| Crit Chance         | 0%         | Chance each hit is a critical hit (+1% per level, max level 100) |
| Crit Damage         | 2.0x       | Damage multiplier on a critical hit (+1x per level, max level 10 = 12x) |
| Dodge               | 0%         | Chance a contact hit is dodged (+5% per level, max level 10 = 50%). Needs enough stamina; the enemy still disappears |
| Stamina             | 100        | Stamina pool (x1.5 per level, max level 10). Dodges spend it and it regenerates at 20 per second |
| Dodge Cost          | 100        | Stamina one dodge costs (-10 per level, minimum 1 at level 10) |

- Greed costs 5× the normal upgrade price for the same level
- Crit Chance goes up to level 100 and Crit Damage up to level 10. Both use a gentler cost curve
- Each critical hit adds 0.0001 to the damage multiplier (once the multiplier is unlocked)
- Most stats: higher level = higher value (×1.5 each level)
- **Regen Delay**: higher level = *shorter* delay (÷1.5 each level)

## Cosmetics

Main menu > **COSMETICS** changes how things look. The shop must be unlocked first for **10,000,000,000 Code Bits**. It has three tabs:

- **PLAYER:** shape (Circle, Star, Square, Crescent, Spiral) and colour (Blue, Black, White, Green, Pink). Circle and Blue are owned from the start.
- **BACKGROUND:** six dark background colours (Midnight, Charcoal, Plum, Forest, Slate, Maroon). Midnight is owned from the start.
- **ENEMIES:** pick an enemy type (Normal, Mini-Boss, Boss, Tank, Runner, Exploder), then its shape. Enemies keep their colour palette, so only the shape can be chosen.

Each shape, colour and background costs **1,000,000,000 Code Bits**. Tap an item you have not bought to buy it, then tap it again to equip it. Buying does not equip it. Black characters get a light outline so they stay visible on the dark background. Cosmetics are kept when you die.

Non-circle player shapes turn to face your aim. **SETTINGS > COSMETIC AIM SPIN** turns this on or off.

## Controls

- Fully automatic combat
- **SETTINGS > RESET ACCOUNT:** resets the account to as if it was a fresh install. A warning comes first, and nothing is reset until you tap **YES, RESET EVERYTHING**. It sets Code Bits to 100 (a new account's starting balance), resets all upgrades (spent Code Bits are not refunded), relocks all cosmetics, erases high scores, and clears the saved run and device settings.
- **SETTINGS > HUD SIZE:** SMALL, DEFAULT (the original size) or LARGE. Text and buttons scale separately.
- **PAUSE > NEW RUN:** ends the current run now. It takes you to the end-of-round screen with that run's stats, the same as a death.
- **FIRE:** hold to shoot. Tap to turn **AUTO** on or off. AUTO keeps firing after you let go, and stays on when a menu is open.
- **STAT:** spend a Stat Code on a random stat (3 offers)
- **SHOP:** buy consumables (the round pauses while open)
- **Bag:** open or close the inventory. Drag items onto the field to place them
- After death → upgrade shop. **AUTO NEXT ROUND** sits above the footer on the upgrade page. Tap it to turn the feature on or off (it is saved). When it is on, a 10 second countdown starts as soon as the run ends, and the next run starts by itself when it reaches zero. Turning it off stops the countdown, and START NEXT RUN still starts the run at any time. **MAIN MENU** on the left of the footer goes back to the main menu; **START NEXT RUN** on the right starts a new run. Swipe left for the **RUN STATS** page (time survived, kills and kills per minute, kills by type, exploders, boss kills, damage dealt and taken, biggest hit, crit hits, dodges, Code Bits earned, stat upgrades, legendaries, consumables placed, enemy speed and arena zoom). Swipe right to go back. The pips at the bottom show the current page
- Tap upgrades to spend Code Bits
- Drag inside the shop border to scroll the upgrade list
- Tap an upgrade to buy it once. Hold it to keep buying
- Tap **START NEXT RUN** to begin again
