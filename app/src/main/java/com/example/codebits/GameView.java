package com.example.codebits;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import static com.example.codebits.PlayerShapes.*;
import static com.example.codebits.TutorialContent.*;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class GameView extends SurfaceView implements SurfaceHolder.Callback {

    private GameThread thread;

    // Player (slides between targets; drifts back to centre when there is no target)
    private float playerX = 0f;
    private float playerY = 0f;
    private final float playerRadius = 45f;
    private static final float PROJECTILE_RADIUS = 10f;
    // Base movement speed is defined as a 20 deg/s turn rate (turn rad/s = movementSpeed / playerRadius, playerRadius = 45)
    private static final float BASE_MOVEMENT_SPEED = (float) (Math.toRadians(20.0) * 45.0);

    // Damage multiplier tuning
    private static final float MULTI_PER_KILL = 0.0001f;
    private static final float MULTI_MINI_BOSS_KILL = 0.001f;
    private static final float MULTI_BOSS_KILL = 0.01f;
    private static final float CRIT_MULTI_STEP = 0.0001f;    // combo gained per critical hit (once unlocked)
    private static final int MULTIPLIER_UNLOCK_COST = 1000000;

    // Number of enemy types tracked in stats (Normal, Tank, Runner, Mini-Boss, Boss, Exploder)
    private static final int ENEMY_TYPE_COUNT = 6;

    // Dodge and stamina. Dodge chance per level, stamina pool per level, and the dodge cost reduction.
    private static final float DODGE_PER_LEVEL = 0.05f;        // 0% at level 0, 50% at level 10
    private static final float STAMINA_BASE = 100f;
    private static final float STAMINA_GROWTH = 1.5f;          // max stamina is multiplied by this each level
    private static final float STAMINA_REGEN = 20f;            // stamina per second
    private static final float DODGE_BASE_COST = 100f;
    private static final float DODGE_COST_STEP = 10f;           // each Dodge Cost upgrade takes this off
    private static final float DODGE_MIN_COST = 1f;

    // Toxic boss: invulnerable for this long after it spawns
    private static final float TOXIC_INVULN_TIME = 3f;
    // Healer boss base health is multiplied by this (+200%)
    private static final float HEALER_HEALTH_MULT = 3f;
    // Colossus shield regenerates this fraction of its max per second, until it reaches 0
    private static final float COLOSSUS_SHIELD_REGEN = 0.04f;

    // Exploder: a small regular enemy that bursts when killed. The burst leaves a zone for a short time.
    private static final float EXPLODE_ZONE_RADIUS = 90f;
    private static final float EXPLODE_ZONE_TIME = 2f;
    private static final float EXPLODE_BUFF_TIME = 3f;          // enemies inside the zone are faster this long
    private static final float EXPLODE_BUFF_SPEED = 1.6f;
    private static final float EXPLODER_SPAWN_CHANCE = 0.15f;   // of spawns (checked after Tank and Runner)

    // Enemy palette shift per 3-minute scaling step (degrees of hue). The shift eases in over time.
    private static final float ENEMY_HUE_SHIFT_PER_STEP = 45f;
    private static final float ENEMY_HUE_EASE = 0.5f;          // per second

    // HUD size options: text (HUD readouts, bars, banner) and buttons, scaled separately
    static final String[] HUD_SIZE_NAMES = {"SMALL", "DEFAULT", "LARGE"};
    private static final float[] HUD_TEXT_SCALES = {0.8f, 1f, 1.3f};
    private static final float[] HUD_BUTTON_SCALES = {0.85f, 1f, 1.2f};

    // Enemies get stronger, faster and worth more for each boss killed this round
    private static final float ENEMY_MULT_PER_BOSS = 0.5f;

    // Upgrade shop rows
    private static final int UPGRADE_ROWS = 26;
    private static final int AUTO_UNLOCK_ROW = 23;      // one-time unlock of the Auto Placer consumable
    private static final int AUTO_HOLD_ROW = 24;        // Auto Placer inventory size, levels 0-3
    private static final int ACCURACY_ROW = 25;         // Accuracy shop upgrade: +1 point per level up to 100%
    private static final int MULTIPLIER_ROW = 12;
    // Rows for UNLOCK ALL: character stats (health through crit damage), consumable power and hold upgrades,
    // field slots, then dodge, stamina and dodge cost. Excludes the Damage Multiplier and Auto Placer.
    private static final int[] STAT_UPGRADE_ROWS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11,
            13, 14, 15, 16, 17, 18, 19, 20, 21, 22, AUTO_HOLD_ROW, ACCURACY_ROW};
    private static final int ROW_DODGE = 20;
    private static final int ROW_STAMINA = 21;
    private static final int ROW_DODGE_COST = 22;
    // Consumable upgrades (levels 0-10): power rows (aoe, damage, duration, chain), hold rows, field slots
    private static final int ROW_CONS_POWER = 13;       // 13, 14, 15: Lightning, Gas, Wall
    private static final int ROW_CONS_HOLD = 16;        // 16, 17, 18: inventory space for Lightning, Gas, Wall
    private static final int ROW_FIELD_SLOTS = 19;      // consumables active on the field at once
    private static final int CONS_UPGRADE_MAX_LEVEL = 10;
    private static final float CONS_UPGRADE_COST_BASE = 400f;
    private static final float CONS_UPGRADE_COST_GROWTH = 1.6f;
    private static final int CRIT_CHANCE_ROW = 10;
    private static final int CRIT_DAMAGE_ROW = 11;
    private static final int CRIT_CHANCE_MAX_LEVEL = 100;
    private static final int CRIT_DAMAGE_MAX_LEVEL = 10;
    private static final float CRIT_DAMAGE_BASE = 2f;        // x2 damage on a crit at level 0
    private static final float CRIT_DAMAGE_PER_LEVEL = 1f;   // +x1 per level, so level 10 = x12
    // Crit chance above 100% spills into super crit, and super crit above 100% spills into hyper crit.
    // Each tier caps at a 100% roll. Super and hyper multiply the final damage after all other modifiers.
    private static final float SUPER_CRIT_MULTIPLIER = 2f;
    private static final float HYPER_CRIT_MULTIPLIER = 3f;

    // ===== Run-only drops: cleared when the run ends =====
    private static final float RUN_STAT_BONUS = 0.25f;        // +25% per Stat Code spent on a stat
    private static final int STAT_CODE_COST = 1;             // one Stat Code buys one stat upgrade
    private static final int STAT_OFFER_COUNT = 3;           // the stat menu offers 3 random stats
    private static final int RUN_STAT_ATTACK = 0;
    private static final int RUN_STAT_ATTACK_SPEED = 1;
    private static final int RUN_STAT_PROJ_SPEED = 2;
    private static final int RUN_STAT_MAX_HEALTH = 3;
    private static final int RUN_STAT_MAX_SHIELD = 4;
    private static final int RUN_STAT_MOVE_SPEED = 5;
    private static final int RUN_STAT_CRIT_CHANCE = 6;
    private static final int RUN_STAT_CRIT_DAMAGE = 7;
    private static final int RUN_STAT_SHIELD_REGEN = 8;
    private static final int RUN_STAT_REGEN_DELAY = 9;
    private static final int RUN_STAT_HEALTH_REGEN = 10;
    private static final int RUN_STAT_GREED = 11;
    private static final int RUN_STAT_DMG_MULT = 12;
    private static final int RUN_STAT_DODGE = 13;
    private static final int RUN_STAT_ACCURACY = 14;
    // Dmg multiplier is a rare offer instead of a common one. Every other stat is offered normally.
    private static final int RUN_STAT_COUNT = 15;
    private static final int[] RUN_STAT_COMMON = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, RUN_STAT_DODGE, RUN_STAT_ACCURACY};
    private static final String[] RUN_STAT_NAMES = {"Attack", "Attack Speed", "Projectile Speed", "Max Health",
            "Max Shield", "Turn Speed", "Crit Chance", "Crit Damage", "Shield Regen", "Regen Delay",
            "Health Regen", "Greed", "Dmg Multiplier", "Dodge", "Accuracy"};
    // Accuracy: base 50%, +25 percentage points per Accuracy stack. Below 100% it adds random aim deviation,
    // up to ACCURACY_MAX_DEVIATION_DEG either side at 0%. Above 100% the excess pulls splitter streams together.
    private static final float ACCURACY_BASE = 0.5f;
    private static final float ACCURACY_MAX_DEVIATION_DEG = 30f;
    // Accuracy shop row: each level adds 1 point (0.01). Base 50% plus 50 levels reaches 100%.
    private static final float ACCURACY_SHOP_STEP = 0.01f;
    private static final int ACCURACY_SHOP_MAX_LEVEL = 50;
    private static final float ACCURACY_COST_BASE = 100f;
    private static final float ACCURACY_COST_GROWTH = 1.12f;
    private static final float RUN_DODGE_BONUS = 0.10f;        // +10 percentage points of dodge per Dodge stack
    private static final float RUN_DMG_MULT_BONUS = 1.0f;       // +1.0 damage multiplier per Dmg Multiplier stack
    private static final float RARE_DMG_OFFER_CHANCE = 0.05f;   // chance each offer slot shows Dmg Multiplier
    private static final int LEG_BOUNCE = 0;
    private static final int LEG_PIERCE = 1;
    private static final int LEG_SPLITTER = 2;
    private static final int LEG_HOMING = 3;
    private static final int LEG_COUNT = 4;
    private static final String[] LEG_NAMES = {"Bounce", "Pierce", "Splitter", "Homing"};
    private static final float BANNER_TIME = 2.5f;

    // A run in progress is saved here (seconds of game time between periodic saves)
    private static final String RUN_SAVE_KEY = "codebits_run";
    private static final float RUN_SAVE_INTERVAL = 5f;
    private float lastRunSaveTime = 0f;
    private static final float ROW_HEIGHT = 72f;
    private static final float ROW_GAP = 8f;
    private static final int GREED_ROW = 9;
    private static final int GREED_COST_MULTIPLIER = 5;   // Greed costs 5x the normal upgrade price
    // Shop border: header holds the title, the list scrolls in the middle, footer holds the bottom button
    private static final float SHOP_MARGIN = 40f;
    private static final float SHOP_HEADER_H = 180f;
    private static final float SHOP_FOOTER_H = 160f;
    private static final float SHOP_UNLOCK_BAR_H = 80f;   // UNLOCK ALL bar on the death shop
    private static final float SECTION_HEADER_H = 56f;   // STATS section heading height

    // Menu palette: deep blue base with warm amber for titles, borders and main actions.
    // Amber and blue sit opposite each other on the colour wheel, so accents stand out on the blue.
    private static final int COLOR_PANEL = 0xFF13294B;           // shop and stats panels
    private static final int COLOR_BUTTON = 0xFF1F4E8C;          // secondary button
    private static final int COLOR_BUTTON_PRESSED = 0xFF3A6FB8;  // secondary button while touched
    private static final int COLOR_ACCENT = 0xFFFFB703;          // amber: titles, borders, primary buttons
    private static final int COLOR_ACCENT_PRESSED = 0xFFD99A00;  // primary button while touched
    private static final int COLOR_TEXT = 0xFFFFFFFF;            // text on blue
    private static final int COLOR_TEXT_ON_ACCENT = 0xFF0B1A2E;  // dark text on amber (about 10:1 contrast)

    // Stats
    public float maxHealth = 100f;
    public float maxShield = 50f;
    public float attackDamage = 10f;
    public float attackSpeed = 1.0f;
    public float projectileSpeed = 600f;
    public float shieldRegen = 2.0f;
    public float shieldRegenDelay = 3.0f;
    public float healthRegen = 0f;          // per second (shown per minute in the shop)
    public float movementSpeed = BASE_MOVEMENT_SPEED;
    public float critChance = 0f;           // total crit value: +1% per crit-chance level, can exceed 1 (1 = 100%)
    public float critDamage = CRIT_DAMAGE_BASE;
    public float accuracy = ACCURACY_BASE;  // 1 = 100%. Below it, shots deviate; above it, splitter streams converge
    public float greedMultiplier = 1f;      // Code Bits earned per kill (x1.5 per level)

    public float currentHealth = maxHealth;
    public float currentShield = maxShield;

    // Upgrades (0 → 10)
    public int healthLevel = 0;
    public int shieldLevel = 0;
    public int attackLevel = 0;
    public int attackSpeedLevel = 0;
    public int projectileSpeedLevel = 0;
    public int shieldRegenLevel = 0;
    public int shieldRegenDelayLevel = 0;
    public int healthRegenLevel = 0;
    public int movementSpeedLevel = 0;
    public int critChanceLevel = 0;
    public int accuracyLevel = 0;           // Accuracy shop row: 0 to ACCURACY_SHOP_MAX_LEVEL
    public int critDamageLevel = 0;
    public int greedLevel = 0;
    // Consumable upgrades, indexed by consumable (Lightning, Gas, Wall)
    public final int[] consumableLevel = new int[4];       // power: size, damage, duration, chain (Auto Placer has none)
    public final int[] consumableHoldLevel = new int[4];   // inventory space, per consumable
    public boolean autoPlacedUnlocked = false;             // bought in the upgrade shop for 5 million Code Bits
    public int fieldSlotLevel = 0;
    public int dodgeLevel = 0;             // dodge chance: 5% per level
    public int staminaLevel = 0;           // max stamina: +1.5 per level on 100
    public int dodgeCostLevel = 0;         // dodge cost: -10 per level, minimum 1
    public float currentStamina = 100f;    // spent on dodges, regenerates over time
    public float maxStamina = 100f;
    int hudSizeIndex = 1;          // 0 small, 1 default, 2 large (SETTINGS > HUD SIZE)
    private float enemyHueShift = 0f;      // current palette shift for regular enemies, eases toward the stage
    private final List<float[]> explodeZones = new ArrayList<>();   // {x, y, timeLeft} from exploding enemies
    public long codeBits = 0;               // long: an int wraps negative past about 2.1 billion
    public int statCodes = 0;               // dropped by Mini-Bosses; spent on run stat upgrades, cleared on death
    private long codeBitsSpent = 0;         // lifetime spend on upgrades, refunded on reset
    private boolean multiplierUnlocked = false;

    // Game state
    private float gameTime = 0f;
    private boolean isGameOver = false;
    private boolean showUpgradeScreen = false;  // death shop
    private boolean showMenu = true;            // main menu shown on launch
    boolean showSettings = false;       // settings screen (main menu or pause menu)
    private final SettingsScreen settings = new SettingsScreen(this);   // settings screen: layout, taps, drawing
    private boolean showStats = false;          // stats screen inside the main menu
    private boolean showCharacter = false;
    private boolean showCosmetics = false;      // cosmetics screen (shape and colour of the player)
    boolean showResetWarning = false;   // settings: the account reset warning is up
    private boolean cosmeticsUnlocked = false;  // the cosmetics shop itself must be bought first
    private int shapeOwned = 1 << PLAYER_SHAPE_CIRCLE;                 // bit per shape bought
    private int colorOwned = 1 << PLAYER_COLOR_BLUE;                   // bit per colour bought
    private int shapeChoice = PLAYER_SHAPE_CIRCLE;                     // shape the player is drawn as
    private int colorChoice = PLAYER_COLOR_BLUE;                       // colour the player is drawn in
    // Damage-indicator dots (DOTS page): same shapes and colours as the player's, same price each
    private int dotShapeOwned = 1 << PLAYER_SHAPE_CIRCLE;              // bit per dot shape bought
    private int dotColorOwned = 1 << PLAYER_COLOR_WHITE;               // bit per dot colour bought
    private int dotShapeChoice = PLAYER_SHAPE_CIRCLE;                  // dot shape in use
    private int dotColorChoice = PLAYER_COLOR_WHITE;                   // dot colour in use
    private int bgOwned = 1 << BG_MIDNIGHT;                          // bit per background colour bought
    private int bgChoice = BG_MIDNIGHT;                                // background colour in use
    private final int[] enemyShapeOwned = new int[ENEMY_TYPE_COUNT];   // per enemy type: bit per shape bought
    private final int[] enemyShapeChoice = new int[ENEMY_TYPE_COUNT];  // per enemy type: shape in use
    private int cosmeticsPage = PAGE_PLAYER;                           // which tab of the cosmetics screen is open
    private int cosmeticsEnemyType = 0;                                // enemy type picked on the ENEMIES tab
    private int bgColorInt = 0xFF0B1A2E;                               // background colour in use, parsed once
    boolean rotateCosmeticsWithAim = true;                     // settings: player shape turns to face the aim
    private int aimPointerId = -1;                                     // finger aiming by touching the field, or -1
    private float aimScreenX, aimScreenY;                              // where that finger is (screen pixels)
    int gameSpeedStep = 0;                                     // settings slider: -2..2, speed = 3^(step/2)
    boolean settingsSliderDragging = false;                    // the game speed slider is being dragged
    boolean damageSliderDragging = false;                      // the damage indicator slider is being dragged
    private boolean statAutoSelect = false;                            // stat codes are spent on a random offer automatically
    private int statHoldPointerId = -1;                                // finger pressing the STAT button, or -1
    private long statHoldStartMs = 0L;                                 // when that press started
    private boolean statHoldDone = false;                              // this press already toggled AUTO STAT (so release does not open the menu)
    private static final long STAT_HOLD_MS = 500L;                     // press this long on STAT to toggle AUTO STAT
    private float nextSurgeTime = SURGE_INTERVAL;                      // next spawn surge
    private float surgeTimer = 0f;                                     // seconds left in the current surge
    private int hordeCount = 0;                                        // hordes started this run; enemies spawned after N hordes get x2^N strength
    // character / upgrade screen inside the main menu
    private boolean resetArmed = false;         // first tap of RESET STATS; second tap confirms
    private boolean paused = false;             // in-round pause menu
    private boolean roundActive = false;        // a round is in progress and not yet recorded
    boolean vibrationEnabled = true;
    boolean critIndicatorOn = true;                  // settings: X mark where a crit kills something
    static final int DAMAGE_IND_OFF = 0, DAMAGE_IND_NUMBERS = 1, DAMAGE_IND_DOT = 2;
    static final String[] DAMAGE_IND_NAMES = {"OFF", "NUMBERS", "DOT"};
    int damageIndicatorMode = DAMAGE_IND_NUMBERS;    // settings: damage indicator off, numbers, or a dot
    private final Vibrator vibrator;

    // Per-round tracking
    private int roundKills = 0;
    private int roundMiniBossKills = 0;    // mini-bosses killed this round
    private int roundBossKills = 0;        // bosses killed this round
    private int roundStatBuys = 0;         // stat upgrades bought with Stat Codes this round
    private int roundCodeBitsEarned = 0;   // Code Bits earned from kills this round
    private int roundConsumablesPlaced = 0;
    private double roundDamageDealt = 0;   // damage dealt to enemies this round (shots and consumables)
    private double roundDamageTaken = 0;   // health lost this round (contact and poison, after shield)
    private double roundBiggestHit = 0;    // largest single shot hit this round
    private int roundCrits = 0;            // crit, super and hyper hits this round
    private int roundDodges = 0;           // contact hits dodged this round
    private final int[] roundKillsByType = new int[ENEMY_TYPE_COUNT];
    private int mainBossSpawnCount = 0;    // main bosses spawned this round (boss number, sets its strength)

    // Death screen: page 0 is the upgrade shop, page 1 is the run stats. Swipe left/right to move.
    private static final int DEATH_PAGES = 2;
    private static final float SWIPE_MIN_DP = 60f;
    private int deathPage = 0;
    private float swipeDownX, swipeDownY;   // where the current touch went down
    private final List<String[]> deathStatRows = new ArrayList<>();   // {label, value}, captured when the round ends
    private final Paint pipPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint invulnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);   // ring: invulnerable Toxic boss, exploder zone edge
    private final Paint explodePaint = new Paint(Paint.ANTI_ALIAS_FLAG);  // exploder zone fill
    private final Paint hudStaminaPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Base colour per enemy type (index = Enemy.TYPE_*), before the scaling palette shift. Index 2 (boss) is unused.
    private static final int[] ENEMY_BASE_COLORS = {0xFFEF5350, 0xFFAB47BC, 0xFF000000, 0xFF4DB6AC, 0xFFFF4081, 0xFFC6FF00};
    private float damageMultiplier = 1f;
    private float lastDamageGameTime = 0f; // game time of last hit of any kind (shield regen delay)
    private float lastAttackGameTime = 0f;
    private float aimAngle = (float) -Math.PI / 2f;  // current aim direction in radians (starts pointing up)
    private float aimTurnRate = 0f;                  // rad/s the character turned this frame (shots inherit a little)
    boolean autoNextRound = false;                   // death shop toggle: start the next run on its own
    private float autoNextTimer = -1f;               // countdown on the death shop; -1 when not counting
    private float aimDirX = 0f;                      // unit vector derived from aimAngle
    private float aimDirY = -1f;
    private volatile boolean firePressed = false;    // shooting now: FIRE held or auto-fire on
    private boolean autoFire = false;                // swipe-down lock: keeps firing after release
    private int firePointerId = -1;                  // touch pointer currently on FIRE
    private long fireDownMs = 0L;                    // when that pointer went down (tap vs hold)
    private static final long FIRE_TAP_MAX_MS = 220L; // a press shorter than this is a tap that toggles AUTO

    // Upgrade list scrolling: drag to scroll, release without dragging to buy
    private float listScroll = 0f;
    private boolean listDragging = false;
    private boolean listMoved = false;
    private float listDownY;
    private float listLastY;
    private final float dragSlop;
    private final Paint shopPanelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shopBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint statPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint buttonPressedPaint = new Paint();
    private final Paint accentPressedPaint = new Paint();
    private final Paint darkTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Press feedback: where a finger is down on the screen (buttons and shop rows light up)
    private boolean touchDown = false;
    private float touchX;
    private float touchY;

    // SETTINGS > UPDATE FROM GITHUB
    final GitHubUpdater updater;
    volatile String updateStatus = "";   // last message from the updater, shown on SETTINGS
    private volatile String updateAvailableTag = null;     // set when GitHub has a newer release than this install
    private volatile boolean updatePromptDismissed = false; // LATER was pressed during this app session

    private boolean tutorialSeen = false;               // saved; never show the first-round tutorial again
    private boolean tutorialActive = false;             // overlay is on screen and pauses the round
    private int tutorialPage = 0;
    // State of the sample FIRE button on the tutorial's FIRE page (separate from the real button)
    private int tutFirePointer = -1;
    private long tutFireDownMs = 0L;
    private boolean tutAutoFire = false;
    private boolean tutFirePressed = false;

    // Hold-to-buy in the shop: holding a row keeps buying it
    private static final long HOLD_DELAY_MS = 350L;    // hold this long before repeat-buying starts
    private static final long HOLD_REPEAT_MS = 110L;   // then buy again this often
    private int holdRow = -1;        // shop row under the finger while it is held
    private int shopHoldRow = -1;    // consumable shop row held down (repeat-buys)
    private long shopHoldNextMs = 0L;
    private long holdNextMs = 0L;    // when the next repeat purchase is due
    private int holdBuys = 0;        // purchases made during the current hold

    // Main boss variants by spawn number: Toxic, Healer, Colossus, then Toxic again, and so on
    private static final int VARIANT_TOXIC = 0;
    private static final int VARIANT_HEALER = 1;
    private static final int VARIANT_COLOSSUS = 2;
    private static final String[] VARIANT_NAMES = {"Toxic", "Healer", "Colossus"};
    private static final float TOXIC_COOLDOWN = 6f;
    private static final float TOXIC_DURATION = 4f;       // seconds the poison lasts
    private static final float TOXIC_BASE_DPS = 6f;       // poison damage per second at boss level 1
    private static final float TOXIC_RADIUS = 120f;
    private static final float HEALER_BASE_AURA = 340f;          // healing aura radius for the first healer (was 260)
    private static final float HEALER_AURA_GROWTH = 0.15f;       // +15% aura radius per boss number after the first
    private static final float TOXIC_ORBIT_RADIUS = 240f;        // Toxic circles the player at this distance
    private static final float TOXIC_ORBIT_SPEED_MULT = 3f;      // orbit turns faster than its walking speed
    private static final float ENEMY_SHOT_RADIUS = 12f;
    private static final float ENEMY_SHOT_SPEED = 380f;          // poison orbs fly at the player
    private static final float HEALER_HEAL_PER_SEC = 0.03f;      // share of an enemy's max health healed per second
    private static final float HEALER_SPAWN_CLEARANCE = 320f;    // healers spawn at least this far from the player
    private static final float COLOSSUS_RADIUS = 110f;
    private static final float COLOSSUS_HEALTH_MULT = 4f;        // health compared with a normal main boss
    private static final float COLOSSUS_SHIELD_FRACTION = 0.5f;  // shield pool, as a share of its health
    private static final float COLOSSUS_MIN_SPEED = 0.4f;        // speed multiplier at full health
    private static final float COLOSSUS_SPEED_GAIN = 2.4f;       // extra multiplier as health drops (2.8x at zero)
    private static final float MAIN_BOSS_BUFF = 1.5f;            // all main bosses: +50% health, contact damage, poison and heal
    // Main bosses grow with every boss spawned this round (normal enemies do not). Each boss number adds
    // this much to its health, contact damage and poison. Health also grows faster with time than normal enemies.
    private static final float BOSS_LEVEL_GROWTH = 0.5f;         // +50% per boss number after the first
    private static final float BOSS_BASE_HEALTH = 700f;          // main boss base health (was 350)
    private static final float BOSS_BASE_DAMAGE = 60f;           // main boss base contact damage (was 30)
    private static final float BOSS_CLEAR_BONUS = 1f;            // +1 boss base stat per enemy cleared by a boss spawn
    private float bossBaseBonus = 0f;                             // run total from boss spawn clears

    // Poison: a cloud is thrown at the player, then poisons them for a few seconds
    private float poisonLeft = 0f;       // seconds of poison remaining
    private float poisonDps = 0f;        // poison damage per second

    private final Paint toxicBossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint healerBossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint colossusBossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint healAuraPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudBarBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudHealthPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hudShieldPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint poisonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shieldRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    // Persistent tracking
    private int highscore = 0;                 // most kills in a single round
    private float totalRoundTime = 0f;         // seconds spent in rounds, all time
    private float longestRound = 0f;           // longest single round, seconds
    private final int[] killsByType = new int[ENEMY_TYPE_COUNT];

    // Boss / Mini-Boss timers
    private float nextMiniBossTime = 30f;   // first mini boss at 30s
    private float nextBossTime = 60f;       // first boss check at 60s
    private boolean lastMiniBossKilled = true; // start true so first boss can appear
    private boolean miniBossAlive = false;
    private boolean bossAlive = false;

    // Stat menu: spends Stat Codes on one of 3 random run stats. Open only during a round.
    private boolean statMenuOpen = false;
    private final int[] statOffers = new int[STAT_OFFER_COUNT];   // stat indices shown in the menu

    // Every 3 minutes enemies lose half their movement speed. The speed lost is added as a flat
    // amount to every enemy's health, contact damage and reward (not speed or size).
    private static final float ENEMY_SCALE_INTERVAL = 180f;
    private float nextEnemyScaleTime = ENEMY_SCALE_INTERVAL;
    // Enemy speed climbs at ENEMY_SPEED_PER_SEC from where the current cycle began. Each scaling step drops it
    // to a share of the peak it reached, so it stays bounded and each cycle starts above the one before.
    private static final float ENEMY_SPEED_RESET_FRACTION = 0.5f;
    private int enemyScaleSteps = 0;                                 // scaling steps taken this run
    private float enemyCycleStartSpeed = ENEMY_BASE_SPEED;           // base speed when the current cycle began
    private float enemyCycleStartTime = 0f;                          // game time when the current cycle began
    private float enemyFlatBonus = 0f;        // flat amount added to new and existing enemy stats

    // Every 4 minutes the world zooms out a little: everything looks smaller, and the play area grows
    private static final float ZOOM_INTERVAL = 240f;
    // Spawn surge: every 4 minutes, enemies spawn much faster for a short time (see update)
    private static final float SURGE_INTERVAL = 240f;
    private static final float SURGE_TIME = 5f;
    private static final float SURGE_SPAWN_MULT = 5f;
    private static final float SURGE_STRENGTH_MULT = 2f;   // health and damage of surge enemies
    private static final float ZOOM_STEP = 0.95f;
    private static final float ZOOM_MIN = 0.5f;
    private static final float ZOOM_ANIM_TIME = 3f;     // the zoom eases from the old value to the new one over this many seconds
    private float nextZoomTime = ZOOM_INTERVAL;
    private float worldZoom = 1f;
    private float zoomFrom = 1f;        // zoom when the current easing started
    private float zoomTo = 1f;          // zoom the current easing is heading for
    private float zoomAnimTime = ZOOM_ANIM_TIME;   // seconds into the current easing (done once it reaches ZOOM_ANIM_TIME)

    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<EnemyShot> enemyShots = new ArrayList<>();   // Toxic poison orbs in flight
    private final int[] runStatStacks = new int[RUN_STAT_COUNT];   // Mini-Boss drops this run
    private final int[] legendaryStacks = new int[LEG_COUNT];      // Main Boss drops this run
    private String bannerText = "";
    private float bannerTimer = 0f;
    private float buffLineY = 0f;        // baseline of the buff line, eased toward its target each frame
    private boolean buffLineReady = false;
    // Combat feedback: X marks where a crit killed something (screen space), dodge shake and text
    // Each mark: {screenX, screenY, timeLeft, tier, damage, driftX, driftY, delayLeft}. Marks drift and fade; a
    // mark waits out its delayLeft before it starts (crit marks use this to stagger after the damage mark).
    private final List<float[]> critMarks = new ArrayList<>();
    // Damage indicator: one per hit, same spawn, duration and cleanup as the crit X. Shown as a number or a dot (settings).
    private final List<float[]> damageMarks = new ArrayList<>();
    private final Paint damageNumberPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final float DAMAGE_DOT_RADIUS = 9f;           // radius of the dot shown in DOT mode
    private float dodgeShakeTimer = 0f;
    private float dodgeTextTimer = 0f;
    private static final float DODGE_SHAKE_TIME = 0.35f;
    private static final float DODGE_TEXT_TIME = 0.6f;
    private static final float CRIT_MARK_TIME = 0.8f;
    private static final float INDICATOR_DRIFT_SPEED = 40f;       // px/s, in a random direction per mark
    private static final float INDICATOR_STAGGER_MIN = 0.05f;     // crit marks wait this long after the damage mark
    private static final float INDICATOR_STAGGER_MAX = 0.15f;
    private final Paint critPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tutHighlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);   // outline around the HUD piece a tutorial page covers
    private final Paint bannerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Enemy> enemies = new ArrayList<>();
    private final Random random = new Random();

    // Paints
    private final Paint playerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint playerStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);    // the spiral shape is a thick line
    private final Paint playerOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);   // light edge so a black player shows on the dark background
    private final Paint tileIconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);        // shape and colour icons on the cosmetics screen
    private final Paint enemyStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);     // spiral-shaped enemies are drawn as a line
    private final Paint shieldPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint enemyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint miniBossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint projectilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tankPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint runnerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Paint smallText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barBgPaint = new Paint();
    private final Paint barFgPaint = new Paint();
    private final Paint buttonPaint = new Paint();
    private final Paint accentPaint = new Paint();
    private final Paint dimPaint = new Paint();
    private final Paint aimPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint firePressedPaint = new Paint();

    public GameView(Context context) {
        super(context);
        getHolder().addCallback(this);
        setFocusable(true);

        playerPaint.setColor(Color.parseColor("#4FC3F7"));
        shieldPaint.setColor(Color.parseColor("#81D4FA"));
        shieldPaint.setStyle(Paint.Style.STROKE);
        shieldPaint.setStrokeWidth(8f);

        enemyPaint.setColor(Color.parseColor("#EF5350"));       // normal red
        miniBossPaint.setColor(Color.parseColor("#AB47BC"));    // purple
        bossPaint.setColor(Color.parseColor("#FF6F00"));        // deep orange

        projectilePaint.setColor(Color.parseColor("#FFEE58"));
        tankPaint.setColor(Color.parseColor("#4DB6AC"));        // teal - big and slow
        runnerPaint.setColor(Color.parseColor("#FF4081"));      // pink - small and fast
        invulnPaint.setStyle(Paint.Style.STROKE);
        invulnPaint.setStrokeWidth(6f);
        invulnPaint.setColor(Color.WHITE);
        invulnPaint.setAlpha(160);
        explodePaint.setColor(0xFFFFAB40);                       // amber - exploder zone
        hudStaminaPaint.setColor(0xFFFFD54F);

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(42f);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);

        smallText.setColor(Color.WHITE);
        smallText.setTextSize(26f);

        barBgPaint.setColor(Color.DKGRAY);
        barFgPaint.setColor(Color.GREEN);
        buttonPaint.setColor(COLOR_BUTTON);
        buttonPressedPaint.setColor(COLOR_BUTTON_PRESSED);
        accentPaint.setColor(COLOR_ACCENT);
        accentPressedPaint.setColor(COLOR_ACCENT_PRESSED);
        darkTextPaint.setColor(COLOR_TEXT_ON_ACCENT);
        darkTextPaint.setTextSize(48f);
        darkTextPaint.setTypeface(Typeface.DEFAULT_BOLD);
        dimPaint.setColor(Color.argb(170, 0, 0, 0));
        aimPaint.setColor(Color.parseColor("#FFFFFF"));
        firePressedPaint.setColor(Color.parseColor("#EF5350"));   // shown while FIRE is held

        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);

        dragSlop = 10f * context.getResources().getDisplayMetrics().density;
        updater = new GitHubUpdater(context);
        // Check for a newer release each time the game opens; the prompt shows on the main menu
        updater.checkForNewerRelease(tag -> updateAvailableTag = tag);
        shopPanelPaint.setColor(COLOR_PANEL);
        shopBorderPaint.setColor(COLOR_ACCENT);
        shopBorderPaint.setStyle(Paint.Style.STROKE);
        shopBorderPaint.setStrokeWidth(6f);

        toxicBossPaint.setColor(Color.parseColor("#7CB342"));     // green: Toxic boss
        healerBossPaint.setColor(Color.parseColor("#B2EBF2"));    // pale cyan: Healer boss
        colossusBossPaint.setColor(Color.parseColor("#607D8B"));  // steel grey: Colossus boss
        healAuraPaint.setColor(Color.parseColor("#B2EBF2"));
        healAuraPaint.setAlpha(45);                               // translucent healing aura
        poisonPaint.setColor(Color.parseColor("#7CB342"));
        poisonPaint.setAlpha(70);                                 // translucent poison cloud
        shieldRingPaint.setColor(Color.parseColor("#29B6F6"));    // blue ring: Colossus shield is up
        shieldRingPaint.setStyle(Paint.Style.STROKE);
        shieldRingPaint.setStrokeWidth(10f);

        hudBgPaint.setColor(Color.argb(160, 11, 26, 46));        // HUD strip: the background blue, see-through
        hudBarBgPaint.setColor(Color.argb(190, 30, 42, 64));
        hudHealthPaint.setColor(Color.parseColor("#66BB6A"));
        hudShieldPaint.setColor(Color.parseColor("#29B6F6"));

        loadUpgrades();
        applyUpgrades();
        loadRun();
    }

    private void applyUpgrades() {
        maxHealth           = (float) (100f  * Math.pow(1.5, healthLevel));
        maxShield           = (float) (40f   * Math.pow(1.5, shieldLevel));
        attackDamage        = (float) (12f   * Math.pow(1.5, attackLevel));
        attackSpeed         = (float) (1.0f  * Math.pow(1.5, attackSpeedLevel));
        projectileSpeed     = (float) (600f  * Math.pow(1.125, projectileSpeedLevel));   // +12.5% per level (was +50%)
        shieldRegen         = (float) (2.0f  * Math.pow(1.5, shieldRegenLevel));
        shieldRegenDelay    = (float) (3.0f  / Math.pow(1.5, shieldRegenDelayLevel));
        movementSpeed       = (float) (BASE_MOVEMENT_SPEED * Math.pow(1.5, movementSpeedLevel));
        greedMultiplier     = (float) Math.pow(1.4, greedLevel);
        critChance          = critChanceLevel / 100f;
        critDamage          = CRIT_DAMAGE_BASE + CRIT_DAMAGE_PER_LEVEL * critDamageLevel;
        // Run-only Mini-Boss drops scale the base stats (they are zero outside a run)
        attackDamage       *= runBonus(RUN_STAT_ATTACK);
        attackSpeed        *= runBonus(RUN_STAT_ATTACK_SPEED);
        projectileSpeed    *= runBonus(RUN_STAT_PROJ_SPEED);
        maxHealth          *= runBonus(RUN_STAT_MAX_HEALTH);
        maxShield          *= runBonus(RUN_STAT_MAX_SHIELD);
        movementSpeed      *= runBonus(RUN_STAT_MOVE_SPEED);
        shieldRegen        *= runBonus(RUN_STAT_SHIELD_REGEN);
        shieldRegenDelay   /= runBonus(RUN_STAT_REGEN_DELAY);   // a bonus shortens the delay
        critDamage         *= runBonus(RUN_STAT_CRIT_DAMAGE);
        greedMultiplier    *= runBonus(RUN_STAT_GREED);
        // Crit chance: each stack adds +25 percentage points. Values above 100% become super and hyper crit.
        critChance         += RUN_STAT_BONUS * runStatStacks[RUN_STAT_CRIT_CHANCE];
        // Accuracy: base plus 25 percentage points per stack
        accuracy            = ACCURACY_BASE + ACCURACY_SHOP_STEP * accuracyLevel
                              + RUN_STAT_BONUS * runStatStacks[RUN_STAT_ACCURACY];
        // Starts at 0; first upgrade gives 1 HP/min, then ×1.5 per level like the other stats.
        // Stored per second for the update loop (÷60).
        healthRegen         = healthRegenLevel == 0 ? 0f : (float) (Math.pow(1.5, healthRegenLevel - 1) / 60.0);
        // Run stat: each stack adds 1 HP/min (flat, since the base is 0)
        healthRegen        += runStatStacks[RUN_STAT_HEALTH_REGEN] / 60f;
        maxStamina          = (float) (STAMINA_BASE * Math.pow(STAMINA_GROWTH, staminaLevel));
        currentStamina      = maxStamina;

        currentHealth = maxHealth;
        currentShield = maxShield;
    }

    // Upgrade levels plus the run stat (Dodge stat code). Capped at 100%.
    // Dodge from the Dodge stat code. Each stack helps less than the one before, and the total approaches
    // STAT_DODGE_CAP without reaching it. The upgrade adds up to 50% on top, so dodge stays below 100%.
    private float dodgeStatBonus(int stacks) {
        return STAT_DODGE_CAP * (1f - (float) Math.exp(-RUN_DODGE_BONUS * stacks / STAT_DODGE_CAP));
    }

    private float dodgeChance() {
        return Math.min(1f, DODGE_PER_LEVEL * dodgeLevel + dodgeStatBonus(runStatStacks[RUN_STAT_DODGE]));
    }

    // Stamina a dodge costs: 100 at base, -10 per Dodge Cost upgrade, never below 1
    private float dodgeCost() {
        return Math.max(DODGE_MIN_COST, DODGE_BASE_COST - DODGE_COST_STEP * dodgeCostLevel);
    }

    // HUD size: text scale (readouts, bars, banner) and button scale, set from HUD_SIZE settings
    private float hudTextScale()   { return HUD_TEXT_SCALES[hudSizeIndex]; }
    private float hudButtonScale() { return HUD_BUTTON_SCALES[hudSizeIndex]; }

    private void loadUpgrades() {
        SharedPreferences prefs = getContext().getSharedPreferences("codebits_save", Context.MODE_PRIVATE);
        healthLevel             = prefs.getInt("healthLevel", 0);
        shieldLevel             = prefs.getInt("shieldLevel", 0);
        attackLevel             = prefs.getInt("attackLevel", 0);
        attackSpeedLevel        = prefs.getInt("attackSpeedLevel", 0);
        projectileSpeedLevel    = prefs.getInt("projectileSpeedLevel", 0);
        shieldRegenLevel        = prefs.getInt("shieldRegenLevel", 0);
        shieldRegenDelayLevel   = prefs.getInt("shieldRegenDelayLevel", 0);
        healthRegenLevel        = prefs.getInt("healthRegenLevel", 0);
        movementSpeedLevel      = prefs.getInt("movementSpeedLevel", 0);
        greedLevel              = prefs.getInt("greedLevel", 0);
        critChanceLevel         = prefs.getInt("critChanceLevel", 0);
        accuracyLevel           = Math.max(0, Math.min(ACCURACY_SHOP_MAX_LEVEL, prefs.getInt("accuracyLevel", 0)));
        // Saves from v8 allowed up to 100; crit damage now caps at 10
        critDamageLevel         = Math.min(CRIT_DAMAGE_MAX_LEVEL, prefs.getInt("critDamageLevel", 0));
        // Stored as a long now. Older saves kept an int under "codeBits", which is read as the fallback.
        codeBits               = prefs.getLong("codeBitsL", prefs.getInt("codeBits", 100)); // new saves start with 100 Code Bits
        statCodes              = prefs.getInt("statCodes", 0);
        for (int i = 0; i < CONS_COUNT; i++) {
            consumableLevel[i]     = prefs.getInt("consLevel_" + i, 0);
            consumableHoldLevel[i] = prefs.getInt("consHold_" + i, 0);
        }
        autoPlacedUnlocked      = prefs.getBoolean("autoUnlocked", false);
        fieldSlotLevel          = prefs.getInt("fieldSlotLevel", 0);
        dodgeLevel              = prefs.getInt("dodgeLevel", 0);
        staminaLevel            = prefs.getInt("staminaLevel", 0);
        dodgeCostLevel          = prefs.getInt("dodgeCostLevel", 0);
        hudSizeIndex            = Math.max(0, Math.min(HUD_SIZE_NAMES.length - 1, prefs.getInt("hudSize", 1)));
        vibrationEnabled        = prefs.getBoolean("vibrationEnabled", true);
        critIndicatorOn         = prefs.getBoolean("critIndicatorOn", true);
        autoNextRound           = prefs.getBoolean("autoNextRound", false);
        damageIndicatorMode     = Math.max(DAMAGE_IND_OFF, Math.min(DAMAGE_IND_DOT, prefs.getInt("damageIndicatorMode", DAMAGE_IND_NUMBERS)));
        multiplierUnlocked      = prefs.getBoolean("multiplierUnlocked", false);
        tutorialSeen            = prefs.getBoolean("tutorialSeen", false);
        cosmeticsUnlocked       = prefs.getBoolean("cosmeticsUnlocked", false);
        shapeOwned              = prefs.getInt("shapeOwned", 1 << PLAYER_SHAPE_CIRCLE);
        colorOwned              = prefs.getInt("colorOwned", 1 << PLAYER_COLOR_BLUE);
        shapeChoice             = Math.max(0, Math.min(PLAYER_SHAPE_COUNT - 1, prefs.getInt("shapeChoice", PLAYER_SHAPE_CIRCLE)));
        colorChoice             = Math.max(0, Math.min(PLAYER_COLOR_COUNT - 1, prefs.getInt("colorChoice", PLAYER_COLOR_BLUE)));
        dotShapeOwned           = prefs.getInt("dotShapeOwned", 1 << PLAYER_SHAPE_CIRCLE);
        dotColorOwned           = prefs.getInt("dotColorOwned", 1 << PLAYER_COLOR_WHITE);
        dotShapeChoice          = Math.max(0, Math.min(PLAYER_SHAPE_COUNT - 1, prefs.getInt("dotShapeChoice", PLAYER_SHAPE_CIRCLE)));
        dotColorChoice          = Math.max(0, Math.min(PLAYER_COLOR_COUNT - 1, prefs.getInt("dotColorChoice", PLAYER_COLOR_WHITE)));
        bgOwned                 = prefs.getInt("bgOwned", 1 << BG_MIDNIGHT);
        bgChoice                = Math.max(0, Math.min(BG_COUNT - 1, prefs.getInt("bgChoice", BG_MIDNIGHT)));
        for (int i = 0; i < ENEMY_TYPE_COUNT; i++) {
            enemyShapeOwned[i]  = prefs.getInt("enemyOwned_" + i, 1 << PLAYER_SHAPE_CIRCLE);
            enemyShapeChoice[i] = Math.max(0, Math.min(PLAYER_SHAPE_COUNT - 1, prefs.getInt("enemyShape_" + i, PLAYER_SHAPE_CIRCLE)));
        }
        rotateCosmeticsWithAim  = prefs.getBoolean("rotateCosmetics", true);
        gameSpeedStep           = Math.max(-2, Math.min(2, prefs.getInt("gameSpeedStep", 0)));
        statAutoSelect          = prefs.getBoolean("statAutoSelect", false);
        applyCosmeticColors();

        highscore               = prefs.getInt("highscore", 0);
        totalRoundTime          = prefs.getFloat("totalRoundTime", 0f);
        longestRound            = prefs.getFloat("longestRound", 0f);
        for (int i = 0; i < ENEMY_TYPE_COUNT; i++) {
            killsByType[i]      = prefs.getInt("kills_" + i, 0);
        }

        if (prefs.contains("codeBitsSpent") || prefs.contains("codeBitsSpentL")) {
            codeBitsSpent = prefs.getLong("codeBitsSpentL", prefs.getInt("codeBitsSpent", 0));
        } else {
            // Older saves predate spend tracking: rebuild it from the levels already bought
            codeBitsSpent = 0;
            int[] levels = {healthLevel, shieldLevel, attackLevel, attackSpeedLevel, projectileSpeedLevel,
                    shieldRegenLevel, shieldRegenDelayLevel, healthRegenLevel, movementSpeedLevel};
            for (int lvl : levels) {
                for (int i = 0; i < lvl; i++) codeBitsSpent += upgradeCost(i);
            }
            for (int i = 0; i < greedLevel; i++) codeBitsSpent += rowCost(GREED_ROW, i);
            for (int i = 0; i < critChanceLevel; i++) codeBitsSpent += rowCost(CRIT_CHANCE_ROW, i);
            for (int i = 0; i < critDamageLevel; i++) codeBitsSpent += rowCost(CRIT_DAMAGE_ROW, i);
            if (multiplierUnlocked) codeBitsSpent += MULTIPLIER_UNLOCK_COST;
        }

        // One-time repair. Code Bits used to be an int, so a balance past 2^31 wrapped to a negative number.
        // Each wrap is exactly 2^32, so adding it back restores the real balance. The flag is saved
        // with the repaired values, so this runs once per save.
        if (!prefs.getBoolean("cbWrapFixed", false)) {
            codeBits = unwrapInt32(codeBits);
            codeBitsSpent = unwrapInt32(codeBitsSpent);
            saveUpgrades();
        }
    }

    // A negative value that came from an int wrap gets 2^32 added until it is back to a real, non-negative amount
    private static long unwrapInt32(long value) {
        long v = value;
        while (v < 0) v += 1L << 32;
        return v;
    }

    void saveUpgrades() {
        SharedPreferences prefs = getContext().getSharedPreferences("codebits_save", Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = prefs.edit()
                .putInt("healthLevel", healthLevel)
                .putInt("shieldLevel", shieldLevel)
                .putInt("attackLevel", attackLevel)
                .putInt("attackSpeedLevel", attackSpeedLevel)
                .putInt("projectileSpeedLevel", projectileSpeedLevel)
                .putInt("shieldRegenLevel", shieldRegenLevel)
                .putInt("shieldRegenDelayLevel", shieldRegenDelayLevel)
                .putInt("healthRegenLevel", healthRegenLevel)
                .putInt("movementSpeedLevel", movementSpeedLevel)
                .putInt("greedLevel", greedLevel)
                .putInt("critChanceLevel", critChanceLevel)
                .putInt("accuracyLevel", accuracyLevel)
                .putInt("critDamageLevel", critDamageLevel)
                .putBoolean("cbWrapFixed", true)
                .putLong("codeBitsL", codeBits)
                .putLong("codeBitsSpentL", codeBitsSpent)
                .putBoolean("cosmeticsUnlocked", cosmeticsUnlocked)
                .putInt("shapeOwned", shapeOwned)
                .putInt("colorOwned", colorOwned)
                .putInt("shapeChoice", shapeChoice)
                .putInt("colorChoice", colorChoice)
                .putInt("bgOwned", bgOwned)
                .putInt("bgChoice", bgChoice)
                .putInt("dotShapeOwned", dotShapeOwned)
                .putInt("dotColorOwned", dotColorOwned)
                .putInt("dotShapeChoice", dotShapeChoice)
                .putInt("dotColorChoice", dotColorChoice)
                .putBoolean("rotateCosmetics", rotateCosmeticsWithAim)
                .putInt("gameSpeedStep", gameSpeedStep)
                .putBoolean("statAutoSelect", statAutoSelect)
                .putInt("statCodes", statCodes)
                .putInt("fieldSlotLevel", fieldSlotLevel)
                .putInt("dodgeLevel", dodgeLevel)
                .putInt("staminaLevel", staminaLevel)
                .putInt("dodgeCostLevel", dodgeCostLevel)
                .putInt("hudSize", hudSizeIndex)
                .putBoolean("multiplierUnlocked", multiplierUnlocked)
                .putBoolean("tutorialSeen", tutorialSeen)
                .putBoolean("vibrationEnabled", vibrationEnabled)
                .putBoolean("critIndicatorOn", critIndicatorOn)
                .putBoolean("autoNextRound", autoNextRound)
                .putInt("damageIndicatorMode", damageIndicatorMode)
                .putInt("highscore", highscore)
                .putFloat("totalRoundTime", totalRoundTime)
                .putFloat("longestRound", longestRound);
        for (int i = 0; i < ENEMY_TYPE_COUNT; i++) {
            ed.putInt("kills_" + i, killsByType[i]);
        }
        for (int i = 0; i < CONS_COUNT; i++) {
            ed.putInt("consLevel_" + i, consumableLevel[i]);
            ed.putInt("consHold_" + i, consumableHoldLevel[i]);
        }
        ed.putBoolean("autoUnlocked", autoPlacedUnlocked);
        for (int i = 0; i < ENEMY_TYPE_COUNT; i++) {
            ed.putInt("enemyOwned_" + i, enemyShapeOwned[i]);
            ed.putInt("enemyShape_" + i, enemyShapeChoice[i]);
        }
        ed.apply();
    }

    private long upgradeCost(int level) {
        return (long) (25 * Math.pow(1.8, level));
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        playerX = homeX();
        playerY = homeY();
        // A Thread can only be started once, so create a fresh one every time the surface comes back
        thread = new GameThread(holder, this);
        thread.setRunning(true);
        thread.start();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        // Stop the game loop before the surface goes away (app backgrounded / screen off)
        if (thread != null) {
            thread.setRunning(false);
            try {
                thread.join(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            thread = null;
        }
        // Don't keep playing a round the player can't see - open the pause menu when they return
        if (roundActive && !isGameOver) {
            paused = true;
        }
        saveUpgrades();
        saveRun();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        updateFireButton(event);
        updateStatHoldTouch(event);
        if (tutorialActive) updateTutorialFire(event);
        updateItemDrag(event);
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) touchPointerId = event.getPointerId(0);
        // Same lock as the game loop so touch handling can't modify lists mid-update
        synchronized (getHolder()) {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    touchDown = true;
                    touchX = event.getX();
                    touchY = event.getY();
                    swipeDownX = event.getX();
                    swipeDownY = event.getY();
                    // The game speed slider is dragged from touch-down; a plain tap on it changes nothing else
                    if (showSettings && (showMenu || paused) && !showResetWarning
                            && inside(settings.gameSpeedSliderRect(), event.getX(), event.getY())) {
                        settingsSliderDragging = true;
                        settings.setGameSpeedFromX(event.getX());
                    }
                    if (showSettings && (showMenu || paused) && !showResetWarning
                            && inside(settings.settingsDamageRect(), event.getX(), event.getY())) {
                        damageSliderDragging = true;
                        settings.setDamageModeFromX(event.getX());
                    }
                    handleTouchDown(event.getX(), event.getY());
                    break;
                case MotionEvent.ACTION_MOVE:
                    touchX = event.getX();
                    touchY = event.getY();
                    handleListDrag(event.getX(), event.getY());
                    if (aimPointerId != -1) {
                        int ai = event.findPointerIndex(aimPointerId);
                        if (ai >= 0) {
                            aimScreenX = event.getX(ai);
                            aimScreenY = event.getY(ai);
                        }
                    }
                    if (settingsSliderDragging) settings.setGameSpeedFromX(event.getX());
                    if (damageSliderDragging) settings.setDamageModeFromX(event.getX());
                    break;
                case MotionEvent.ACTION_UP:
                    touchDown = false;
                    shopHoldRow = -1;
                    if (showUpgradeScreen) handleDeathSwipe(event.getX(), event.getY());
                    handleTouchUp(true);
                    endAim();
                    settings.endSettingsSlider();
                    break;
                case MotionEvent.ACTION_POINTER_UP:
                    if (event.getPointerId(event.getActionIndex()) == aimPointerId) endAim();
                    break;
                case MotionEvent.ACTION_CANCEL:
                    touchDown = false;
                    shopHoldRow = -1;
                    handleTouchUp(false);
                    endAim();
                    settings.endSettingsSlider();
                    break;
            }
        }
        return true;
    }

    private void handleTouchDown(float x, float y) {
        if (tutorialActive) {
            handleTutorialClick(x, y);   // the tutorial overlay takes all touches
            return;
        }
        if (statMenuOpen) {
            handleStatMenuClick(x, y);   // the stat menu takes all touches while it is up
            return;
        }
        if (shopOpen) {
            handleConsumableShopClick(x, y);   // the consumable shop takes all touches while it is up
            return;
        }
        if (updatePromptVisible()) {
            handleUpdatePromptClick(x, y);   // the update prompt takes all touches while it is up
            return;
        }
        listDragging = false;
        listMoved = false;
        if (listScreenActive() && inside(listViewportRect(), x, y)) {
            // Upgrade rows are handled on release so that a drag can scroll without buying
            listDragging = true;
            listMoved = false;
            listDownY = y;
            listLastY = y;
            holdRow = upgradeRowAt(y);
            holdBuys = 0;
            holdNextMs = System.currentTimeMillis() + HOLD_DELAY_MS;
            return;
        }
        if (tappedButton(x, y)) {
            buttonClickVibe();
        }
        if (showMenu) {
            if (showSettings) {
                settings.handleSettingsClick(x, y);
            } else if (showStats) {
                handleStatsClick(x, y);
            } else if (showCharacter) {
                handleCharacterClick(x, y);
            } else if (showCosmetics) {
                handleCosmeticsClick(x, y);
            } else {
                handleMenuClick(x, y);
            }
        } else if (showUpgradeScreen) {
            handleDeathShopClick(x, y);
        } else if (isGameOver) {
            restartRun();
        } else if (paused) {
            if (showSettings) {
                settings.handleSettingsClick(x, y);
            } else {
                handlePauseClick(x, y);
            }
        } else {
            handleHudClick(x, y);
        }
    }

    // Left swipe moves to the next death-screen page, right swipe back. A swipe never buys a row.
    private void handleDeathSwipe(float x, float y) {
        float dx = x - swipeDownX;
        float dy = y - swipeDownY;
        float minSwipe = SWIPE_MIN_DP * getResources().getDisplayMetrics().density;
        if (Math.abs(dx) < minSwipe || Math.abs(dx) < 1.5f * Math.abs(dy)) return;
        listMoved = true;
        if (dx < 0f) {
            deathPage = Math.min(DEATH_PAGES - 1, deathPage + 1);
        } else {
            deathPage = Math.max(0, deathPage - 1);
        }
    }

    private void handleListDrag(float x, float y) {
        if (!listDragging) return;
        float dy = y - listLastY;
        listLastY = y;
        if (!listMoved && (Math.abs(y - listDownY) > dragSlop || Math.abs(x - swipeDownX) > dragSlop)) listMoved = true;
        if (listMoved) {
            listScroll = Math.max(0f, Math.min(maxListScroll(), listScroll - dy));
        }
    }

    // Called every frame: a row held without dragging keeps buying, after a short delay
    private void updateShopHold() {
        if (!listDragging || listMoved || holdRow < 0) return;
        long now = System.currentTimeMillis();
        if (now < holdNextMs) return;
        buyUpgrade(holdRow);
        holdBuys++;
        holdNextMs = now + HOLD_REPEAT_MS;
    }

    private void handleTouchUp(boolean released) {
        if (!listDragging) return;
        listDragging = false;
        holdRow = -1;
        // A quick tap buys once. A press that already repeat-bought during the hold does not buy again.
        if (released && !listMoved && holdBuys == 0) {
            int row = upgradeRowAt(listDownY);
            if (row >= 0) {
                buttonClickVibe();
                resetArmed = false;
                buyUpgrade(row);
            }
        }
    }

    private float homeX() { return getWidth() / 2f; }
    private float homeY() { return getHeight() / 2f; }

    // The visible play area in world units. The world zooms out around the player every 4 minutes
    // (worldZoom < 1), so the area shown grows while everything in it looks smaller.
    private float worldLeft()   { return homeX() - getWidth() / 2f / worldZoom; }
    private float worldRight()  { return homeX() + getWidth() / 2f / worldZoom; }
    private float worldTop()    { return homeY() - getHeight() / 2f / worldZoom; }
    private float worldBottom() { return homeY() + getHeight() / 2f / worldZoom; }

    float[] menuButtonRect(float top) {
        float w = getWidth() * 0.6f;
        float h = 120f;
        float left = (getWidth() - w) / 2f;
        return new float[]{left, top, left + w, top + h};
    }

    // Main menu
    float[] startButtonRect()     { return menuButtonRect(getHeight() * 0.42f); }
    float[] settingsButtonRect()  { return menuButtonRect(getHeight() * 0.42f + 150f); }
    float[] statsButtonRect()     { return menuButtonRect(getHeight() * 0.42f + 300f); }
    float[] characterButtonRect() { return menuButtonRect(getHeight() * 0.42f + 450f); }
    float[] cosmeticsButtonRect() { return menuButtonRect(getHeight() * 0.42f + 600f); }

    float[] wideButtonRect(float top) {
        return new float[]{getWidth() * 0.1f, top, getWidth() * 0.9f, top + 120f};
    }
    // Stats screen
    float[] statsBackRect()       { return menuButtonRect(getHeight() * 0.82f); }
    // Character screen: RESET sits inside the shop border, BACK sits below it
    private float[] characterResetRect()  { return shopFooterRect(); }
    float[] characterBackRect()   { return menuButtonRect(getHeight() * 0.86f); }
    // In-round pause menu
    // The pause layout sits 1 cm higher than it used to. The physical size comes from the screen's ydpi.
    private float pauseLiftPx() { return cmToPx(1f); }
    // Physical centimetres to screen pixels, from the screen's vertical density
    float cmToPx(float cm) { return cm * getResources().getDisplayMetrics().ydpi / 2.54f; }
    float[] pauseResumeRect()     { return menuButtonRect(getHeight() * 0.40f - pauseLiftPx()); }
    float[] pauseSettingsRect()   { return menuButtonRect(getHeight() * 0.40f + 150f - pauseLiftPx()); }
    float[] pauseMainMenuRect()   { return menuButtonRect(getHeight() * 0.40f + 300f - pauseLiftPx()); }
    float[] pauseNewRunRect()     { return menuButtonRect(getHeight() * 0.40f + 450f - pauseLiftPx()); }
    // In-round MENU button, bottom-left corner
    // HUD buttons keep their centre and scale with the HUD button size setting
    private float[] scaledHudRect(float l, float t, float r, float b) {
        float s = hudButtonScale();
        float cx = (l + r) / 2f;
        float cy = (t + b) / 2f;
        float hw = (r - l) / 2f * s;
        float hh = (b - t) / 2f * s;
        return new float[]{cx - hw, cy - hh, cx + hw, cy + hh};
    }

    private float[] hudMenuRect()         { return scaledHudRect(30f, getHeight() - 150f, 260f, getHeight() - 40f); }
    // In-round FIRE button, bottom-right corner (hold to shoot)
    private float[] fireButtonRect()      { return scaledHudRect(getWidth() - 260f, getHeight() - 150f, getWidth() - 30f, getHeight() - 40f); }
    // In-round STAT button, next to MENU: opens the stat menu to spend Stat Codes
    private float[] hudStatRect()         { return scaledHudRect(280f, getHeight() - 150f, 510f, getHeight() - 40f); }

    // Stat menu: a panel with 3 offers and a CLOSE button
    private float[] statMenuPanelRect() {
        float top = getHeight() * 0.22f;
        return new float[]{SHOP_MARGIN, top, getWidth() - SHOP_MARGIN, top + 760f};
    }

    private float[] statOfferRect(int i) {
        float[] p = statMenuPanelRect();
        float top = p[1] + 175f + i * 140f;
        return new float[]{p[0] + 30f, top, p[2] - 30f, top + 120f};
    }


    private float[] statCloseRect() {
        float[] p = statMenuPanelRect();
        return new float[]{p[0] + 30f, p[3] - 120f, p[2] - 30f, p[3] - 30f};
    }

    // FIRE button input:
    //  - hold: shoot while a finger is on the button
    //  - quick tap: toggles AUTO on or off (AUTO keeps firing after release)
    // Menus stop shooting but never change AUTO, so it is still on when the menu closes.
    private void updateFireButton(MotionEvent event) {
        // The FIRE button only works during a round
        if (showMenu || showUpgradeScreen || paused || tutorialActive || statMenuOpen || shopOpen) {
            firePointerId = -1;
            firePressed = false;
            return;
        }

        int action = event.getActionMasked();
        int idx = event.getActionIndex();

        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (firePointerId == -1 && inside(fireButtonRect(), event.getX(idx), event.getY(idx))) {
                    firePointerId = event.getPointerId(idx);
                    fireDownMs = System.currentTimeMillis();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (firePointerId != -1 && event.getPointerId(idx) == firePointerId) {
                    if (System.currentTimeMillis() - fireDownMs < FIRE_TAP_MAX_MS) {
                        autoFire = !autoFire;   // a quick tap toggles AUTO
                    }
                    firePointerId = -1;
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                firePointerId = -1;
                break;
        }
        firePressed = firePointerId != -1 || autoFire;
    }

    // STAT button: a tap opens the stat menu; holding it toggles AUTO STAT. The hold is checked in
    // updateStatHold() each frame, so the toggle happens while the finger is still down.
    private void updateStatHoldTouch(MotionEvent event) {
        int action = event.getActionMasked();
        int idx = event.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (statHoldPointerId == -1 && inRound() && inside(hudStatRect(), event.getX(idx), event.getY(idx))) {
                    statHoldPointerId = event.getPointerId(idx);
                    statHoldStartMs = System.currentTimeMillis();
                    statHoldDone = false;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (statHoldPointerId != -1 && event.getPointerId(idx) == statHoldPointerId) statHoldPointerId = -1;
                break;
            case MotionEvent.ACTION_CANCEL:
                statHoldPointerId = -1;
                break;
        }
    }

    private void updateStatHold() {
        if (statHoldPointerId == -1 || statHoldDone || !inRound()) return;
        if (System.currentTimeMillis() - statHoldStartMs >= STAT_HOLD_MS) {
            statHoldDone = true;
            statAutoSelect = !statAutoSelect;
            saveUpgrades();
            showBanner(statAutoSelect ? "AUTO STAT ON" : "AUTO STAT OFF");
        }
    }

    // True during a round, when the HUD buttons (and so the STAT button) are active
    private boolean inRound() {
        return !(showMenu || isGameOver || showUpgradeScreen || paused || tutorialActive || statMenuOpen || shopOpen);
    }

    static boolean inside(float[] r, float x, float y) {
        return x >= r[0] && x <= r[2] && y >= r[1] && y <= r[3];
    }

    private void handleMenuClick(float x, float y) {
        if (inside(startButtonRect(), x, y)) {
            showMenu = false;
            // A run in progress carries on where it was. Only a death ends it.
            if (!runInProgress()) restartRun();
        } else if (inside(settingsButtonRect(), x, y)) {
            showSettings = true;
        } else if (inside(statsButtonRect(), x, y)) {
            showStats = true;
        } else if (inside(characterButtonRect(), x, y)) {
            showCharacter = true;
            resetArmed = false;
            listScroll = 0f;
        } else if (inside(cosmeticsButtonRect(), x, y)) {
            showCosmetics = true;
        }
    }

    private void handleStatsClick(float x, float y) {
        if (inside(statsBackRect(), x, y)) {
            showStats = false;
        }
    }

    private void handleCharacterClick(float x, float y) {
        if (inside(characterBackRect(), x, y)) {
            showCharacter = false;
            resetArmed = false;
            return;
        }
        if (inside(unlockAllRect(), x, y)) {
            unlockAllStats();
            resetArmed = false;
            return;
        }
        if (inside(characterResetRect(), x, y)) {
            if (resetArmed) {
                resetStats();
                resetArmed = false;
            } else {
                resetArmed = true;   // needs a second tap so it can't be hit by accident
            }
            return;
        }
        resetArmed = false;
    }

    private void handleDeathShopClick(float x, float y) {
        if (deathPage == 0 && inside(autoNextRect(), x, y)) {
            toggleAutoNextRound();
            return;
        }
        if (deathPage == 0 && inside(unlockAllRect(), x, y)) {
            unlockAllStats();
            return;
        }
        if (inside(deathMenuRect(), x, y)) {
            goToMainMenuFromDeath();
        } else if (inside(deathStartRect(), x, y)) {
            showUpgradeScreen = false;
            restartRun();
        }
    }


    // Touch aiming: a touch on the play field (not on a HUD button or an open inventory) aims at that spot
    // and fires while the finger stays down. Auto aim takes over again on release.
    private boolean inAimZone(float x, float y) {
        return y > 170f && y < getHeight() - 160f;
    }

    private void beginAim(float x, float y) {
        aimPointerId = touchPointerId;
        aimScreenX = x;
        aimScreenY = y;
    }

    private void endAim() {
        aimPointerId = -1;
    }



    private void handleHudClick(float x, float y) {
        boolean onHud = inside(hudMenuRect(), x, y) || inside(hudStatRect(), x, y) || inside(hudShopRect(), x, y)
                || inside(bagButtonRect(), x, y) || (inventoryOpen && inside(inventoryPanelRect(), x, y));
        if (!onHud && inAimZone(x, y)) {
            beginAim(x, y);
            return;
        }
        if (inside(hudMenuRect(), x, y)) {
            paused = true;
        } else if (inside(hudStatRect(), x, y)) {
            if (!statHoldDone) openStatMenu();   // a press that toggled AUTO STAT does not open the menu
        } else if (inside(hudShopRect(), x, y)) {
            openConsumableShop();
        } else if (inside(bagButtonRect(), x, y)) {
            inventoryOpen = !inventoryOpen;
        } else if (inventoryOpen) {
            // Pressing a slot starts a drag; releasing it on the field places the item
            for (int i = 0; i < CONS_COUNT; i++) {
                if (inside(inventorySlotRect(i), x, y) && consumableInventory[i] > 0) {
                    startItemDrag(i, x, y);
                    return;
                }
            }
        }
    }

    // Stat menu: tap one of the 3 offers to spend a Stat Code on it, or CLOSE to keep the codes
    private void handleStatMenuClick(float x, float y) {
        for (int i = 0; i < STAT_OFFER_COUNT; i++) {
            if (inside(statOfferRect(i), x, y)) {
                buttonClickVibe();
                buyStatUpgrade(i);
                return;
            }
        }
        if (inside(statCloseRect(), x, y)) {
            buttonClickVibe();
            statMenuOpen = false;
        }
    }

    private void handlePauseClick(float x, float y) {
        if (inside(pauseResumeRect(), x, y)) {
            paused = false;
        } else if (inside(pauseSettingsRect(), x, y)) {
            showSettings = true;
        } else if (inside(pauseNewRunRect(), x, y)) {
            // Ends the run now: same as a death, so the end-of-round screen shows its stats
            paused = false;
            isGameOver = true;
            showUpgradeScreen = true;
            listScroll = 0f;
            endRound();
        } else if (inside(pauseMainMenuRect(), x, y)) {
            // Leaving to the menu keeps the run: it is saved and resumed with CONTINUE RUN
            saveRun();
            paused = false;
            isGameOver = false;
            showUpgradeScreen = false;
            showSettings = false;
            showStats = false;
            showCharacter = false;
            showCosmetics = false;
            showMenu = true;
        }
    }

    // True if the touch lands on a button on the current screen (used for click feedback)
    private boolean tappedButton(float x, float y) {
        if (showMenu) {
            if (showSettings) {
                return settings.tappedSettingsButton(x, y);
            }
            if (showStats) {
                return inside(statsBackRect(), x, y);
            }
            if (showCharacter) {
                return inside(characterBackRect(), x, y) || inside(characterResetRect(), x, y);
            }
            if (showCosmetics) {
                return inside(cosmeticsBackRect(), x, y) || (!cosmeticsUnlocked && inside(cosmeticsUnlockRect(), x, y));
            }
            return inside(startButtonRect(), x, y) || inside(settingsButtonRect(), x, y)
                    || inside(statsButtonRect(), x, y) || inside(characterButtonRect(), x, y)
                    || inside(cosmeticsButtonRect(), x, y);
        }
        if (showUpgradeScreen) {
            return inside(shopFooterRect(), x, y);
        }
        if (paused) {
            if (showSettings) {
                return settings.tappedSettingsButton(x, y);
            }
            return inside(pauseResumeRect(), x, y) || inside(pauseSettingsRect(), x, y)
                    || inside(pauseMainMenuRect(), x, y) || inside(pauseNewRunRect(), x, y);
        }
        return inside(hudMenuRect(), x, y) || inside(hudStatRect(), x, y) || inside(hudShopRect(), x, y)
                || inside(bagButtonRect(), x, y);
    }

    // Short tap feedback when a button is pressed (respects the vibration setting)
    private void buttonClickVibe() {
        if (!vibrationEnabled || vibrator == null || !vibrator.hasVibrator()) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(12L, 40));
        } else {
            vibrator.vibrate(12L);
        }
    }

    // ===== Upgrade shop =====

    // The shop border: a rounded panel from the top of the screen down to the bottom button.
    // The character screen stops above BACK; the death shop runs to the bottom of the screen.
    private float[] shopPanelRect() {
        float bottom = showMenu ? getHeight() * 0.84f : getHeight() - 24f;
        return new float[]{SHOP_MARGIN, 24f, getWidth() - SHOP_MARGIN, bottom};
    }

    // Bottom button inside the border (RESET STATS or START NEXT RUN)
    private float[] shopFooterRect() {
        float[] p = shopPanelRect();
        return new float[]{p[0] + 30f, p[3] - 150f, p[2] - 30f, p[3] - 30f};
    }

    // Scrollable area for the upgrade rows, between the header and the footer
    private float[] listViewportRect() {
        float[] p = shopPanelRect();
        // The death shop has an UNLOCK ALL bar above the list
        boolean barShown = showUpgradeScreen || (showMenu && showCharacter);   // death shop and character menu
        float bar = barShown ? SHOP_UNLOCK_BAR_H : 0f;
        float autoBar = (showUpgradeScreen && deathPage == 0) ? AUTO_NEXT_BAR_H : 0f;
        return new float[]{p[0] + 10f, p[1] + SHOP_HEADER_H + bar, p[2] - 10f, p[3] - SHOP_FOOTER_H - autoBar};
    }

    // Auto Next Round toggle on the death shop, between the list and the footer
    private float[] autoNextRect() {
        float[] p = shopPanelRect();
        return new float[]{p[0] + 30f, p[3] - SHOP_FOOTER_H - AUTO_NEXT_BAR_H + 8f, p[2] - 30f, p[3] - SHOP_FOOTER_H - 8f};
    }

    // Tap to turn Auto Next Round on or off. When on, the countdown shows here after a run ends.
    private void toggleAutoNextRound() {
        autoNextRound = !autoNextRound;
        autoNextTimer = -1f;
        buttonClickVibe();
        saveUpgrades();
    }

    private void drawAutoNextToggle(Canvas canvas) {
        String label = !autoNextRound ? "AUTO NEXT ROUND: OFF"
                : "AUTO NEXT ROUND: ON  (next in " + (int) Math.ceil(autoNextTimer < 0f ? AUTO_NEXT_DELAY : autoNextTimer) + "s)";
        drawButtonFace(canvas, autoNextRect(), label, autoNextRound, 0.8f);
    }

    // UNLOCK ALL bar on the death shop, between the header and the list
    private float[] unlockAllRect() {
        float top = shopPanelRect()[1] + SHOP_HEADER_H + 8f;
        return new float[]{SHOP_MARGIN + 30f, top, getWidth() - SHOP_MARGIN - 30f, top + SHOP_UNLOCK_BAR_H - 16f};
    }

    // Cost of every level still missing from the character stats that are not maxed out yet
    private long unlockAllStatsCost() {
        long total = 0;
        // One-time unlocks: the Damage Multiplier and Auto Placer
        if (!multiplierUnlocked) total += MULTIPLIER_UNLOCK_COST;
        if (!autoPlacedUnlocked) total += AUTO_UNLOCK_COST;
        for (int row : STAT_UPGRADE_ROWS) {
            int maxLevel = maxLevel(row);
            for (int level = rowLevel(row); level < maxLevel; level++) {
                total += rowCost(row, level);
            }
        }
        return total;
    }

    private boolean allStatsMaxed() {
        if (!multiplierUnlocked || !autoPlacedUnlocked) return false;
        for (int row : STAT_UPGRADE_ROWS) {
            if (rowLevel(row) < maxLevel(row)) return false;
        }
        return true;
    }

    // Buys every missing level of the character stats, for the total from unlockAllStatsCost().
    // Only stats are included: not the Damage Multiplier, consumables, field slots or Auto Placer.
    private void unlockAllStats() {
        long cost = unlockAllStatsCost();
        if (cost <= 0) return;
        if (codeBits < cost) {
            showBanner("Need " + formatNumber(cost) + " Code Bits");
            return;
        }
        codeBits -= cost;
        codeBitsSpent += cost;
        multiplierUnlocked = true;
        autoPlacedUnlocked = true;   // before the Auto Placer inventory levels, which need it
        for (int row : STAT_UPGRADE_ROWS) {
            while (rowLevel(row) < maxLevel(row)) rowLevelUp(row);
        }
        applyUpgrades();
        buttonClickVibe();
        showBanner("All stats unlocked");
        saveUpgrades();
    }

    private float maxListScroll() {
        float[] v = listViewportRect();
        float content = UPGRADE_ROWS * (ROW_HEIGHT + ROW_GAP) - ROW_GAP;
        return Math.max(0f, content - (v[3] - v[1]));
    }

    // Display order of the upgrade list. Accuracy sits just below Shield (slot 2); rows 2 to 24 move down one slot.
    private static int rowSlot(int row) {
        if (row == ACCURACY_ROW) return 2;
        return row >= 2 && row < ACCURACY_ROW ? row + 1 : row;
    }

    private float upgradeRowTop(int row) {
        return listViewportRect()[1] + rowSlot(row) * (ROW_HEIGHT + ROW_GAP) - listScroll;
    }

    // Returns the upgrade row under y (inside the visible list), or -1
    private int upgradeRowAt(float y) {
        float[] v = listViewportRect();
        if (y < v[1] || y > v[3]) return -1;
        for (int row = 0; row < UPGRADE_ROWS; row++) {
            float top = upgradeRowTop(row);
            if (y >= top && y <= top + ROW_HEIGHT) return row;
        }
        return -1;
    }

    // True while the upgrade list is the visible screen (character screen or death shop)
    private boolean listScreenActive() {
        return showMenu ? (showCharacter && !showSettings && !showStats) : (showUpgradeScreen && deathPage == 0);
    }

    // Highest level a row can reach: crit rows go to 100, consumable rows to 10, everything else to 10
    private int maxLevel(int row) {
        if (row == CRIT_CHANCE_ROW) return CRIT_CHANCE_MAX_LEVEL;
        if (row == CRIT_DAMAGE_ROW) return CRIT_DAMAGE_MAX_LEVEL;
        if (row == ACCURACY_ROW) return ACCURACY_SHOP_MAX_LEVEL;
        if (row == AUTO_UNLOCK_ROW) return 1;
        if (row == AUTO_HOLD_ROW) return AUTO_HOLD_MAX_LEVEL;
        if (row >= ROW_CONS_POWER) return CONS_UPGRADE_MAX_LEVEL;
        return 10;
    }

    // Greed costs GREED_COST_MULTIPLIER times the normal price for the same level
    // Consumable upgrades cost more per level, like the other upgrades
    private int consumableUpgradeCost(int level) {
        return (int) (CONS_UPGRADE_COST_BASE * Math.pow(CONS_UPGRADE_COST_GROWTH, level));
    }

    private long rowCost(int row, int level) {
        if (row == AUTO_UNLOCK_ROW) return AUTO_UNLOCK_COST;
        if (row == AUTO_HOLD_ROW) return AUTO_HOLD_COST_BASE * (long) Math.pow(10, level);
        if (row == ACCURACY_ROW) return (long) (ACCURACY_COST_BASE * Math.pow(ACCURACY_COST_GROWTH, level));
        if (row >= ROW_CONS_POWER) return consumableUpgradeCost(level);
        if (row == CRIT_CHANCE_ROW || row == CRIT_DAMAGE_ROW) {
            // Crit upgrades use a gentler curve so all 100 levels stay affordable (no integer overflow)
            return (long) (25 * Math.pow(1.1, level));
        }
        long base = upgradeCost(level);
        // Greed also gets 25% dearer with each level
        return row == GREED_ROW ? (long) (base * GREED_COST_MULTIPLIER * Math.pow(1.25, level)) : base;
    }

    private int rowLevel(int row) {
        switch (row) {
            case 0: return healthLevel;
            case 1: return shieldLevel;
            case 2: return attackLevel;
            case 3: return attackSpeedLevel;
            case 4: return projectileSpeedLevel;
            case 5: return shieldRegenLevel;
            case 6: return shieldRegenDelayLevel;
            case 7: return healthRegenLevel;
            case 8: return movementSpeedLevel;
            case 9: return greedLevel;
            case 10: return critChanceLevel;
            case 11: return critDamageLevel;
            case ACCURACY_ROW: return accuracyLevel;
            case ROW_CONS_POWER: return consumableLevel[0];
            case ROW_CONS_POWER + 1: return consumableLevel[1];
            case ROW_CONS_POWER + 2: return consumableLevel[2];
            case ROW_CONS_HOLD: return consumableHoldLevel[0];
            case ROW_CONS_HOLD + 1: return consumableHoldLevel[1];
            case ROW_CONS_HOLD + 2: return consumableHoldLevel[2];
            case ROW_FIELD_SLOTS: return fieldSlotLevel;
            case ROW_DODGE: return dodgeLevel;
            case ROW_STAMINA: return staminaLevel;
            case ROW_DODGE_COST: return dodgeCostLevel;
            case AUTO_UNLOCK_ROW: return autoPlacedUnlocked ? 1 : 0;
            case AUTO_HOLD_ROW: return consumableHoldLevel[CONS_AUTO];
            default: return 0;
        }
    }

    private void rowLevelUp(int row) {
        switch (row) {
            case 0: healthLevel++; break;
            case 1: shieldLevel++; break;
            case 2: attackLevel++; break;
            case 3: attackSpeedLevel++; break;
            case 4: projectileSpeedLevel++; break;
            case 5: shieldRegenLevel++; break;
            case 6: shieldRegenDelayLevel++; break;
            case 7: healthRegenLevel++; break;
            case 8: movementSpeedLevel++; break;
            case 9: greedLevel++; break;
            case 10: critChanceLevel++; break;
            case 11: critDamageLevel++; break;
            case ACCURACY_ROW: accuracyLevel++; break;
            case ROW_CONS_POWER: consumableLevel[0]++; break;
            case ROW_CONS_POWER + 1: consumableLevel[1]++; break;
            case ROW_CONS_POWER + 2: consumableLevel[2]++; break;
            case ROW_CONS_HOLD: consumableHoldLevel[0]++; break;
            case ROW_CONS_HOLD + 1: consumableHoldLevel[1]++; break;
            case ROW_CONS_HOLD + 2: consumableHoldLevel[2]++; break;
            case ROW_FIELD_SLOTS: fieldSlotLevel++; break;
            case ROW_DODGE: dodgeLevel++; break;
            case ROW_STAMINA: staminaLevel++; break;
            case ROW_DODGE_COST: dodgeCostLevel++; break;
            case AUTO_HOLD_ROW: consumableHoldLevel[CONS_AUTO]++; break;
        }
    }

    private void buyUpgrade(int row) {
        if (row == MULTIPLIER_ROW) {
            if (!multiplierUnlocked && codeBits >= MULTIPLIER_UNLOCK_COST) {
                codeBits -= MULTIPLIER_UNLOCK_COST;
                codeBitsSpent += MULTIPLIER_UNLOCK_COST;
                multiplierUnlocked = true;
                saveUpgrades();
            }
            return;
        }
        if (row == AUTO_UNLOCK_ROW) {
            if (!autoPlacedUnlocked && codeBits >= AUTO_UNLOCK_COST) {
                codeBits -= AUTO_UNLOCK_COST;
                codeBitsSpent += AUTO_UNLOCK_COST;
                autoPlacedUnlocked = true;
                saveUpgrades();
            }
            return;
        }
        if (row == AUTO_HOLD_ROW && !autoPlacedUnlocked) {
            showBanner("Unlock Auto Placer first");
            return;
        }
        int level = rowLevel(row);
        long cost = rowCost(row, level);
        if (level < maxLevel(row) && codeBits >= cost) {
            codeBits -= cost;
            codeBitsSpent += cost;
            rowLevelUp(row);
            applyUpgrades();
            saveUpgrades();
        }
    }

    // Reset from the character screen: character stats (upgrade levels and the multiplier unlock)
    // go back to zero, and every Code Bit spent on upgrades is refunded. The HIGHSCORE section
    // (highscore, longest round, total time, kill counts) is never touched.
    private void resetStats() {
        codeBits += codeBitsSpent;
        codeBitsSpent = 0;

        healthLevel = 0;
        shieldLevel = 0;
        attackLevel = 0;
        attackSpeedLevel = 0;
        projectileSpeedLevel = 0;
        shieldRegenLevel = 0;
        shieldRegenDelayLevel = 0;
        healthRegenLevel = 0;
        movementSpeedLevel = 0;
        greedLevel = 0;
        critChanceLevel = 0;
        accuracyLevel = 0;
        critDamageLevel = 0;
        multiplierUnlocked = false;
        autoPlacedUnlocked = false;
        for (int i = 0; i < CONS_COUNT; i++) {
            consumableLevel[i] = 0;
            consumableHoldLevel[i] = 0;
        }
        fieldSlotLevel = 0;
        dodgeLevel = 0;
        staminaLevel = 0;
        dodgeCostLevel = 0;

        applyUpgrades();
        saveUpgrades();
    }

    private void restartRun() {
        isGameOver = false;
        paused = false;
        roundActive = true;
        gameTime = 0f;
        playerX = homeX();
        playerY = homeY();
        currentHealth = maxHealth;
        currentShield = maxShield;
        currentStamina = maxStamina;
        enemyHueShift = 0f;
        enemies.clear();
        projectiles.clear();
        lastAttackGameTime = 0f;
        lastDamageGameTime = 0f;

        roundKills = 0;
        roundMiniBossKills = 0;
        roundBossKills = 0;
        roundStatBuys = 0;
        roundCodeBitsEarned = 0;
        roundConsumablesPlaced = 0;
        roundDamageDealt = 0;
        roundDamageTaken = 0;
        roundBiggestHit = 0;
        roundCrits = 0;
        roundDodges = 0;
        Arrays.fill(roundKillsByType, 0);
        mainBossSpawnCount = 0;
        damageMultiplier = 1f;
        clearRunDrops();
        statMenuOpen = false;
        rollStatOffers();
        nextEnemyScaleTime = ENEMY_SCALE_INTERVAL;
        enemyScaleSteps = 0;
        enemyCycleStartSpeed = ENEMY_BASE_SPEED;
        enemyCycleStartTime = 0f;
        enemyFlatBonus = 0f;
        nextZoomTime = ZOOM_INTERVAL;
        nextSurgeTime = SURGE_INTERVAL;
        surgeTimer = 0f;
        hordeCount = 0;
        worldZoom = 1f;
        zoomFrom = 1f;
        zoomTo = 1f;
        zoomAnimTime = ZOOM_ANIM_TIME;
        clearConsumables();

        // Reset boss timers
        nextMiniBossTime = 30f;
        nextBossTime = 60f;
        lastMiniBossKilled = true;
        miniBossAlive = false;
        bossAlive = false;

        enemyShots.clear();
        poisonLeft = 0f;
        holdRow = -1;

        // The first round a character plays starts with the tutorial
        if (!tutorialSeen) startTutorial(false);
        saveRun();
    }

    // Records a round's time, longest round, and highscore. Runs once per round, when it
    // ends by death or by leaving to the main menu.
    private void endRound() {
        if (!roundActive) return;
        roundActive = false;
        captureDeathStats();     // before the run drops are cleared
        deathPage = 0;
        clearRunDrops();
        // Stat Codes, the stat upgrades they bought, and consumables are run-only: a death clears them
        statCodes = 0;
        statMenuOpen = false;
        clearConsumables();
        clearSavedRun();   // a death is the only thing that ends a saved run
        totalRoundTime += gameTime;
        if (gameTime > longestRound) longestRound = gameTime;
        if (roundKills > highscore) highscore = roundKills;
        saveUpgrades();
    }

    // Run stats shown on the death screen's second page. Captured once, when the round ends.
    private void captureDeathStats() {
        deathStatRows.clear();
        int legendaries = 0;
        for (int v : legendaryStacks) legendaries += v;
        float minutes = Math.max(1f / 60f, gameTime / 60f);
        deathStatRows.add(new String[]{"Time survived", formatDuration(gameTime)});
        deathStatRows.add(new String[]{"Kills", roundKills + "  (" + String.format(Locale.US, "%.1f", roundKills / minutes) + " / min)"});
        deathStatRows.add(new String[]{"Normal / Tank / Runner",
                roundKillsByType[Enemy.TYPE_NORMAL] + " / " + roundKillsByType[Enemy.TYPE_TANK]
                        + " / " + roundKillsByType[Enemy.TYPE_RUNNER]});
        deathStatRows.add(new String[]{"Exploders killed", String.valueOf(roundKillsByType[Enemy.TYPE_EXPLODER])});
        deathStatRows.add(new String[]{"Mini-Boss / Main Boss kills",
                roundKillsByType[Enemy.TYPE_MINI_BOSS] + " / " + roundKillsByType[Enemy.TYPE_BOSS]});
        deathStatRows.add(new String[]{"Damage dealt", formatNumber(roundDamageDealt)});
        deathStatRows.add(new String[]{"Biggest hit", formatNumber(roundBiggestHit)});
        deathStatRows.add(new String[]{"Damage taken", formatNumber(roundDamageTaken)});
        deathStatRows.add(new String[]{"Crit hits", String.valueOf(roundCrits)});
        deathStatRows.add(new String[]{"Dodges", String.valueOf(roundDodges)});
        deathStatRows.add(new String[]{"Code Bits earned", formatNumber(roundCodeBitsEarned)});
        deathStatRows.add(new String[]{"Stat upgrades / Legendaries", roundStatBuys + " / " + legendaries});
        deathStatRows.add(new String[]{"Consumables placed", String.valueOf(roundConsumablesPlaced)});
        deathStatRows.add(new String[]{"Enemy speed / Arena zoom",
                String.format(Locale.US, "x%.3f", enemySpeedScale()) + " / " + Math.round(worldZoom * 100f) + "%"});
    }

    // Main target: the enemy with the highest threat score
    private Enemy pickTarget() {
        Enemy best = null;
        float bestThreat = -1f;
        for (Enemy e : enemies) {
            float threat = threatScore(e);
            if (threat > bestThreat) {
                bestThreat = threat;
                best = e;
            }
        }
        return best;
    }

    // Threat rises the closer an enemy is to the character and the lower its health is.
    // Internal only: never drawn on screen.
    private float threatScore(Enemy e) {
        // A Toxic boss that cannot be hurt yet is not a threat
        if (e.type == Enemy.TYPE_BOSS && e.variant == VARIANT_TOXIC && invulnerable(e)) return 0f;
        float dx = e.x - playerX;
        float dy = e.y - playerY;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        float proximity = 1f / (dist + 1f);
        float lowHealth = e.maxHealth / Math.max(e.health, 1f);
        return proximity * lowHealth;
    }

    public void update(float deltaTime) {
        updateShopHold();   // runs in the shop too, so it comes before the round-only early return
        updateShopRepeat();
        updateStatHold();
        if (bannerTimer > 0f) bannerTimer -= deltaTime;   // counts down in the shop too, so the banner shows above it
        // Auto Next Round: once a run has ended, the next run starts by itself when the countdown reaches zero
        if (showUpgradeScreen && autoNextRound) {
            if (autoNextTimer < 0f) autoNextTimer = AUTO_NEXT_DELAY;
            autoNextTimer -= deltaTime;
            if (autoNextTimer <= 0f) {
                autoNextTimer = -1f;
                showUpgradeScreen = false;
                restartRun();
            }
        } else {
            autoNextTimer = -1f;
        }
        if (!inRound()) return;

        deltaTime *= settings.gameSpeedMultiplier();   // settings slider: everything in the round runs on this clock
        gameTime += deltaTime;
        if (gameTime - lastRunSaveTime >= RUN_SAVE_INTERVAL) saveRun();

        // ===== Shield Regeneration (with delay) =====
        float timeSinceDamage = gameTime - lastDamageGameTime;
        if (currentShield < maxShield && timeSinceDamage >= shieldRegenDelay) {
            currentShield += shieldRegen * deltaTime;
            if (currentShield > maxShield) {
                currentShield = maxShield;
            }
        }

        // ===== Health Regeneration =====
        if (healthRegen > 0f && currentHealth < maxHealth) {
            currentHealth = Math.min(maxHealth, currentHealth + healthRegen * deltaTime);
        }


        // ===== Player stays at the centre; movement speed only sets how fast it turns =====
        playerX = homeX();
        playerY = homeY();

        // ===== Timed scaling: enemy speed/stats every 3 minutes, arena zoom every 4 minutes =====
        if (gameTime >= nextEnemyScaleTime) {
            applyEnemyScalingStep();
            nextEnemyScaleTime += ENEMY_SCALE_INTERVAL;
        }
        if (gameTime >= nextZoomTime) {
            zoomFrom = worldZoom;
            zoomTo = Math.max(ZOOM_MIN, zoomTo * ZOOM_STEP);
            zoomAnimTime = 0f;
            nextZoomTime += ZOOM_INTERVAL;
            showBanner("The arena grows");
        }
        if (zoomAnimTime < ZOOM_ANIM_TIME) {
            zoomAnimTime = Math.min(ZOOM_ANIM_TIME, zoomAnimTime + deltaTime);
            worldZoom = zoomFrom + (zoomTo - zoomFrom) * (zoomAnimTime / ZOOM_ANIM_TIME);
        }

        // ===== Boss / Mini-Boss spawning =====
        // A 4-minute surge starts only when a main boss is due at that mark. The surge begins after the
        // boss check, so the boss clear event runs first and the horde that follows is not wiped out.
        // A horde starts every 4 minutes, in the same frame as the main boss slot, so it always comes right after the boss.
        // Enemies spawned while a horde runs (including a mini boss in that window) get the x2 strength buff.
        int spawnMark = enemies.size();
        boolean mainSlot = handleBossSpawns();
        int afterBoss = enemies.size();
        if (gameTime >= nextSurgeTime) {
            nextSurgeTime += SURGE_INTERVAL;
            if (mainSlot) {
                surgeTimer = SURGE_TIME;
                hordeCount++;   // each horde doubles the strength of enemies spawned after it, for the rest of the run
            }
        }
        if (surgeTimer > 0f) surgeTimer = Math.max(0f, surgeTimer - deltaTime);

        // Difficulty scaling for normal enemies
        float spawnRate = (1.2f + gameTime * 0.08f) * (surgeTimer > 0f ? SURGE_SPAWN_MULT : 1f);
        float enemySpeed = enemyBaseSpeedNow();
        float enemyHealth = 20f + gameTime * 3.5f;

        if (random.nextFloat() < spawnRate * deltaTime) {
            float roll = random.nextFloat();
            if (roll < 0.15f) {
                spawnEnemy(Enemy.TYPE_TANK, enemySpeed, enemyHealth);
            } else if (roll < 0.35f) {
                spawnEnemy(Enemy.TYPE_RUNNER, enemySpeed, enemyHealth);
            } else if (roll < 0.35f + EXPLODER_SPAWN_CHANCE) {
                spawnEnemy(Enemy.TYPE_EXPLODER, enemySpeed, enemyHealth);
            } else {
                spawnEnemy(Enemy.TYPE_NORMAL, enemySpeed, enemyHealth);
            }
        }
        // Horde buff: enemies spawned after N hordes get x2^N strength (health and contact damage), compounding.
        // The main boss that opens a horde is spawned before that horde's buff, so it is skipped.
        if (hordeCount > 0) {
            float strength = (float) Math.pow(SURGE_STRENGTH_MULT, hordeCount);
            for (int i = mainSlot ? afterBoss : spawnMark; i < enemies.size(); i++) {
                Enemy se = enemies.get(i);
                se.health *= strength;
                se.maxHealth *= strength;
                se.damage *= strength;
            }
        }

        // ===== Stamina: regenerates over time, spent on dodges =====
        if (currentStamina < maxStamina) {
            currentStamina = Math.min(maxStamina, currentStamina + STAMINA_REGEN * deltaTime);
        }

        // ===== Exploder zones: enemies inside get a short speed buff =====
        updateExplodeZones(deltaTime);

        // ===== Combat feedback timers: dodge shake and word, crit X marks =====
        if (dodgeShakeTimer > 0f) dodgeShakeTimer -= deltaTime;
        if (dodgeTextTimer > 0f) dodgeTextTimer -= deltaTime;
        updateIndicatorMarks(critMarks, deltaTime);
        updateIndicatorMarks(damageMarks, deltaTime);

        // ===== Enemy palette eases toward the current 3-minute scaling stage =====
        float hueTarget = enemyScaleStage() * ENEMY_HUE_SHIFT_PER_STEP;
        enemyHueShift += (hueTarget - enemyHueShift) * Math.min(1f, ENEMY_HUE_EASE * deltaTime);

        // ===== Main boss abilities and poison =====
        // Boss abilities only change enemy health and add shots, never the enemy list, so the list can be walked directly
        for (Enemy e : enemies) {
            if (e.type == Enemy.TYPE_BOSS) updateBossAbility(e, deltaTime);
        }
        // Toxic poison orbs fly at the player. A hit starts poison, which ignores the shield.
        Iterator<EnemyShot> shotIt = enemyShots.iterator();
        while (shotIt.hasNext()) {
            EnemyShot s = shotIt.next();
            s.x += s.vx * deltaTime;
            s.y += s.vy * deltaTime;
            float sx = s.x - playerX;
            float sy = s.y - playerY;
            float reach = playerRadius + ENEMY_SHOT_RADIUS;
            if (sx * sx + sy * sy <= reach * reach) {
                poisonLeft = TOXIC_DURATION;
                poisonDps = s.dps;
                shotIt.remove();
            } else if (s.x < worldLeft() - 50 || s.x > worldRight() + 50 || s.y < worldTop() - 50 || s.y > worldBottom() + 50) {
                shotIt.remove();
            }
        }
        if (poisonLeft > 0f) {
            float tick = Math.min(poisonLeft, deltaTime);
            poisonLeft -= tick;
            // Poison goes straight to health (it ignores the shield) and counts as a hit for regen
            currentHealth -= poisonDps * tick;
            roundDamageTaken += poisonDps * tick;
            lastDamageGameTime = gameTime;
            damageMultiplier = 1f;
            if (currentHealth <= 0f) {
                currentHealth = 0f;
                isGameOver = true;
                showUpgradeScreen = true;
                listScroll = 0f;
                endRound();
                return;
            }
        }

        // Move enemies + collision with player
        Iterator<Enemy> enemyIt = enemies.iterator();
        while (enemyIt.hasNext()) {
            Enemy e = enemyIt.next();
            float dx = playerX - e.x;
            float dy = playerY - e.y;
            float dist = (float) Math.sqrt(dx * dx + dy * dy);

            if (dist < playerRadius + e.radius) {
                // Dodge: needs enough stamina at the moment of contact. A dodge ignores the damage,
                // and the enemy still disappears as it does on any contact.
                boolean dodged = currentStamina >= dodgeCost() && dodgeChance() > 0f
                        && random.nextFloat() < dodgeChance();
                if (dodged) {
                    currentStamina -= dodgeCost();
                    roundDodges++;
                    dodgeShakeTimer = DODGE_SHAKE_TIME;
                    dodgeTextTimer = DODGE_TEXT_TIME;
                }
                float damage = dodged ? 0f : e.damage;
                // Enemies that went through an exploder zone ignore the player's shield
                if (currentShield > 0 && !dodged && e.buffTimer <= 0f) {
                    float absorbed = Math.min(currentShield, damage);
                    currentShield -= absorbed;
                    damage -= absorbed;
                }
                enemyIt.remove();

                // Track if mini-boss / boss was removed by contact
                if (e.type == Enemy.TYPE_MINI_BOSS) {
                    miniBossAlive = false;
                    // Not killed by player → lastMiniBossKilled stays false
                } else if (e.type == Enemy.TYPE_BOSS) {
                    bossAlive = false;
                }

                if (!dodged) lastDamageGameTime = gameTime;

                // Only actual health damage resets the multiplier
                if (damage > 0f) {
                    currentHealth -= damage;
                    roundDamageTaken += damage;
                    damageMultiplier = 1f;
                }

                if (currentHealth <= 0) {
                    currentHealth = 0f;
                    isGameOver = true;
                    showUpgradeScreen = true;
                    listScroll = 0f;
                    endRound();
                    return;
                }
            } else if (e.type == Enemy.TYPE_BOSS && e.variant == VARIANT_TOXIC) {
                moveToxicOrbit(e, dx, dy, dist, deltaTime);
            } else {
                float spd = e.speed * (e.buffTimer > 0f ? EXPLODE_BUFF_SPEED : 1f);
                e.x += (dx / dist) * spd * deltaTime;
                e.y += (dy / dist) * spd * deltaTime;
            }
        }

        // Consumables: towers zap and burn, walls catch enemies
        updateConsumables(deltaTime);

        // Aim: the aim angle turns smoothly toward the current target. The turn rate is tied to
        // movement speed (movementSpeed / playerRadius rad/s), so aiming and sliding scale together.
        // A finger held on the field overrides auto-aim until it lifts (then auto-aim resumes).
        Enemy aimAt = pickTarget();
        boolean manualAim = aimPointerId != -1;
        float adx = 0f, ady = 0f;
        if (manualAim) {
            adx = aimScreenX - homeX();   // the field scales about home, so screen offset = world direction
            ady = aimScreenY - homeY();
        } else if (aimAt != null) {
            adx = aimAt.x - playerX;
            ady = aimAt.y - playerY;
        }
        float aimBefore = aimAngle;
        {
            if (adx != 0f || ady != 0f) {
                float targetAngle = (float) Math.atan2(ady, adx);
                float diff = targetAngle - aimAngle;
                while (diff > Math.PI) diff -= 2f * Math.PI;
                while (diff < -Math.PI) diff += 2f * Math.PI;

                float maxTurn = (movementSpeed / playerRadius) * deltaTime;
                if (Math.abs(diff) <= maxTurn) {
                    aimAngle = targetAngle;
                } else {
                    aimAngle += Math.signum(diff) * maxTurn;
                }
                aimDirX = (float) Math.cos(aimAngle);
                aimDirY = (float) Math.sin(aimAngle);
            }
        }

        float turned = aimAngle - aimBefore;
        while (turned > Math.PI) turned -= 2f * Math.PI;
        while (turned < -Math.PI) turned += 2f * Math.PI;
        aimTurnRate = deltaTime > 0f ? turned / deltaTime : 0f;

        // Shooting: whenever FIRE is held or auto-fire is on, along the facing direction
        float attackInterval = 1f / attackSpeed;
        if ((firePointerId != -1 || autoFire || aimPointerId != -1) && gameTime - lastAttackGameTime >= attackInterval) {
            float speed = projectileSpeed;
            // Homing: each stack gives each shot a 10% chance to home
            float homingChance = clamp01(HOMING_CHANCE_PER_STACK * legendaryStacks[LEG_HOMING]);
            // Momentum: a small share of the character's turning, pushed sideways from the aim
            float drift = Math.max(-speed * MOMENTUM_MAX_FRACTION,
                    Math.min(speed * MOMENTUM_MAX_FRACTION, aimTurnRate * MOMENTUM_PER_TURN));
            float driftX = (float) -Math.sin(aimAngle) * drift;
            float driftY = (float) Math.cos(aimAngle) * drift;
            // Splitter: one stream plus one per splitter stack, spaced evenly around the player.
            // The first stream keeps the aim direction. Accuracy above 100% closes the spacing toward it:
            // each extra stream needs another 100% to be fully aligned. Accuracy below 100% deviates each shot at random.
            int streams = 1 + legendaryStacks[LEG_SPLITTER];
            float excessAccuracy = Math.max(0f, accuracy - 1f);
            float spread = streams > 1 ? clamp01(1f - excessAccuracy / (streams - 1)) : 1f;
            float streamStep = (float) (2.0 * Math.PI / streams) * spread;
            float maxDeviation = (float) Math.toRadians(ACCURACY_MAX_DEVIATION_DEG) * (1f - clamp01(accuracy));
            for (int i = 0; i < streams; i++) {
                float a = aimAngle + i * streamStep + (random.nextFloat() * 2f - 1f) * maxDeviation;
                Projectile shot = new Projectile(
                        playerX, playerY,
                        (float) Math.cos(a) * speed,
                        (float) Math.sin(a) * speed,
                        aimAt
                );
                shot.bouncesLeft = legendaryStacks[LEG_BOUNCE];
                shot.piercesLeft = legendaryStacks[LEG_PIERCE];
                shot.driftX = driftX;
                shot.driftY = driftY;
                shot.homing = homingChance > 0f && random.nextFloat() < homingChance;
                shot.homingPicks = legendaryStacks[LEG_HOMING];
                shot.relayLeft = legendaryStacks[LEG_BOUNCE];
                // Synergies on the extra splitter streams: Crossfire (+1 bounce) and Barrage (+1 pierce)
                if (i > 0) {
                    if (legendaryStacks[LEG_BOUNCE] > 0) shot.bouncesLeft++;
                    if (legendaryStacks[LEG_PIERCE] > 0) shot.piercesLeft++;
                }
                projectiles.add(shot);
            }
            lastAttackGameTime = gameTime;
        }

        // Projectiles
        Iterator<Projectile> projIt = projectiles.iterator();
        List<Projectile> spawnedShots = new ArrayList<>();   // Barrage copies, added after the loop
        while (projIt.hasNext()) {
            Projectile p = projIt.next();
            if (p.homing) steerHoming(p, deltaTime, spawnedShots);
            float startX = p.x;
            float startY = p.y;
            p.x += (p.vx + p.driftX) * deltaTime;
            p.y += (p.vy + p.driftY) * deltaTime;

            // Sweep the whole step instead of only testing the end point. At high projectile
            // speeds a point test lets shots tunnel through enemies, which looks like a miss.
            // If several enemies are crossed in one step, the first one along the path is hit.
            Enemy hit = null;
            float bestT = Float.MAX_VALUE;
            for (Enemy e : enemies) {
                if (invulnerable(e)) continue;   // shots pass through a Toxic boss that cannot be hurt yet
                float t = segmentHitT(startX, startY, p.x, p.y, e.x, e.y, e.radius + PROJECTILE_RADIUS);
                // Pierce: an enemy this shot already passed through cannot be hit again
                if (t >= 0f && t < bestT && !p.struck.contains(e)) {
                    bestT = t;
                    hit = e;
                }
            }

            if (hit != null) {
                // A carried Double Tap hit is added to this hit as extra damage
                float rolled = rollShotDamage(p) + p.carryDamage;
                p.carryDamage = 0f;
                int critTier = dealShotDamage(hit, rolled, lastCritTier);
                // Homing + Pierce (Double Tap): a homing shot hits twice. If the enemy dies from the first hit,
                // the second hit's damage is kept and added to the shot's next hit.
                if (p.homing && legendaryStacks[LEG_PIERCE] > 0) {
                    if (hit.health > 0f) {
                        float second = rollShotDamage(p);
                        critTier = Math.max(critTier, dealShotDamage(hit, second, lastCritTier));
                    } else {
                        p.carryDamage += rollShotDamage(p);
                    }
                }
                p.struck.add(hit);
                // Homing + Bounce (Relay): on a hit, a homing shot jumps to the nearest other enemy and keeps its momentum.
                // Each jump uses one charge (charges = Bounce stacks). With no charges left, the shot disappears on its next hit.
                boolean relayActive = p.homing && legendaryStacks[LEG_BOUNCE] > 0;
                Enemy relay = (relayActive && p.relayLeft > 0) ? nearestEnemy(p.x, p.y, hit) : null;
                if (relayActive && p.relayLeft <= 0) {
                    projIt.remove();
                } else if (relay != null) {
                    p.relayLeft--;
                    p.x = relay.x;
                    p.y = relay.y;
                    p.lockTarget = relay;
                } else if (p.piercesLeft > 0) {
                    // Pierce: the shot keeps flying until its pierce stacks are used up
                    p.piercesLeft--;
                    // Barrage (Pierce + Splitter): a piercing shot splits in two. The copy cannot split again.
                    if (!p.isCopy && legendaryStacks[LEG_PIERCE] > 0 && legendaryStacks[LEG_SPLITTER] > 0) {
                        Projectile copy = new Projectile(p.x, p.y, p.vx, p.vy, p.target);
                        copy.isCopy = true;
                        copy.driftX = p.driftX;
                        copy.driftY = p.driftY;
                        copy.homing = p.homing;
                        copy.lockTarget = p.lockTarget;
                        copy.homingPicks = p.homingPicks;
                        copy.relayLeft = p.relayLeft;
                        copy.bouncesLeft = p.bouncesLeft;
                        copy.piercesLeft = p.piercesLeft;
                        copy.struck.addAll(p.struck);
                        rotateVelocity(copy, random.nextBoolean() ? BARRAGE_SPREAD : -BARRAGE_SPREAD);
                        spawnedShots.add(copy);
                    }
                } else if (legendaryStacks[LEG_BOUNCE] > 0 && legendaryStacks[LEG_SPLITTER] > 0 && p.bouncesLeft > 0) {
                    // Crossfire (Bounce + Splitter): the shot bounces off the enemy it hit instead of stopping
                    bounceOffEnemy(p, hit);
                    p.bouncesLeft--;
                    p.driftX = 0f;
                    p.driftY = 0f;
                } else {
                    projIt.remove();
                }
                if (hit.health <= 0) {
                    if (critTier > 0) spawnCritMark(hit, critTier);
                    registerKill(hit);
                    enemies.remove(hit);
                }
            } else if (p.bouncesLeft > 0 && bounceOffEdge(p)) {
                // Bounce: reflected back onto the screen, costs one bounce stack. Momentum ends here.
                p.bouncesLeft--;
                p.driftX = 0f;
                p.driftY = 0f;
                // Ricochet (Bounce + Pierce): a bounce clears the shot's memory, so it can hit enemies again
                if (legendaryStacks[LEG_BOUNCE] > 0 && legendaryStacks[LEG_PIERCE] > 0) p.struck.clear();
            } else if (p.x < worldLeft() - 50 || p.x > worldRight() + 50 || p.y < worldTop() - 50 || p.y > worldBottom() + 50) {
                projIt.remove();
            }
        }
        projectiles.addAll(spawnedShots);
    }

    private int lastCritTier = 0;   // crit tier of the most recent roll (see rollShotDamage)

    // Rolls one hit's damage: attack, damage multiplier and crits. The crit tier is left in lastCritTier.
    private float rollShotDamage(Projectile p) {
        // Run Dmg Multiplier stacks add to the combo multiplier and are not reset by taking damage
        float hitDamage = attackDamage * (damageMultiplier + runStatStacks[RUN_STAT_DMG_MULT] * RUN_DMG_MULT_BONUS) * p.damageScale;
        int critTier = 0;   // 1 crit (white X), 2 super (yellow X), 3 hyper (red X)
        if (random.nextFloat() < critRate()) {
            hitDamage *= critDamage;
            critTier = 1;
            // Crits feed the combo, like kills do (only once the multiplier is unlocked)
            if (multiplierUnlocked) damageMultiplier += CRIT_MULTI_STEP;
        }
        // Super and hyper crits apply after every other damage modifier
        if (random.nextFloat() < superCritRate()) {
            hitDamage *= SUPER_CRIT_MULTIPLIER;
            critTier = 2;
        }
        if (random.nextFloat() < hyperCritRate()) {
            hitDamage *= HYPER_CRIT_MULTIPLIER;
            critTier = 3;
        }
        lastCritTier = critTier;
        return hitDamage;
    }

    // Applies a rolled hit to an enemy: shield, health, run stats and the damage indicator. Returns the crit tier.
    private int dealShotDamage(Enemy hit, float hitDamage, int critTier) {
        // The damage indicator shows the whole hit, including any part a shield absorbs. A shield pool (Colossus) takes the hit first.
        float shownDamage = hitDamage;
        if (hit.shield > 0f) {
            float absorbed = Math.min(hit.shield, hitDamage);
            hit.shield -= absorbed;
            hitDamage -= absorbed;
        }
        hit.health -= hitDamage;
        roundDamageDealt += hitDamage;
        roundBiggestHit = Math.max(roundBiggestHit, hitDamage);
        if (critTier > 0) roundCrits++;
        spawnDamageMark(hit, shownDamage, critTier);
        return critTier;
    }

    // Homing: the shot locks onto the nearest enemy and turns toward it at a limited rate, so it curves rather than snaps.
    // It keeps the lock until that enemy dies, then locks the nearest enemy again. With Splitter, each new lock
    // (after the first) also fires an Echo.
    private void steerHoming(Projectile p, float dt, List<Projectile> spawned) {
        if (p.lockTarget == null || !enemies.contains(p.lockTarget)) {
            // Each Homing stack allows one target pick. With none left, the shot keeps its momentum and flies straight.
            if (p.homingPicks <= 0) {
                p.lockTarget = null;
                return;
            }
            Enemy next = nearestEnemy(p.x, p.y, null);
            if (next == null) return;
            p.homingPicks--;
            if (p.lockTarget != null && legendaryStacks[LEG_SPLITTER] > 0 && !p.isEcho) {
                // Homing + Splitter (Echo): a weaker shot heads for the nearest enemy other than the new lock
                Enemy echoTarget = nearestEnemy(p.x, p.y, next);
                spawnEcho(p, echoTarget != null ? echoTarget : next, spawned);
            }
            p.lockTarget = next;
        }
        float speed = (float) Math.hypot(p.vx, p.vy);
        if (speed <= 0f) return;
        float heading = (float) Math.atan2(p.vy, p.vx);
        float diff = (float) Math.atan2(p.lockTarget.y - p.y, p.lockTarget.x - p.x) - heading;
        while (diff > Math.PI) diff -= 2f * Math.PI;
        while (diff < -Math.PI) diff += 2f * Math.PI;
        float maxTurn = HOMING_TURN_RATE * dt;
        float a = heading + Math.max(-maxTurn, Math.min(maxTurn, diff));
        p.vx = (float) Math.cos(a) * speed;
        p.vy = (float) Math.sin(a) * speed;
    }

    // Homing + Splitter (Echo): a weaker, straight shot from the homing shot toward target. Echoes never echo.
    private void spawnEcho(Projectile p, Enemy target, List<Projectile> spawned) {
        float a = (float) Math.atan2(target.y - p.y, target.x - p.x);
        Projectile echo = new Projectile(p.x, p.y, (float) Math.cos(a) * projectileSpeed,
                (float) Math.sin(a) * projectileSpeed, target);
        echo.isEcho = true;
        echo.damageScale = ECHO_DAMAGE_SCALE;
        spawned.add(echo);
    }

    // Closest enemy to (x, y) that can be hit, skipping 'exclude'. Null when there is none.
    private Enemy nearestEnemy(float x, float y, Enemy exclude) {
        Enemy best = null;
        float bestD = Float.MAX_VALUE;
        for (Enemy e : enemies) {
            if (e == exclude || invulnerable(e)) continue;
            float dx = e.x - x;
            float dy = e.y - y;
            float d = dx * dx + dy * dy;
            if (d < bestD) {
                bestD = d;
                best = e;
            }
        }
        return best;
    }

    // Reflects a shot off an enemy it just hit. The normal runs from the enemy's centre out to the shot.
    private void bounceOffEnemy(Projectile p, Enemy e) {
        float nx = p.x - e.x;
        float ny = p.y - e.y;
        float len = (float) Math.sqrt(nx * nx + ny * ny);
        if (len < 1e-3f) return;
        nx /= len;
        ny /= len;
        float dot = p.vx * nx + p.vy * ny;
        if (dot >= 0f) return;   // already heading away from the enemy
        p.vx -= 2f * dot * nx;
        p.vy -= 2f * dot * ny;
        // Keep the shot just outside the enemy so it does not overlap it again
        p.x = e.x + nx * (e.radius + PROJECTILE_RADIUS);
        p.y = e.y + ny * (e.radius + PROJECTILE_RADIUS);
        jitterVelocity(p, nx, ny);
    }

    // Turns a shot's direction by a random angle (up to BOUNCE_JITTER either way) after a bounce.
    // keepX, keepY: the side the shot must keep heading toward (dot product must stay positive).
    // If the random turn would send the shot back through that side, the turn is halved until it fits.
    // This keeps a variation on glancing hits too, instead of skipping them.
    private void jitterVelocity(Projectile p, float keepX, float keepY) {
        float angle = (random.nextFloat() * 2f - 1f) * BOUNCE_JITTER;
        for (int i = 0; i < 5; i++) {
            float c = (float) Math.cos(angle);
            float s = (float) Math.sin(angle);
            float nvx = p.vx * c - p.vy * s;
            float nvy = p.vx * s + p.vy * c;
            if (nvx * keepX + nvy * keepY > 0f) {
                p.vx = nvx;
                p.vy = nvy;
                return;
            }
            angle *= 0.5f;
        }
    }

    // Turns a shot's direction by a fixed angle (used for the Barrage copy)
    private void rotateVelocity(Projectile p, float angle) {
        float c = (float) Math.cos(angle);
        float s = (float) Math.sin(angle);
        float nvx = p.vx * c - p.vy * s;
        float nvy = p.vx * s + p.vy * c;
        p.vx = nvx;
        p.vy = nvy;
    }

    // ===== Run save: a run in progress survives closing the app. Only a death ends it. =====
    private boolean runInProgress() {
        return roundActive && !isGameOver;
    }

    private void clearSavedRun() {
        getContext().getSharedPreferences("codebits_save", Context.MODE_PRIVATE)
                .edit().remove(RUN_SAVE_KEY).apply();
    }

    private void saveRun() {
        if (!roundActive) return;
        try {
            JSONObject o = new JSONObject();
            o.put("gameTime", gameTime);
            o.put("currentHealth", currentHealth);
            o.put("currentShield", currentShield);
            o.put("currentStamina", currentStamina);
            o.put("lastDamageGameTime", lastDamageGameTime);
            o.put("lastAttackGameTime", lastAttackGameTime);
            o.put("roundKills", roundKills);
            o.put("roundMiniBossKills", roundMiniBossKills);
            o.put("roundBossKills", roundBossKills);
            o.put("roundStatBuys", roundStatBuys);
            o.put("roundCodeBitsEarned", roundCodeBitsEarned);
            o.put("roundConsumablesPlaced", roundConsumablesPlaced);
            o.put("roundDamageDealt", roundDamageDealt);
            o.put("roundDamageTaken", roundDamageTaken);
            o.put("roundBiggestHit", roundBiggestHit);
            o.put("roundCrits", roundCrits);
            o.put("roundDodges", roundDodges);
            JSONArray rkt = new JSONArray();
            for (int v : roundKillsByType) rkt.put(v);
            o.put("roundKillsByType", rkt);
            o.put("mainBossSpawnCount", mainBossSpawnCount);
            o.put("nextSurgeTime", nextSurgeTime);
            o.put("surgeTimer", surgeTimer);
            o.put("hordeCount", hordeCount);
            o.put("damageMultiplier", damageMultiplier);
            o.put("nextMiniBossTime", nextMiniBossTime);
            o.put("nextBossTime", nextBossTime);
            o.put("lastMiniBossKilled", lastMiniBossKilled);
            o.put("miniBossAlive", miniBossAlive);
            o.put("bossAlive", bossAlive);
            o.put("poisonLeft", poisonLeft);
            o.put("poisonDps", poisonDps);
            o.put("aimAngle", aimAngle);
            o.put("nextEnemyScaleTime", nextEnemyScaleTime);
            o.put("enemyScaleSteps", enemyScaleSteps);
            o.put("enemyCycleStartSpeed", enemyCycleStartSpeed);
            o.put("enemyCycleStartTime", enemyCycleStartTime);
            o.put("enemyFlatBonus", enemyFlatBonus);
            o.put("nextZoomTime", nextZoomTime);
            o.put("worldZoom", worldZoom);
            o.put("zoomFrom", zoomFrom);
            o.put("zoomTo", zoomTo);
            o.put("zoomAnimTime", zoomAnimTime);
            o.put("bossBaseBonus", bossBaseBonus);
            JSONArray inv = new JSONArray();
            for (int v : consumableInventory) inv.put(v);
            o.put("inventory", inv);
            JSONArray placed = new JSONArray();
            for (Placed p : placedItems) {
                JSONObject po = new JSONObject();
                po.put("type", p.type);
                po.put("x", p.x);
                po.put("y", p.y);
                po.put("x2", p.x2);
                po.put("y2", p.y2);
                po.put("timeLeft", p.timeLeft);
                po.put("strikeTimer", p.strikeTimer);
                po.put("kills", p.kills);
                po.put("size", p.size);
                po.put("dmgMult", p.dmgMult);
                po.put("chainJumps", p.chainJumps);
                po.put("stored", p.stored);
                po.put("fed", p.fed);
                po.put("childIndex", placedItems.indexOf(p.child));   // -1 when there is no child
                placed.put(po);
            }
            o.put("placed", placed);

            JSONArray stats = new JSONArray();
            for (int v : runStatStacks) stats.put(v);
            o.put("runStats", stats);
            JSONArray legs = new JSONArray();
            for (int v : legendaryStacks) legs.put(v);
            o.put("legendary", legs);

            JSONArray list = new JSONArray();
            for (Enemy e : enemies) {
                JSONObject eo = new JSONObject();
                eo.put("x", e.x);
                eo.put("y", e.y);
                eo.put("radius", e.radius);
                eo.put("baseSpeed", e.baseSpeed);
                eo.put("speed", e.speed);
                eo.put("health", e.health);
                eo.put("maxHealth", e.maxHealth);
                eo.put("damage", e.damage);
                eo.put("reward", e.reward);
                eo.put("type", e.type);
                eo.put("name", e.name);
                eo.put("level", e.level);
                eo.put("variant", e.variant);
                eo.put("abilityTimer", e.abilityTimer);
                eo.put("shield", e.shield);
                eo.put("maxShield", e.maxShield);
                eo.put("invulnTimer", e.invulnTimer);
                eo.put("buffTimer", e.buffTimer);
                list.put(eo);
            }
            o.put("enemies", list);

            getContext().getSharedPreferences("codebits_save", Context.MODE_PRIVATE)
                    .edit().putString(RUN_SAVE_KEY, o.toString()).apply();
            lastRunSaveTime = gameTime;
        } catch (JSONException ex) {
            // Could not save this time; the run itself carries on
        }
    }

    // Restores a saved run on launch. It waits in the menu as CONTINUE RUN.
    private void loadRun() {
        String raw = getContext().getSharedPreferences("codebits_save", Context.MODE_PRIVATE)
                .getString(RUN_SAVE_KEY, null);
        if (raw == null) return;
        try {
            JSONObject o = new JSONObject(raw);
            gameTime = (float) o.getDouble("gameTime");
            lastDamageGameTime = (float) o.getDouble("lastDamageGameTime");
            lastAttackGameTime = (float) o.getDouble("lastAttackGameTime");
            roundKills = o.getInt("roundKills");
            roundMiniBossKills = o.getInt("roundMiniBossKills");
            roundBossKills = o.getInt("roundBossKills");
            // Round counters added later: saves from before them start at 0
            roundStatBuys = o.optInt("roundStatBuys", 0);
            roundCodeBitsEarned = o.optInt("roundCodeBitsEarned", 0);
            roundConsumablesPlaced = o.optInt("roundConsumablesPlaced", 0);
            roundDamageDealt = o.optDouble("roundDamageDealt", 0);
            roundDamageTaken = o.optDouble("roundDamageTaken", 0);
            roundBiggestHit = o.optDouble("roundBiggestHit", 0);
            roundCrits = o.optInt("roundCrits", 0);
            roundDodges = o.optInt("roundDodges", 0);
            nextSurgeTime = (float) o.optDouble("nextSurgeTime", SURGE_INTERVAL);
            surgeTimer = (float) o.optDouble("surgeTimer", 0f);
            // Saves from the single-buff build stored a boolean: that counts as one horde
            hordeCount = o.has("hordeCount") ? o.optInt("hordeCount", 0)
                    : (o.optBoolean("hordeBuffActive", false) ? 1 : 0);
            Arrays.fill(roundKillsByType, 0);
            JSONArray rkt = o.optJSONArray("roundKillsByType");
            if (rkt != null) {
                for (int i = 0; i < Math.min(ENEMY_TYPE_COUNT, rkt.length()); i++) roundKillsByType[i] = rkt.getInt(i);
            }
            mainBossSpawnCount = o.getInt("mainBossSpawnCount");
            damageMultiplier = (float) o.getDouble("damageMultiplier");
            nextMiniBossTime = (float) o.getDouble("nextMiniBossTime");
            nextBossTime = (float) o.getDouble("nextBossTime");
            lastMiniBossKilled = o.getBoolean("lastMiniBossKilled");
            miniBossAlive = o.getBoolean("miniBossAlive");
            bossAlive = o.getBoolean("bossAlive");
            poisonLeft = (float) o.getDouble("poisonLeft");
            poisonDps = (float) o.getDouble("poisonDps");
            aimAngle = (float) o.getDouble("aimAngle");
            aimDirX = (float) Math.cos(aimAngle);
            aimDirY = (float) Math.sin(aimAngle);

            // Timed scaling. Saves from before it existed get the state their elapsed time implies.
            int scaleSteps = (int) (gameTime / ENEMY_SCALE_INTERVAL);
            int zoomSteps = (int) (gameTime / ZOOM_INTERVAL);
            nextEnemyScaleTime = (float) o.optDouble("nextEnemyScaleTime", (scaleSteps + 1) * ENEMY_SCALE_INTERVAL);
            if (o.has("enemyScaleSteps")) {
                enemyScaleSteps = o.getInt("enemyScaleSteps");
                enemyCycleStartSpeed = (float) o.getDouble("enemyCycleStartSpeed");
                enemyCycleStartTime = (float) o.getDouble("enemyCycleStartTime");
            } else {
                // Saves from the halving-scale version: recover the step count from the old scale, or from elapsed time
                enemyScaleSteps = o.has("enemySpeedScale")
                        ? Math.max(0, Math.round((float) (-Math.log(o.getDouble("enemySpeedScale")) / Math.log(2))))
                        : scaleSteps;
                enemyCycleStartSpeed = speedAtCycleStart(enemyScaleSteps);
                enemyCycleStartTime = enemyScaleSteps * ENEMY_SCALE_INTERVAL;
            }
            enemyFlatBonus = (float) o.optDouble("enemyFlatBonus", 0.0);
            nextZoomTime = (float) o.optDouble("nextZoomTime", (zoomSteps + 1) * ZOOM_INTERVAL);
            worldZoom = (float) o.optDouble("worldZoom", Math.max(ZOOM_MIN, Math.pow(ZOOM_STEP, zoomSteps)));
            zoomFrom = (float) o.optDouble("zoomFrom", worldZoom);
            zoomTo = (float) o.optDouble("zoomTo", worldZoom);
            zoomAnimTime = (float) o.optDouble("zoomAnimTime", ZOOM_ANIM_TIME);

            // Consumables and the boss clear bonus (saves from before these existed start empty)
            bossBaseBonus = (float) o.optDouble("bossBaseBonus", 0.0);
            JSONArray inv = o.optJSONArray("inventory");
            if (inv != null) {
                for (int i = 0; i < Math.min(CONS_COUNT, inv.length()); i++) consumableInventory[i] = inv.getInt(i);
            }
            placedItems.clear();
            JSONArray placed = o.optJSONArray("placed");
            if (placed != null) {
                for (int i = 0; i < placed.length(); i++) {
                    JSONObject po = placed.getJSONObject(i);
                    Placed p = new Placed(po.getInt("type"),
                            (float) po.getDouble("x"), (float) po.getDouble("y"),
                            (float) po.getDouble("x2"), (float) po.getDouble("y2"),
                            (float) po.getDouble("timeLeft"), (float) po.getDouble("strikeTimer"),
                            po.getInt("kills"));
                    p.size = (float) po.optDouble("size", 1.0);
                    p.dmgMult = (float) po.optDouble("dmgMult", 1.0);
                    p.chainJumps = po.optInt("chainJumps", 0);
                    p.stored = po.optInt("stored", -1);
                    p.fed = po.optBoolean("fed", false);
                    placedItems.add(p);
                }
                // Link each auto placer to the tower it placed last
                for (int i = 0; i < placed.length(); i++) {
                    int childIndex = placed.getJSONObject(i).optInt("childIndex", -1);
                    if (childIndex >= 0 && childIndex < placedItems.size()) {
                        placedItems.get(i).child = placedItems.get(childIndex);
                    }
                }
            }

            JSONArray stats = o.getJSONArray("runStats");
            // Saves from before the stat pool grew hold only the first 5 stats; the rest stay at 0
            for (int i = 0; i < Math.min(RUN_STAT_COUNT, stats.length()); i++) runStatStacks[i] = stats.getInt(i);
            JSONArray legs = o.getJSONArray("legendary");
            // Saves from before Homing existed hold only the first 3 legendaries
            for (int i = 0; i < Math.min(LEG_COUNT, legs.length()); i++) legendaryStacks[i] = legs.getInt(i);

            // Rebuild the stats with the run drops in place, then restore health and shield
            applyUpgrades();
            currentHealth = (float) o.getDouble("currentHealth");
            currentShield = (float) o.getDouble("currentShield");
            currentStamina = (float) o.optDouble("currentStamina", maxStamina);
            enemyHueShift = enemyScaleStage() * ENEMY_HUE_SHIFT_PER_STEP;   // loaded runs skip the easing

            enemies.clear();
            JSONArray list = o.getJSONArray("enemies");
            for (int i = 0; i < list.length(); i++) {
                JSONObject eo = list.getJSONObject(i);
                Enemy e = new Enemy(
                        (float) eo.getDouble("x"), (float) eo.getDouble("y"),
                        (float) eo.getDouble("radius"), (float) eo.getDouble("baseSpeed"),
                        (float) eo.getDouble("health"), (float) eo.getDouble("maxHealth"),
                        (float) eo.getDouble("damage"), eo.getInt("reward"), eo.getInt("type"));
                e.speed = (float) eo.getDouble("speed");
                e.name = eo.getString("name");
                e.level = eo.getInt("level");
                e.variant = eo.getInt("variant");
                e.abilityTimer = (float) eo.getDouble("abilityTimer");
                e.shield = (float) eo.getDouble("shield");
                e.maxShield = (float) eo.getDouble("maxShield");
                e.invulnTimer = (float) eo.optDouble("invulnTimer", 0.0);
                e.buffTimer = (float) eo.optDouble("buffTimer", 0.0);
                enemies.add(e);
            }

            roundActive = true;
            isGameOver = false;
            showUpgradeScreen = false;
            paused = false;
            statMenuOpen = false;
            rollStatOffers();
            lastRunSaveTime = gameTime;
        } catch (JSONException ex) {
            // Unreadable save: drop it rather than crash on launch
            enemies.clear();
            clearRunDrops();
            clearSavedRun();
        }
    }

    // Synergies between legendaries. Each one needs both of its legendaries.
    private String synergyList() {
        int b = legendaryStacks[LEG_BOUNCE];
        int pc = legendaryStacks[LEG_PIERCE];
        int sp = legendaryStacks[LEG_SPLITTER];
        StringBuilder s = new StringBuilder();
        if (b > 0 && pc > 0) s.append("Ricochet  ");
        if (b > 0 && sp > 0) s.append("Crossfire  ");
        if (pc > 0 && sp > 0) s.append("Barrage  ");
        int hm = legendaryStacks[LEG_HOMING];
        if (hm > 0 && b > 0) s.append("Relay  ");
        if (hm > 0 && pc > 0) s.append("Double Tap  ");
        if (hm > 0 && sp > 0) s.append("Echo  ");
        return s.toString().trim();
    }

    // Run-only stat multiplier: +25% per stack
    private float runBonus(int stat) {
        return 1f + RUN_STAT_BONUS * runStatStacks[stat];
    }

    // Crit tiers, from the total crit chance (which may be above 100%)
    private float critRate() { return clamp01(critChance); }
    private float superCritRate() { return clamp01(critChance - 1f); }
    private float hyperCritRate() { return clamp01(critChance - 2f); }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    // Short label for a run stat's current total, e.g. "+50%", "-33%" (regen delay), "+2 HP/min"
    private String runStatEffect(int stat, int stacks) {
        switch (stat) {
            case RUN_STAT_REGEN_DELAY:
                if (stacks == 0) return "+0%";
                return "-" + Math.round((1f - 1f / (1f + RUN_STAT_BONUS * stacks)) * 100f) + "%";
            case RUN_STAT_HEALTH_REGEN:
                return "+" + stacks + " HP/min";
            case RUN_STAT_DMG_MULT:
                return "+" + (stacks * RUN_DMG_MULT_BONUS) + "";
            case RUN_STAT_DODGE:
                return "+" + Math.round(dodgeStatBonus(stacks) * 100f) + "% dodge";
            default:
                return "+" + Math.round(RUN_STAT_BONUS * stacks * 100f) + "%";
        }
    }

    // Mini-Boss drop: exactly one Stat Code, only when the player's shot kills it
    private void grantStatCode() {
        statCodes++;
        saveUpgrades();
        showBanner("+1 Stat Code");
        // AUTO STAT: spend the code on a random offer straight away instead of waiting for the menu
        if (statAutoSelect && !statMenuOpen && statCodes >= STAT_CODE_COST) {
            buyStatUpgrade(random.nextInt(STAT_OFFER_COUNT));
        }
    }

    // Picks 3 different random stats for the stat menu. Rolled at run start, after a purchase and on load.
    private void rollStatOffers() {
        List<Integer> pool = new ArrayList<>();
        for (int stat : RUN_STAT_COMMON) pool.add(stat);
        Collections.shuffle(pool, random);
        boolean dmgOffered = false;
        for (int i = 0; i < STAT_OFFER_COUNT; i++) {
            // Dmg Multiplier is rare: at most one per menu
            if (!dmgOffered && random.nextFloat() < RARE_DMG_OFFER_CHANCE) {
                statOffers[i] = RUN_STAT_DMG_MULT;
                dmgOffered = true;
            } else {
                statOffers[i] = pool.remove(0);
            }
        }
    }

    private void openStatMenu() {
        if (statCodes < STAT_CODE_COST) {
            showBanner("No Stat Codes - kill a Mini-Boss with your shots");
            return;
        }
        // Shooting stops while the menu is up; AUTO stays as it was
        firePointerId = -1;
        firePressed = false;
        statMenuOpen = true;
    }

    // Spends one Stat Code on the stat in the chosen offer slot. The menu closes and new offers are rolled.
    private void buyStatUpgrade(int slot) {
        if (statCodes < STAT_CODE_COST) return;
        statCodes -= STAT_CODE_COST;
        roundStatBuys++;
        applyRunStat(statOffers[slot]);
        statMenuOpen = false;
        rollStatOffers();
        saveUpgrades();
        saveRun();
    }

    // Run-only stat boost: +25% per stack, cleared when the run ends
    private void applyRunStat(int stat) {
        runStatStacks[stat]++;
        // Keep the current health and shield fractions when the maxima go up
        float healthFraction = maxHealth > 0f ? currentHealth / maxHealth : 1f;
        float shieldFraction = maxShield > 0f ? currentShield / maxShield : 1f;
        applyUpgrades();
        currentHealth = maxHealth * healthFraction;
        currentShield = maxShield * shieldFraction;
        showBanner(RUN_STAT_NAMES[stat] + " " + runStatEffect(stat, 1));
    }

    // Main Boss drop: one random legendary for the rest of the run
    private void grantLegendary(int which) {
        legendaryStacks[which]++;
        showBanner("LEGENDARY " + LEG_NAMES[which] + " x" + legendaryStacks[which]);
    }

    // ===== Kills from anything other than a shot (consumables, walls). Same rewards as a shot kill.
    // The caller removes the enemy from the list.
    private void registerKill(Enemy hit) {
        if (hit.type == Enemy.TYPE_MINI_BOSS) {
            miniBossAlive = false;
            lastMiniBossKilled = true;
            grantStatCode();
        } else if (hit.type == Enemy.TYPE_BOSS) {
            bossAlive = false;
            grantLegendary(random.nextInt(LEG_COUNT));
        }
        long reward = Math.round(hit.reward * greedMultiplier);
        codeBits += reward;
        if (hit.type == Enemy.TYPE_EXPLODER) spawnExplodeZone(hit);

        roundKills++;
        roundCodeBitsEarned += reward;
        roundKillsByType[hit.type]++;
        killsByType[hit.type]++;
        if (hit.type == Enemy.TYPE_MINI_BOSS) {
            roundMiniBossKills++;
        } else if (hit.type == Enemy.TYPE_BOSS) {
            roundBossKills++;
        }

        if (multiplierUnlocked) {
            damageMultiplier += MULTI_PER_KILL;
            if (hit.type == Enemy.TYPE_MINI_BOSS) {
                damageMultiplier += MULTI_MINI_BOSS_KILL;
            } else if (hit.type == Enemy.TYPE_BOSS) {
                damageMultiplier += MULTI_BOSS_KILL;
            }
        }
    }

    // Returns true if the enemy died and was removed from the field
    private boolean finishIfDead(Enemy e) {
        if (e.health <= 0f) {
            registerKill(e);
            enemies.remove(e);
            return true;
        }
        return false;
    }

    // ===== Consumables: bought in the in-round shop, dragged from the inventory onto the field =====
    private static final int CONS_LIGHTNING = 0;
    private static final int CONS_GAS = 1;
    private static final int CONS_WALL = 2;
    private static final int CONS_AUTO = 3;           // Auto Placer: places itself on the field where enemies crowd
    private static final int CONS_COUNT = 4;
    private static final String[] CONS_NAMES = {"Lightning Tower", "Gas Tower", "Spiked Wall", "Auto Placer"};
    private static final long AUTO_UNLOCK_COST = 5000000L;     // upgrade shop, once
    private static final long AUTO_PLACED_COST = 1000000L;     // run shop, per item
    private static final long AUTO_HOLD_COST_BASE = 1000000L;  // level 1 costs this, then x10 per level
    private static final int AUTO_HOLD_MAX_LEVEL = 3;
    private static final int AUTO_BASE_HELD = 1;
    private static final String[] CONS_DESCRIPTIONS = {
            "Zaps the nearest enemy every 0.8s. The zap chains once to a nearby enemy. Lasts 5s.",
            "Damages every enemy inside its area each second. Lasts 5s.",
            "An enemy that touches it dies and counts as a kill. Breaks after 2 kills, plus 2 per Spiked Wall power upgrade.",
            "Drop it on the field, then drag other towers onto it to store them. It re-places a stored tower each time one decays. It decays when it has none left."};
    private static final int CONS_COST = 1000;
    private static final int CONS_BASE_HELD = 3;      // per type, in the inventory (+1 per hold upgrade)
    private static final int CONS_BASE_PLACED = 3;    // placed at once in a round, all types together (+1 per field upgrade)
    private static final float CONS_DURATION = 5f;    // towers base duration (+5s per power upgrade); the wall lasts until it breaks
    private static final float CONS_DURATION_PER_LEVEL = 5f;
    private static final float CONS_SIZE_PER_LEVEL = 0.2f;    // +20% area or length per power level
    private static final float CONS_DAMAGE_PER_LEVEL = 0.5f;  // +50% damage per power level
    private static final float LIGHT_RANGE = 280f;
    private static final float LIGHT_CHAIN_RANGE = 200f;
    private static final float LIGHT_INTERVAL = 0.8f;
    private static final float LIGHT_DAMAGE_MULT = 2f;   // zap damage = player damage x this
    private static final float LIGHT_ARC_TIME = 0.15f;   // how long a zap stays on screen
    private static final float GAS_RADIUS = 210f;
    private static final float GAS_DPS_MULT = 0.6f;      // gas damage per second = player damage x this
    private static final float WALL_HALF_LENGTH = 130f;
    private static final float WALL_THICKNESS = 14f;
    private static final int WALL_KILLS = 2;
    private static final int WALL_KILLS_PER_LEVEL = 2;    // each Spiked Wall power level adds this many kills
    private static final float BOUNCE_JITTER = 0.35f;     // radians (about 20 degrees) either way, on each bounce
    // Enemy movement: base speed, plus this much more per second of the round
    private static final float ENEMY_BASE_SPEED = 60f;
    private static final float ENEMY_SPEED_PER_SEC = 5f;   // was 7.5, then 6: slower climb so speed is manageable near 4 minutes
    // Dodge from the Dodge stat code: diminishing returns, approaching this cap but never reaching it
    private static final float STAT_DODGE_CAP = 0.49f;
    // Cosmetics: the shop costs 10 billion to unlock, each shape and colour 1 billion
    private static final long COSMETICS_UNLOCK_COST = 10_000_000_000L;
    private static final long COSMETIC_COST = 1_000_000_000L;
    private static final String[] PLAYER_SHAPE_NAMES = {"CIRCLE", "STAR", "SQUARE", "CRESCENT", "SPIRAL"};
    private static final int PLAYER_COLOR_BLACK = 0, PLAYER_COLOR_WHITE = 1, PLAYER_COLOR_BLUE = 2,
            PLAYER_COLOR_GREEN = 3, PLAYER_COLOR_PINK = 4, PLAYER_COLOR_COUNT = 5;
    private static final String[] PLAYER_COLOR_NAMES = {"BLACK", "WHITE", "BLUE", "GREEN", "PINK"};
    private static final String[] PLAYER_COLOR_HEX = {"#111111", "#FFFFFF", "#4FC3F7", "#66BB6A", "#F06292"};
    // Background colours (darker, so the enemy palettes stand out). Midnight is the original and is owned from the start.
    private static final int BG_MIDNIGHT = 0, BG_COUNT = 6;
    private static final String[] BG_NAMES = {"MIDNIGHT", "CHARCOAL", "PLUM", "FOREST", "SLATE", "MAROON"};
    private static final String[] BG_HEX = {"#0B1A2E", "#161616", "#1E0E24", "#0C1E14", "#1A2230", "#230E10"};
    private static final String[] ENEMY_TYPE_NAMES = {"NORMAL", "MINI-BOSS", "BOSS", "TANK", "RUNNER", "EXPLODER"};
    // Cosmetic categories and tile icon kinds
    private static final int CAT_PLAYER_SHAPE = 0, CAT_PLAYER_COLOR = 1, CAT_BG = 2, CAT_ENEMY_SHAPE = 3,
            CAT_DOT_SHAPE = 4, CAT_DOT_COLOR = 5;
    private static final int ICON_SHAPE = 0, ICON_COLOR = 1, ICON_BG = 2, ICON_ENEMY = 3, ICON_DOT_SHAPE = 4,
            ICON_DOT_COLOR = 5;
    private static final int PAGE_PLAYER = 0, PAGE_BG = 1, PAGE_ENEMIES = 2, PAGE_DOTS = 3, PAGE_COUNT = 4;
    private static final String[] PAGE_NAMES = {"PLAYER", "BACKGROUND", "ENEMIES", "DOTS"};
    private static final float SPIRAL_LINE = 0.18f;   // spiral line thickness, as a fraction of the shape radius
    private static final float BARRAGE_SPREAD = 0.2f;     // radians the Barrage copy turns away from the original
    // Homing: each stack gives each shot a 10% chance to home. Homing shots turn toward their enemy at this rate.
    private static final float HOMING_CHANCE_PER_STACK = 0.10f;
    private static final float HOMING_TURN_RATE = (float) Math.toRadians(360.0);
    private static final float ECHO_DAMAGE_SCALE = 0.5f;     // Echo shots from Homing + Splitter hit at half damage
    // Momentum: shots inherit a little of the character's turning (px/s per rad/s), capped as a share of shot speed
    private static final float MOMENTUM_PER_TURN = 60f;
    private static final float MOMENTUM_MAX_FRACTION = 0.08f;
    // Auto Next Round: countdown after a run ends, and the height of its toggle bar on the death shop
    private static final float AUTO_NEXT_DELAY = 10f;
    private static final float AUTO_NEXT_BAR_H = 72f;
    private static final float HUD_BOTTOM = 140f;         // drops above this line land in the HUD, so they cancel

    private final int[] consumableInventory = new int[CONS_COUNT];
    private final List<Placed> placedItems = new ArrayList<>();
    private final List<float[]> lightningArcs = new ArrayList<>();   // {x1, y1, x2, y2, timeLeft}
    private boolean shopOpen = false;        // consumable shop overlay; the round pauses while open
    private boolean inventoryOpen = false;   // inventory panel at the bottom; the round keeps running
    private int dragType = -1;               // inventory item being dragged, or -1
    private float dragX, dragY;              // finger position of that drag (screen pixels)
    private int dragPointerId = -1;
    private int touchPointerId = -1;         // pointer of the latest touch-down
    private final Paint towerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lightningPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gasPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wallPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bagPaint = new Paint(Paint.ANTI_ALIAS_FLAG);


    // The player's damage per hit, with the combo and Dmg Multiplier stat included
    private float playerDamage() {
        return attackDamage * (damageMultiplier + runStatStacks[RUN_STAT_DMG_MULT] * RUN_DMG_MULT_BONUS);
    }

    // Shield first (Colossus), then health
    private void hitEnemyWithItem(Enemy e, float dmg) {
        roundDamageDealt += dmg;
        if (e.shield > 0f) {
            float absorbed = Math.min(e.shield, dmg);
            e.shield -= absorbed;
            dmg -= absorbed;
        }
        e.health -= dmg;
    }

    // ----- Consumable upgrade levels -----
    private float consumableSizeMult(int type) {
        return 1f + CONS_SIZE_PER_LEVEL * consumableLevel[type];
    }

    private float consumableDamageMult(int type) {
        return 1f + CONS_DAMAGE_PER_LEVEL * consumableLevel[type];
    }

    // Kills a Spiked Wall lasts through: the base plus the wall power upgrades. Upgrades only happen between runs,
    // so this is the same for every wall in a run.
    private int wallMaxKills() {
        return WALL_KILLS + WALL_KILLS_PER_LEVEL * consumableLevel[CONS_WALL];
    }

    // Towers last 5s plus 5s per power level. The wall has no timer.
    private float consumableDuration(int type) {
        return CONS_DURATION + CONS_DURATION_PER_LEVEL * consumableLevel[type];
    }

    // Lightning: the first hit plus one chained enemy, and one more per power level
    private int consumableChainCount() {
        return 1 + consumableLevel[CONS_LIGHTNING];
    }

    private int consumableHoldMax(int type) {
        int base = type == CONS_AUTO ? AUTO_BASE_HELD : CONS_BASE_HELD;
        return base + consumableHoldLevel[type];
    }

    // Run shop price: Auto Placer costs more than the other consumables
    private long consumableCost(int type) {
        return type == CONS_AUTO ? AUTO_PLACED_COST : CONS_COST;
    }

    private int fieldSlotsMax() {
        return CONS_BASE_PLACED + fieldSlotLevel;
    }

    private Enemy nearestEnemy(float x, float y, float range, List<Enemy> exclude) {
        Enemy best = null;
        float bestD2 = range * range;
        for (Enemy e : enemies) {
            if (exclude.contains(e) || invulnerable(e)) continue;
            float dx = e.x - x;
            float dy = e.y - y;
            float d2 = dx * dx + dy * dy;
            if (d2 <= bestD2) {
                bestD2 = d2;
                best = e;
            }
        }
        return best;
    }

    // Distance from point P to segment A-B
    private static float distToSegment(float px, float py, float ax, float ay, float bx, float by) {
        float dx = bx - ax;
        float dy = by - ay;
        float len2 = dx * dx + dy * dy;
        float t = len2 <= 0f ? 0f : Math.max(0f, Math.min(1f, ((px - ax) * dx + (py - ay) * dy) / len2));
        float cx = ax + t * dx - px;
        float cy = ay + t * dy - py;
        return (float) Math.sqrt(cx * cx + cy * cy);
    }

    // Lightning tower zap: hits the nearest enemy in range, then chains once to the nearest enemy near that one
    private void lightningStrike(Placed p) {
        Enemy first = nearestEnemy(p.x, p.y, LIGHT_RANGE * p.size, new ArrayList<Enemy>());
        if (first == null) return;
        float dmg = playerDamage() * LIGHT_DAMAGE_MULT * p.dmgMult;
        List<Enemy> hit = new ArrayList<>();
        hit.add(first);
        lightningArcs.add(new float[]{p.x, p.y, first.x, first.y, LIGHT_ARC_TIME});
        hitEnemyWithItem(first, dmg);
        finishIfDead(first);

        // Each jump goes from the last enemy struck to the nearest one it has not hit yet
        Enemy from = first;
        for (int jump = 0; jump < p.chainJumps; jump++) {
            Enemy next = nearestEnemy(from.x, from.y, LIGHT_CHAIN_RANGE * p.size, hit);
            if (next == null) break;
            lightningArcs.add(new float[]{from.x, from.y, next.x, next.y, LIGHT_ARC_TIME});
            hitEnemyWithItem(next, dmg);
            finishIfDead(next);
            hit.add(next);
            from = next;
        }
    }

    // Runs every frame during a round: tower timers, gas damage, lightning zaps, and wall contacts
    private void updateConsumables(float dt) {
        Iterator<float[]> arcIt = lightningArcs.iterator();
        while (arcIt.hasNext()) {
            float[] a = arcIt.next();
            a[4] -= dt;
            if (a[4] <= 0f) arcIt.remove();
        }

        Iterator<Placed> it = placedItems.iterator();
        while (it.hasNext()) {
            Placed p = it.next();
            if (p.type == CONS_WALL || p.type == CONS_AUTO) continue;   // walls break on kills; placers are below
            p.timeLeft -= dt;
            if (p.timeLeft <= 0f) {
                it.remove();
                continue;
            }
            if (p.type == CONS_LIGHTNING) {
                p.strikeTimer -= dt;
                if (p.strikeTimer <= 0f) {
                    p.strikeTimer = LIGHT_INTERVAL;
                    lightningStrike(p);
                }
            } else if (p.type == CONS_GAS) {
                float dps = playerDamage() * GAS_DPS_MULT * p.dmgMult;
                float radius = GAS_RADIUS * p.size;
                // Index loop: a kill removes the enemy, so the index steps back to visit the one that moved into its place
                for (int i = 0; i < enemies.size(); i++) {
                    Enemy e = enemies.get(i);
                    if (invulnerable(e)) continue;
                    float dx = e.x - p.x;
                    float dy = e.y - p.y;
                    if (dx * dx + dy * dy <= radius * radius) {
                        hitEnemyWithItem(e, dps * dt);
                        if (finishIfDead(e)) i--;
                    }
                }
            }
        }

        // Auto placers re-place their stored tower when the last one they placed is gone.
        // Done on a copy, because placing adds to and removing takes from the field list.
        for (Placed a : new ArrayList<>(placedItems)) {
            if (a.type == CONS_AUTO) updateAutoPlacer(a, dt);
        }

        // Spiked wall: an enemy touching it dies and counts as a kill. Two kills and the wall breaks.
        for (Placed w : placedItems) {
            if (w.type != CONS_WALL) continue;
            for (int i = 0; i < enemies.size(); i++) {
                if (w.kills >= wallMaxKills()) break;
                Enemy e = enemies.get(i);
                if (invulnerable(e)) continue;
                if (distToSegment(e.x, e.y, w.x, w.y, w.x2, w.y2) < e.radius + WALL_THICKNESS) {
                    registerKill(e);
                    enemies.remove(i);
                    i--;
                    w.kills++;
                }
            }
        }
        Iterator<Placed> wallIt = placedItems.iterator();
        while (wallIt.hasNext()) {
            Placed w = wallIt.next();
            if (w.type == CONS_WALL && w.kills >= wallMaxKills()) wallIt.remove();
        }
    }

    // Puts an inventory item on the field at a world position
    private void placeConsumable(int type, float wx, float wy) {
        if (consumableInventory[type] <= 0) return;
        if (placedItems.size() >= fieldSlotsMax()) {
            showBanner("Only " + fieldSlotsMax() + " can be placed at once");
            return;
        }
        consumableInventory[type]--;
        placedItems.add(makePlaced(type, wx, wy));
        roundConsumablesPlaced++;
        saveRun();
    }

    // Builds a field item with its upgrade levels applied. Used for player drops and for auto placer re-placements.
    private Placed makePlaced(int type, float wx, float wy) {
        float size = consumableSizeMult(type);
        Placed p;
        if (type == CONS_WALL) {
            // The wall lies across the line from the player to the drop point, so enemies coming in meet it
            float dx = wx - homeX();
            float dy = wy - homeY();
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            float tx = len < 1f ? 1f : -dy / len;
            float ty = len < 1f ? 0f : dx / len;
            float half = WALL_HALF_LENGTH * size;
            p = new Placed(type, wx - tx * half, wy - ty * half,
                    wx + tx * half, wy + ty * half, 0f, 0f, 0);
        } else if (type == CONS_AUTO) {
            // The placer itself: it sits on the field until it is fed, then lasts while it has towers
            p = new Placed(type, wx, wy, wx, wy, CONS_DURATION, 0f, 0);
        } else {
            p = new Placed(type, wx, wy, wx, wy, consumableDuration(type), LIGHT_INTERVAL, 0);
            p.chainJumps = type == CONS_LIGHTNING ? consumableChainCount() : 0;
        }
        p.size = size;
        p.dmgMult = consumableDamageMult(type);
        return p;
    }

    // Auto placer, once per frame. While the tower it placed last is still on the field, it waits.
    // When that tower is gone it pulls the next one from the inventory slot of its type. If that slot is
    // empty, the placer removes itself. An unfed placer has no type yet, so it places nothing and never removes itself.
    private void updateAutoPlacer(Placed a, float dt) {
        if (a.child != null && placedItems.contains(a.child)) return;
        a.child = null;
        if (!a.fed) return;   // waits, idle, until a tower is dropped on it
        if (consumableInventory[a.stored] > 0) {
            consumableInventory[a.stored]--;
            Placed tower = makePlaced(a.stored, a.x, a.y);
            placedItems.add(tower);
            a.child = tower;
            roundConsumablesPlaced++;
            return;
        }
        // Nothing left of this type in the inventory: the placer destroys itself
        placedItems.remove(a);
        showBanner("Auto Placer ran out of " + CONS_NAMES[a.stored]);
    }

    // Drops a tower from the inventory onto an Auto Placer. The tower is consumed: the placer takes its type,
    // and that tower goes straight down as the placer's first tower. Replacements come from the inventory.
    // An auto placer is bound to one tower type for its life, so later drops are refused.
    private void feedAutoPlacer(Placed a, int type) {
        if (a.fed) {
            showBanner("Auto Placer already uses " + CONS_NAMES[a.stored]);
            return;
        }
        if (consumableInventory[type] <= 0) return;
        consumableInventory[type]--;
        a.stored = type;
        a.fed = true;
        Placed tower = makePlaced(type, a.x, a.y);
        placedItems.add(tower);
        a.child = tower;
        roundConsumablesPlaced++;
        showBanner("Auto Placer takes " + CONS_NAMES[type] + " from your inventory");
        saveRun();
    }

    // The auto placer under a world position, or null
    private Placed autoPlacerAt(float wx, float wy) {
        for (Placed p : placedItems) {
            if (p.type != CONS_AUTO) continue;
            float dx = p.x - wx;
            float dy = p.y - wy;
            if (dx * dx + dy * dy <= 70f * 70f) return p;
        }
        return null;
    }

    private void clearConsumables() {
        for (int i = 0; i < CONS_COUNT; i++) consumableInventory[i] = 0;
        placedItems.clear();
        lightningArcs.clear();
        explodeZones.clear();
        bossBaseBonus = 0f;
        shopOpen = false;
        inventoryOpen = false;
        dragType = -1;
        dragPointerId = -1;
    }

    // ----- Drag from the inventory: press a slot, drag, release on the field to place -----
    private void startItemDrag(int type, float x, float y) {
        dragType = type;
        dragX = x;
        dragY = y;
        dragPointerId = touchPointerId;
    }

    // Released over the field: place it. Released over the inventory, HUD or buttons: cancel.
    private void finishItemDrag(float x, float y) {
        int type = dragType;
        dragType = -1;
        dragPointerId = -1;
        if (type < 0) return;
        if (y < HUD_BOTTOM || y > inventoryPanelRect()[1] || inside(bagButtonRect(), x, y)) return;
        float wx = homeX() + (x - homeX()) / worldZoom;
        float wy = homeY() + (y - homeY()) / worldZoom;
        // Dropped onto an Auto Placer: the tower is consumed into it instead of placed on the field
        Placed placer = autoPlacerAt(wx, wy);
        if (placer != null) {
            if (type == CONS_AUTO) {
                showBanner("Auto Placer cannot consume another Auto Placer");
                return;
            }
            feedAutoPlacer(placer, type);
            return;
        }
        placeConsumable(type, wx, wy);
    }

    // Keeps the drag going while the finger moves, and drops the item when it lifts
    private void updateItemDrag(MotionEvent event) {
        if (dragType < 0) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_MOVE) {
            int i = event.findPointerIndex(dragPointerId);
            if (i >= 0) {
                dragX = event.getX(i);
                dragY = event.getY(i);
            }
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_POINTER_UP) {
            int idx = event.getActionIndex();
            if (event.getPointerId(idx) == dragPointerId) finishItemDrag(event.getX(idx), event.getY(idx));
        } else if (action == MotionEvent.ACTION_CANCEL) {
            dragType = -1;
            dragPointerId = -1;
        }
    }

    // ----- Layout -----
    private float[] hudShopRect() { return scaledHudRect(530f, getHeight() - 150f, 760f, getHeight() - 40f); }

    // Round button with an embossed bag. Its centre is in the top right, under the HUD strip.
    private float[] bagButtonRect() {
        float cx = getWidth() - 90f;
        float cy = 190f;
        float r = 46f * hudButtonScale();
        return new float[]{cx - r, cy - r, cx + r, cy + r};
    }

    // Inventory panel: a strip just above the bottom buttons
    private float[] inventoryPanelRect() {
        return new float[]{30f, getHeight() - 300f, getWidth() - 30f, getHeight() - 165f};
    }

    private float[] inventorySlotRect(int i) {
        float[] p = inventoryPanelRect();
        float slotW = (p[2] - p[0] - 40f - 2f * 16f) / CONS_COUNT;
        float left = p[0] + 20f + i * (slotW + 16f);
        return new float[]{left, p[1] + 15f, left + slotW, p[3] - 15f};
    }

    private float[] consumableShopPanelRect() {
        float top = getHeight() * 0.2f;
        return new float[]{SHOP_MARGIN, top, getWidth() - SHOP_MARGIN, top + 960f};
    }

    private float[] consumableRowRect(int i) {
        float[] p = consumableShopPanelRect();
        float top = p[1] + 150f + i * 160f;
        return new float[]{p[0] + 30f, top, p[2] - 30f, top + 140f};
    }

    private float[] consumableShopCloseRect() {
        float[] p = consumableShopPanelRect();
        return new float[]{p[0] + 30f, p[3] - 110f, p[2] - 30f, p[3] - 30f};
    }

    // ----- Shop -----
    private void openConsumableShop() {
        firePointerId = -1;
        firePressed = false;
        shopOpen = true;
    }

    private void buyConsumable(int type) {
        if (type == CONS_AUTO && !autoPlacedUnlocked) {
            showBanner("Unlock Auto Placer in the upgrade shop first");
            return;
        }
        long cost = consumableCost(type);
        if (codeBits < cost) {
            showBanner("Not enough Code Bits");
            return;
        }
        if (consumableInventory[type] >= consumableHoldMax(type)) {
            showBanner("Inventory full: " + CONS_NAMES[type]);
            return;
        }
        codeBits -= cost;
        consumableInventory[type]++;
        saveUpgrades();
        saveRun();
        showBanner("Bought " + CONS_NAMES[type]);
    }

    // Press a row to buy once. Hold it to keep buying, like the upgrade list.
    private void handleConsumableShopClick(float x, float y) {
        for (int i = 0; i < CONS_COUNT; i++) {
            if (inside(consumableRowRect(i), x, y)) {
                buttonClickVibe();
                buyConsumable(i);
                shopHoldRow = i;
                shopHoldNextMs = System.currentTimeMillis() + HOLD_DELAY_MS;
                return;
            }
        }
        if (inside(consumableShopCloseRect(), x, y)) {
            buttonClickVibe();
            shopOpen = false;
        }
    }

    // Called every frame while the shop is open: a held row keeps buying after a short delay
    private void updateShopRepeat() {
        if (!shopOpen || shopHoldRow < 0 || !touchDown) return;
        long now = System.currentTimeMillis();
        if (now < shopHoldNextMs) return;
        buyConsumable(shopHoldRow);
        shopHoldNextMs = now + HOLD_REPEAT_MS;
    }

    private void drawConsumableShop(Canvas canvas) {
        canvas.drawRect(0, 0, getWidth(), getHeight(), dimPaint);
        float[] p = consumableShopPanelRect();
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopPanelPaint);
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopBorderPaint);

        drawCenteredText(canvas, "CONSUMABLE SHOP", p[1] + 80f, titlePaint(56f));
        smallText.setTextSize(34f);
        drawCenteredText(canvas, "Code Bits: " + codeBits, p[1] + 130f, smallText);

        for (int i = 0; i < CONS_COUNT; i++) {
            float[] r = consumableRowRect(i);
            canvas.drawRoundRect(r[0], r[1], r[2], r[3], 16f, 16f, pressedAt(r) ? buttonPressedPaint : buttonPaint);
            textPaint.setTextSize(40f);
            String title = CONS_NAMES[i] + (i == CONS_AUTO && !autoPlacedUnlocked ? " (locked)" : "   " + consumableCost(i) + " Code Bits");
            canvas.drawText(title, r[0] + 30f, r[1] + 52f, textPaint);
            textPaint.setTextSize(42f);
            smallText.setTextSize(28f);
            String owned = "Owned " + consumableInventory[i] + "/" + consumableHoldMax(i);
            canvas.drawText(owned, r[2] - 30f - smallText.measureText(owned), r[1] + 52f, smallText);
            smallText.setTextSize(26f);
            float y = r[1] + 88f;
            for (String line : wrapText(CONS_DESCRIPTIONS[i], r[2] - r[0] - 60f, smallText)) {
                canvas.drawText(line, r[0] + 30f, y, smallText);
                y += 28f;
            }
        }
        drawButton(canvas, consumableShopCloseRect(), "CLOSE");
    }

    // ----- Bag button and inventory -----
    // Embossed bag: a dark copy offset down-right, a light copy offset up-left, and the bag itself between them
    private void drawBagIcon(Canvas canvas, float cx, float cy, int color) {
        bagPaint.setStyle(Paint.Style.FILL);
        bagPaint.setColor(color);
        canvas.drawRoundRect(cx - 22f, cy - 8f, cx + 22f, cy + 24f, 7f, 7f, bagPaint);
        bagPaint.setStyle(Paint.Style.STROKE);
        bagPaint.setStrokeWidth(6f);
        canvas.drawArc(cx - 13f, cy - 26f, cx + 13f, cy + 2f, 180f, 180f, false, bagPaint);
        bagPaint.setStyle(Paint.Style.FILL);
    }

    private void drawBagButton(Canvas canvas) {
        float[] r = bagButtonRect();
        float cx = (r[0] + r[2]) / 2f;
        float cy = (r[1] + r[3]) / 2f;
        boolean pressed = pressedAt(r);
        float s = hudButtonScale();
        canvas.save();
        canvas.scale(s, s, cx, cy);   // the whole button, icon included, scales together
        canvas.drawCircle(cx, cy, 46f, pressed || inventoryOpen ? accentPressedPaint : accentPaint);
        drawBagIcon(canvas, cx + 2f, cy + 3f, 0xFF4A2C00);   // shadow
        drawBagIcon(canvas, cx - 1f, cy - 2f, 0xFFFFE08A);   // highlight
        drawBagIcon(canvas, cx, cy, 0xFF8C5A00);             // the bag
        canvas.restore();
    }

    private void drawConsumableIcon(Canvas canvas, int type, float cx, float cy, float scale) {
        if (type == CONS_LIGHTNING) {
            towerPaint.setColor(0xFFFDD835);
            canvas.drawCircle(cx, cy, 18f * scale, towerPaint);
            lightningPaint.setStyle(Paint.Style.STROKE);
            lightningPaint.setStrokeWidth(4f * scale);
            lightningPaint.setColor(0xFFFFF59D);
            canvas.drawCircle(cx, cy, 28f * scale, lightningPaint);
            lightningPaint.setStyle(Paint.Style.FILL);
        } else if (type == CONS_GAS) {
            gasPaint.setColor(0xFF9CCC65);
            gasPaint.setAlpha(120);
            canvas.drawCircle(cx, cy, 30f * scale, gasPaint);
            gasPaint.setAlpha(255);
            towerPaint.setColor(0xFF7CB342);
            canvas.drawCircle(cx, cy, 12f * scale, towerPaint);
        } else if (type == CONS_AUTO) {
            towerPaint.setColor(0xFF26C6DA);
            canvas.drawCircle(cx, cy, 18f * scale, towerPaint);
            lightningPaint.setStyle(Paint.Style.STROKE);
            lightningPaint.setStrokeWidth(4f * scale);
            lightningPaint.setColor(0xFFB2EBF2);
            canvas.drawCircle(cx, cy, 28f * scale, lightningPaint);
            lightningPaint.setStyle(Paint.Style.FILL);
        } else {
            wallPaint.setStyle(Paint.Style.STROKE);
            wallPaint.setStrokeWidth(8f * scale);
            wallPaint.setColor(0xFFB0BEC5);
            canvas.drawLine(cx - 34f * scale, cy, cx + 34f * scale, cy, wallPaint);
            wallPaint.setStyle(Paint.Style.FILL);
        }
    }

    private void drawInventory(Canvas canvas) {
        float[] p = inventoryPanelRect();
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 20f, 20f, shopPanelPaint);
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 20f, 20f, shopBorderPaint);
        for (int i = 0; i < CONS_COUNT; i++) {
            float[] r = inventorySlotRect(i);
            canvas.drawRoundRect(r[0], r[1], r[2], r[3], 14f, 14f, pressedAt(r) ? buttonPressedPaint : buttonPaint);
            smallText.setTextSize(24f);
            canvas.drawText(CONS_NAMES[i], r[0] + 14f, r[1] + 36f, smallText);
            smallText.setTextSize(30f);
            canvas.drawText("x" + consumableInventory[i], r[0] + 14f, r[3] - 16f, smallText);
            drawConsumableIcon(canvas, i, r[2] - 48f, (r[1] + r[3]) / 2f, 1f);
        }
    }

    // The item following the finger during a drag
    private void drawItemGhost(Canvas canvas) {
        if (dragType < 0) return;
        drawConsumableIcon(canvas, dragType, dragX, dragY, 1.3f);
    }

    // Placed consumables, drawn inside the zoomed world
    private void drawPlacedItems(Canvas canvas) {
        for (Placed p : placedItems) {
            if (p.type == CONS_LIGHTNING) {
                lightningPaint.setStyle(Paint.Style.STROKE);
                lightningPaint.setStrokeWidth(3f);
                lightningPaint.setColor(0xFFFFF176);
                lightningPaint.setAlpha(70);
                canvas.drawCircle(p.x, p.y, LIGHT_RANGE * p.size, lightningPaint);
                lightningPaint.setAlpha(255);
                lightningPaint.setStyle(Paint.Style.FILL);
                towerPaint.setColor(0xFFFDD835);
                canvas.drawCircle(p.x, p.y, 22f, towerPaint);
            } else if (p.type == CONS_GAS) {
                gasPaint.setColor(0xFF9CCC65);
                gasPaint.setAlpha(70);
                canvas.drawCircle(p.x, p.y, GAS_RADIUS * p.size, gasPaint);
                gasPaint.setAlpha(255);
                towerPaint.setColor(0xFF7CB342);
                canvas.drawCircle(p.x, p.y, 18f, towerPaint);
            } else if (p.type == CONS_AUTO) {
                // Auto placer: cyan hub, a ring, its tower type's icon above it, and how many are left to re-place
                towerPaint.setColor(0xFF26C6DA);
                canvas.drawCircle(p.x, p.y, 20f, towerPaint);
                lightningPaint.setStyle(Paint.Style.STROKE);
                lightningPaint.setStrokeWidth(3f);
                lightningPaint.setColor(0xFFB2EBF2);
                lightningPaint.setAlpha(170);
                canvas.drawCircle(p.x, p.y, 30f, lightningPaint);
                lightningPaint.setAlpha(255);
                lightningPaint.setStyle(Paint.Style.FILL);
                if (p.stored >= 0) {
                    drawConsumableIcon(canvas, p.stored, p.x, p.y - 46f, 0.6f);
                }
                smallText.setTextSize(26f);
                smallText.setColor(COLOR_TEXT);
                String count = p.stored >= 0 ? "x" + consumableInventory[p.stored] : "unfed";
                canvas.drawText(count, p.x - smallText.measureText(count) / 2f, p.y + 52f, smallText);
            } else {
                wallPaint.setStyle(Paint.Style.STROKE);
                wallPaint.setStrokeWidth(2f * WALL_THICKNESS);
                wallPaint.setColor(0xFFB0BEC5);
                canvas.drawLine(p.x, p.y, p.x2, p.y2, wallPaint);
                wallPaint.setStyle(Paint.Style.FILL);
                wallPaint.setColor(0xFFECEFF1);
                for (int k = 0; k <= 4; k++) {
                    float t = k / 4f;
                    canvas.drawCircle(p.x + (p.x2 - p.x) * t, p.y + (p.y2 - p.y) * t, 5f, wallPaint);
                }
            }
        }
        // Lightning zaps: a bright line that fades out
        for (float[] a : lightningArcs) {
            lightningPaint.setStyle(Paint.Style.STROKE);
            lightningPaint.setStrokeWidth(5f);
            lightningPaint.setColor(0xFFFFF59D);
            lightningPaint.setAlpha((int) (255 * Math.max(0f, a[4] / LIGHT_ARC_TIME)));
            canvas.drawLine(a[0], a[1], a[2], a[3], lightningPaint);
            lightningPaint.setAlpha(255);
            lightningPaint.setStyle(Paint.Style.FILL);
        }
    }

    // Run ends: drops are removed and the base stats come back
    private void clearRunDrops() {
        for (int i = 0; i < RUN_STAT_COUNT; i++) runStatStacks[i] = 0;
        for (int i = 0; i < LEG_COUNT; i++) legendaryStacks[i] = 0;
        bannerTimer = 0f;
        applyUpgrades();
    }

    private void showBanner(String text) {
        bannerText = text;
        bannerTimer = BANNER_TIME;
    }

    // Reflects a shot that has crossed a screen edge back inside. Returns true if it bounced.
    private boolean bounceOffEdge(Projectile p) {
        boolean bounced = false;
        float left = worldLeft();
        float right = worldRight();
        float top = worldTop();
        float bottom = worldBottom();
        if (p.x < left && p.vx < 0f) {
            p.x = 2f * left - p.x;
            p.vx = -p.vx;
            jitterVelocity(p, 1f, 0f);
            bounced = true;
        } else if (p.x > right && p.vx > 0f) {
            p.x = 2f * right - p.x;
            p.vx = -p.vx;
            jitterVelocity(p, -1f, 0f);
            bounced = true;
        }
        if (p.y < top && p.vy < 0f) {
            p.y = 2f * top - p.y;
            p.vy = -p.vy;
            jitterVelocity(p, 0f, 1f);
            bounced = true;
        } else if (p.y > bottom && p.vy > 0f) {
            p.y = 2f * bottom - p.y;
            p.vy = -p.vy;
            jitterVelocity(p, 0f, -1f);
            bounced = true;
        }
        return bounced;
    }

    // The largest text size up to 'size' at which 'text' fits the screen width (with a 32 px margin each side)
    private float fitTextSize(String text, float size) {
        float maxW = getWidth() - 64f;
        smallText.setTextSize(size);
        float w = smallText.measureText(text);
        if (w <= maxW) return size;
        return Math.max(14f, size * maxW / w);
    }

    // Shows the run drops under the HUD, plus a short banner when something new drops
    private void drawRunDrops(Canvas canvas) {
        // Buff line: sits in the inventory's spot when closed, and moves above the panel when it is open
        // Closed: sits just above the bottom buttons (their top is at height - 150; the synergy line is 28 below)
        float target = inventoryOpen ? inventoryPanelRect()[1] - 36f : getHeight() - 200f;
        if (!buffLineReady) {
            buffLineY = target;
            buffLineReady = true;
        } else {
            buffLineY += (target - buffLineY) * 0.2f;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < LEG_COUNT; i++) {
            if (legendaryStacks[i] > 0) sb.append(LEG_NAMES[i]).append(" x").append(legendaryStacks[i]).append("   ");
        }
        for (int i = 0; i < RUN_STAT_COUNT; i++) {
            if (runStatStacks[i] > 0) {
                sb.append(runStatEffect(i, runStatStacks[i])).append(" ").append(RUN_STAT_NAMES[i]).append("   ");
            }
        }
        if (sb.length() > 0) {
            smallText.setTextSize(fitTextSize(sb.toString().trim(), 24f * hudTextScale()));
            smallText.setColor(COLOR_TEXT);
            canvas.drawText(sb.toString().trim(), 32f, buffLineY, smallText);
        }
        String synergies = synergyList();
        if (!synergies.isEmpty()) {
            smallText.setTextSize(fitTextSize("Synergy: " + synergies, 24f * hudTextScale()));
            smallText.setColor(Color.parseColor("#FFB74D"));
            canvas.drawText("Synergy: " + synergies, 32f, buffLineY + 28f, smallText);
            smallText.setColor(COLOR_TEXT);
        }
    }

    // A crit that kills leaves an X where the enemy died, in screen space. If it died off screen,
    // the X goes on the screen edge nearest to where it died.
    private void spawnCritMark(Enemy e, int tier) {
        if (!critIndicatorOn) return;
        float[] p = indicatorScreenPos(e);
        // The damage mark for the same hit is spawned first, so the X waits a moment after it
        float delay = damageIndicatorMode == DAMAGE_IND_OFF ? 0f
                : INDICATOR_STAGGER_MIN + random.nextFloat() * (INDICATOR_STAGGER_MAX - INDICATOR_STAGGER_MIN);
        critMarks.add(newIndicatorMark(p[0], p[1], tier, 0f, delay));
    }

    // A damage indicator where a projectile hit. Same placement, duration and cleanup as the crit X.
    private void spawnDamageMark(Enemy e, float damage, int tier) {
        if (damageIndicatorMode == DAMAGE_IND_OFF) return;
        float[] p = indicatorScreenPos(e);
        damageMarks.add(newIndicatorMark(p[0], p[1], tier, damage, 0f));
    }

    // A new indicator mark, drifting in a random direction at low speed
    private float[] newIndicatorMark(float x, float y, int tier, float damage, float delay) {
        double angle = random.nextDouble() * 2.0 * Math.PI;
        return new float[]{x, y, CRIT_MARK_TIME, tier, damage,
                (float) (Math.cos(angle) * INDICATOR_DRIFT_SPEED), (float) (Math.sin(angle) * INDICATOR_DRIFT_SPEED), delay};
    }

    // Ages every mark: waits out its stagger delay, then drifts and counts down its life. Expired marks are removed.
    private void updateIndicatorMarks(List<float[]> marks, float dt) {
        Iterator<float[]> it = marks.iterator();
        while (it.hasNext()) {
            float[] m = it.next();
            if (m[7] > 0f) {
                m[7] -= dt;
                continue;
            }
            m[2] -= dt;
            m[0] += m[5] * dt;
            m[1] += m[6] * dt;
            if (m[2] <= 0f) it.remove();
        }
    }

    // Screen position for an indicator: the enemy's spot, kept inside the screen edges (padded)
    private float[] indicatorScreenPos(Enemy e) {
        float sx = homeX() + (e.x - homeX()) * worldZoom;
        float sy = homeY() + (e.y - homeY()) * worldZoom;
        float pad = 40f;
        sx = Math.max(pad, Math.min(getWidth() - pad, sx));
        sy = Math.max(pad, Math.min(getHeight() - pad, sy));
        return new float[]{sx, sy};
    }

    // White X for a crit, yellow for a super crit, red for a hyper crit. Fades out.
    private void drawCritMarks(Canvas canvas) {
        critPaint.setStyle(Paint.Style.STROKE);
        critPaint.setStrokeWidth(4f);
        critPaint.setStrokeCap(Paint.Cap.ROUND);
        for (float[] m : critMarks) {
            if (m[7] > 0f) continue;   // still waiting for its stagger delay
            int tier = (int) m[3];
            critPaint.setColor(tier >= 3 ? 0xFFFF1744 : tier == 2 ? 0xFFFFEB3B : 0xFFFFFFFF);
            critPaint.setAlpha((int) (255 * Math.max(0f, m[2] / CRIT_MARK_TIME)));
            float s = 12f;
            canvas.drawLine(m[0] - s, m[1] - s, m[0] + s, m[1] + s, critPaint);
            canvas.drawLine(m[0] + s, m[1] - s, m[0] - s, m[1] + s, critPaint);
        }
        critPaint.setAlpha(255);
    }

    // Damage indicator: a number (NUMBERS) or the chosen shape and colour as a dot (DOT). Colours follow the crit tier.
    private void drawDamageMarks(Canvas canvas) {
        if (damageIndicatorMode == DAMAGE_IND_OFF) return;
        for (float[] m : damageMarks) {
            if (m[7] > 0f) continue;   // still waiting for its stagger delay
            int alpha = (int) (255 * Math.max(0f, m[2] / CRIT_MARK_TIME));
            int tier = (int) m[3];
            if (damageIndicatorMode == DAMAGE_IND_DOT) {
                drawDamageDot(canvas, m[0], m[1], alpha);
            } else {
                int base = tier >= 3 ? 0xFFFF1744 : tier == 2 ? 0xFFFFEB3B : 0xFFFFFFFF;
                damageNumberPaint.setStyle(Paint.Style.FILL);
                damageNumberPaint.setTextAlign(Paint.Align.CENTER);
                damageNumberPaint.setTextSize(34f);
                damageNumberPaint.setColor(base);
                damageNumberPaint.setAlpha(alpha);
                canvas.drawText(formatDamage(m[4]), m[0], m[1] + 12f, damageNumberPaint);
            }
        }
        damageNumberPaint.setAlpha(255);
    }

    // The dot uses the shape and colour chosen in the cosmetics DOTS page
    private void drawDamageDot(Canvas canvas, float x, float y, int alpha) {
        int color = Color.parseColor(PLAYER_COLOR_HEX[dotColorChoice]);
        drawShapeIconAlpha(canvas, dotShapeChoice, x, y, DAMAGE_DOT_RADIUS, color, alpha,
                dotColorChoice == PLAYER_COLOR_BLACK);
    }

    // Whole numbers for hits of 10 and up, one decimal below that so small hits do not show as 0
    private static String formatDamage(float damage) {
        if (damage >= 10f) return formatNumber(damage);
        return String.format(Locale.US, "%.1f", damage);
    }

    // Shop and purchase banner. Drawn last in drawScene so it sits above the darkened shop overlays.
    private void drawBanner(Canvas canvas) {
        if (bannerTimer <= 0f) return;
        bannerPaint.setColor(Color.parseColor("#FFB74D"));
        bannerPaint.setTextSize(40f * hudTextScale());
        bannerPaint.setFakeBoldText(true);
        // Fades out over the last second so a banner does not cut off abruptly
        bannerPaint.setAlpha((int) (255 * Math.min(1f, bannerTimer / 1f)));
        canvas.drawText(bannerText, (getWidth() - bannerPaint.measureText(bannerText)) / 2f, 236f, bannerPaint);
        bannerPaint.setAlpha(255);
    }

    // Returns the fraction t in [0,1] of segment A->B where it first enters a circle
    // centred at C with radius r, or -1 if it never does.
    private static float segmentHitT(float ax, float ay, float bx, float by,
                                     float cx, float cy, float r) {
        float dx = bx - ax, dy = by - ay;
        float fx = ax - cx, fy = ay - cy;
        float c = fx * fx + fy * fy - r * r;
        if (c <= 0f) return 0f;                 // already inside at the start of the step
        float a = dx * dx + dy * dy;
        if (a <= 0f) return -1f;                // no movement this step
        float b = 2f * (fx * dx + fy * dy);
        float disc = b * b - 4f * a * c;
        if (disc < 0f) return -1f;              // path misses the circle
        float t = (-b - (float) Math.sqrt(disc)) / (2f * a);
        return (t >= 0f && t <= 1f) ? t : -1f;
    }

    // Returns true when this call used the main boss slot (boss, or a mini boss standing in for it)
    private boolean handleBossSpawns() {
        boolean mainSlot = false;
        // Boss every 60 seconds – only if previous mini boss was killed.
        // Checked BEFORE the mini boss so that a boss takes the place of the
        // mini boss due at the same moment (both timers land on multiples of 60s).
        if (gameTime >= nextBossTime) {
            if (lastMiniBossKilled && !bossAlive) {
                spawnBoss();
            } else {
                // Previous mini boss still alive or was not killed → spawn another mini boss instead
                spawnMiniBoss();
            }
            nextBossTime += 60f;
            // The boss (or substitute mini boss) uses this 30s slot; next mini boss is 30s later
            nextMiniBossTime = nextBossTime - 30f;
            mainSlot = true;
        }

        // Mini Boss every 30 seconds, unless a boss took its slot above
        if (gameTime >= nextMiniBossTime) {
            spawnMiniBoss();
            nextMiniBossTime += 30f;
        }
        return mainSlot;
    }

    // Every 3 minutes enemy speed drops to ENEMY_SPEED_RESET_FRACTION of the peak it reached, and the speed lost is
    // added flat to every enemy's health, contact damage and reward. Enemies already on the field slow by the same share.
    // The old version multiplied the whole linear ramp by 0.5 each step, so the speed kept shrinking after a few steps.
    private void applyEnemyScalingStep() {
        float peak = enemyBaseSpeedNow();
        float cut = (peak - peak * ENEMY_SPEED_RESET_FRACTION) * enemyMultiplier();
        enemyCycleStartSpeed = peak * ENEMY_SPEED_RESET_FRACTION;
        enemyCycleStartTime = gameTime;
        enemyScaleSteps++;
        enemyFlatBonus += cut;
        for (Enemy e : enemies) {
            e.speed *= ENEMY_SPEED_RESET_FRACTION;
            e.baseSpeed *= ENEMY_SPEED_RESET_FRACTION;
            e.health += cut;
            e.maxHealth += cut;
            e.damage += cut;
            e.reward += Math.round(cut);
        }
    }

    // Base enemy speed right now: climbs from the start of the current cycle
    private float enemyBaseSpeedNow() {
        return enemyCycleStartSpeed + ENEMY_SPEED_PER_SEC * (gameTime - enemyCycleStartTime);
    }

    // Current enemy speed as a share of the plain linear ramp. Bosses scale their speed by this.
    private float enemySpeedScale() {
        return enemyBaseSpeedNow() / (ENEMY_BASE_SPEED + gameTime * ENEMY_SPEED_PER_SEC);
    }

    // Start speed of cycle 'steps'. Each cycle climbs ENEMY_SPEED_PER_SEC * ENEMY_SCALE_INTERVAL, and each step resets
    // to a fraction of the peak, so the start converges on a fixed value and the closed form is exact.
    private static float speedAtCycleStart(int steps) {
        float climb = ENEMY_SPEED_PER_SEC * ENEMY_SCALE_INTERVAL;
        float fixed = ENEMY_SPEED_RESET_FRACTION * climb / (1f - ENEMY_SPEED_RESET_FRACTION);
        return fixed + (ENEMY_BASE_SPEED - fixed) * (float) Math.pow(ENEMY_SPEED_RESET_FRACTION, steps);
    }

    // One spawn path for the regular enemy types. Per type: {radius, speed x, health x, contact damage x, reward x}.
    //   Normal: plain.  Tank: large and slow, 3x health, half speed, half contact damage, double reward.
    //   Exploder: small and round, 1.1x speed, 0.7x health, 1.5x reward (bursts into a speed zone when killed).
    //   Runner: small and fast, 1.9x speed, half health, double contact damage.
    private void spawnEnemy(int type, float speed, float health) {
        float radius, speedMul, hpMul, dmgMul, rewardMul;
        switch (type) {
            case Enemy.TYPE_TANK:     radius = 44f; speedMul = 0.5f; hpMul = 3f;   dmgMul = 0.5f; rewardMul = 2f;   break;
            case Enemy.TYPE_EXPLODER: radius = 22f; speedMul = 1.1f; hpMul = 0.7f; dmgMul = 1f;   rewardMul = 1.5f; break;
            case Enemy.TYPE_RUNNER:   radius = 18f; speedMul = 1.9f; hpMul = 0.5f; dmgMul = 2f;   rewardMul = 1f;   break;
            default:                  radius = 28f; speedMul = 1f;   hpMul = 1f;   dmgMul = 1f;   rewardMul = 1f;   break;
        }
        float m = enemyMultiplier();
        float[] pos = randomEdgePosition();
        float damage = (8f + gameTime * 0.4f) * dmgMul * m + enemyFlatBonus;
        int reward = Math.round(rewardMul * (3 + (int) (gameTime / 15)) * m + enemyFlatBonus);
        float hp = health * hpMul * m + enemyFlatBonus;
        enemies.add(new Enemy(pos[0], pos[1], radius, speed * speedMul * m, hp, hp, damage, reward, type));
    }

    private void spawnMiniBoss() {
        float m = enemyMultiplier();
        float[] pos = randomEdgePosition();

        // Stronger than normal enemies
        float health = (120f + gameTime * 8f) * m + enemyFlatBonus;
        float speed = (70f + gameTime * 3f) * m * enemySpeedScale();
        float damage = (18f + gameTime * 0.7f) * m + enemyFlatBonus;
        int reward = Math.round((25 + (int) (gameTime / 8)) * m + enemyFlatBonus);

        Enemy mini = new Enemy(pos[0], pos[1], 42f, speed, health, health, damage, reward, Enemy.TYPE_MINI_BOSS);
        mini.name = "Mini-Boss";
        enemies.add(mini);
        miniBossAlive = true;
        lastMiniBossKilled = false; // must be killed to unlock boss
    }

    // Toxic: flies in until it reaches its orbit distance, then circles the player at that distance
    private void moveToxicOrbit(Enemy e, float dx, float dy, float dist, float dt) {
        if (dist > TOXIC_ORBIT_RADIUS) {
            e.x += (dx / dist) * e.speed * dt;
            e.y += (dy / dist) * e.speed * dt;
            return;
        }
        float angle = (float) Math.atan2(e.y - playerY, e.x - playerX);
        angle += (e.speed * TOXIC_ORBIT_SPEED_MULT / TOXIC_ORBIT_RADIUS) * dt;
        e.x = playerX + (float) Math.cos(angle) * TOXIC_ORBIT_RADIUS;
        e.y = playerY + (float) Math.sin(angle) * TOXIC_ORBIT_RADIUS;
    }

    // Toxic throws a poison orb at the player. Strength grows 50% per boss level, and the boss buff applies.
    private void spawnToxicShot(Enemy e) {
        float dx = playerX - e.x;
        float dy = playerY - e.y;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        if (dist <= 0f) return;
        float dps = TOXIC_BASE_DPS * bossLevelScale(e.level) * MAIN_BOSS_BUFF;
        enemyShots.add(new EnemyShot(e.x, e.y,
                dx / dist * ENEMY_SHOT_SPEED, dy / dist * ENEMY_SHOT_SPEED, dps));
    }

    // Runs every frame for each main boss. Each variant has its own behaviour.
    private void updateBossAbility(Enemy e, float dt) {
        if (e.invulnTimer > 0f) e.invulnTimer -= dt;
        switch (e.variant) {
            case VARIANT_TOXIC:
                e.abilityTimer -= dt;
                if (e.abilityTimer <= 0f) {
                    spawnToxicShot(e);
                    e.abilityTimer = TOXIC_COOLDOWN;
                }
                break;
            case VARIANT_HEALER:
                // Stationary: heals every other enemy standing inside its aura
                e.speed = 0f;
                for (Enemy o : enemies) {
                    if (o == e || o.health >= o.maxHealth) continue;
                    float dx = o.x - e.x;
                    float dy = o.y - e.y;
                    float radius = healerAuraRadius(e);
                    if (dx * dx + dy * dy <= radius * radius) {
                        o.health = Math.min(o.maxHealth, o.health + o.maxHealth * HEALER_HEAL_PER_SEC * MAIN_BOSS_BUFF * dt);
                    }
                }
                break;
            case VARIANT_COLOSSUS: {
                // Slow at full health, faster as its health drops
                float healthFraction = Math.max(0f, e.health / e.maxHealth);
                e.speed = e.baseSpeed * (COLOSSUS_MIN_SPEED + COLOSSUS_SPEED_GAIN * (1f - healthFraction));
                // Shield regenerates continuously (no delay after a hit). Once it reaches 0 it does not come back.
                if (e.shield > 0f) {
                    e.shield = Math.min(e.maxShield, e.shield + e.maxShield * COLOSSUS_SHIELD_REGEN * dt);
                }
                break;
            }
        }
    }

    // Regular enemies are shifted in hue once per 3-minute scaling step
    private int enemyScaleStage() {
        return enemyScaleSteps;
    }

    // Base colour shifted by the current palette hue. Bosses keep their own colours.
    private int enemyPaletteColor(int base) {
        float[] hsv = new float[3];
        Color.colorToHSV(base, hsv);
        hsv[0] = (hsv[0] + enemyHueShift) % 360f;
        return Color.HSVToColor(hsv);
    }

    // Exploder zones: timer runs down, and enemies inside get the speed buff (refreshed while they stay)
    private void updateExplodeZones(float dt) {
        Iterator<float[]> it = explodeZones.iterator();
        while (it.hasNext()) {
            float[] z = it.next();
            z[2] -= dt;
            if (z[2] <= 0f) {
                it.remove();
                continue;
            }
            for (Enemy e : enemies) {
                float dx = e.x - z[0];
                float dy = e.y - z[1];
                if (dx * dx + dy * dy <= EXPLODE_ZONE_RADIUS * EXPLODE_ZONE_RADIUS) {
                    e.buffTimer = EXPLODE_BUFF_TIME;
                }
            }
        }
        for (Enemy e : enemies) {
            if (e.buffTimer > 0f) e.buffTimer -= dt;
        }
    }

    // An exploder dies: it leaves a zone that lasts EXPLODE_ZONE_TIME seconds
    private void spawnExplodeZone(Enemy e) {
        explodeZones.add(new float[]{e.x, e.y, EXPLODE_ZONE_TIME});
    }

    // True while an enemy cannot take damage (the Toxic boss before its 3-second window ends)
    private boolean invulnerable(Enemy e) {
        return e.invulnTimer > 0f;
    }

    // Healer aura: the base radius, scaled up with the boss number (its level)
    private float healerAuraRadius(Enemy e) {
        return HEALER_BASE_AURA * (1f + HEALER_AURA_GROWTH * (e.level - 1));
    }

    // A random spot on the map, kept away from the player and the screen edges
    private float[] randomMapPosition() {
        float margin = 90f;
        for (int i = 0; i < 30; i++) {
            float x = worldLeft() + margin + random.nextFloat() * (worldRight() - worldLeft() - 2 * margin);
            float y = worldTop() + margin + random.nextFloat() * (worldBottom() - worldTop() - 2 * margin);
            float dx = x - homeX();
            float dy = y - homeY();
            if (dx * dx + dy * dy >= HEALER_SPAWN_CLEARANCE * HEALER_SPAWN_CLEARANCE) {
                return new float[]{x, y};
            }
        }
        return randomEdgePosition();
    }

    // Boss spawn event: when a main boss spawns, every regular enemy on the stage (Normal, Tank, Runner)
    // is cleared, with no rewards and no kills. Mini-Bosses are not cleared. Each regular enemy
    // cleared adds BOSS_CLEAR_BONUS to the main boss base health and damage for the rest of the run.
    private void clearEnemiesForBoss() {
        int cleared = 0;
        Iterator<Enemy> it = enemies.iterator();
        while (it.hasNext()) {
            Enemy e = it.next();
            if (e.type == Enemy.TYPE_MINI_BOSS || e.type == Enemy.TYPE_BOSS) continue;
            it.remove();
            cleared++;
        }
        bossBaseBonus += cleared * BOSS_CLEAR_BONUS;
        if (cleared > 0) showBanner(cleared + " enemies cleared - Main Bosses grow stronger");
    }

    private void spawnBoss() {
        float m = enemyMultiplier();
        clearEnemiesForBoss();              // the spawn event runs first, so the new boss is not cleared
        mainBossSpawnCount++;               // counts up the boss number each round
        int level = mainBossSpawnCount;
        int variant = (level - 1) % 3;      // Toxic, Healer, Colossus, Toxic, ...

        float levelScale = bossLevelScale(level);
        float health = (BOSS_BASE_HEALTH + gameTime * 15f) * m * MAIN_BOSS_BUFF * levelScale;
        float speed = (55f + gameTime * 2.2f) * m * enemySpeedScale();
        float damage = (BOSS_BASE_DAMAGE + gameTime * 1.1f) * m * MAIN_BOSS_BUFF * levelScale + enemyFlatBonus + bossBaseBonus;
        int reward = Math.round((80 + (int) (gameTime / 5)) * m + enemyFlatBonus);
        float radius = 58f;
        float[] pos = randomEdgePosition();

        if (variant == VARIANT_COLOSSUS) {
            // Giant with massive health. Its shield pool takes hits before its health does.
            radius = COLOSSUS_RADIUS;
            health *= COLOSSUS_HEALTH_MULT;
        } else {
            // Toxic and Healer are dropped somewhere on the map, not at the edge
            pos = randomMapPosition();
        }

        if (variant == VARIANT_HEALER) health *= HEALER_HEALTH_MULT;
        health += enemyFlatBonus + bossBaseBonus;   // flat, so it is added after the Colossus health multiplier
        Enemy boss = new Enemy(pos[0], pos[1], radius, speed, health, health, damage, reward, Enemy.TYPE_BOSS);
        boss.name = VARIANT_NAMES[variant] + " Boss";
        boss.level = level;
        boss.variant = variant;
        if (variant == VARIANT_COLOSSUS) {
            boss.shield = health * COLOSSUS_SHIELD_FRACTION;
            boss.maxShield = boss.shield;
        }
        if (variant == VARIANT_TOXIC) {
            boss.abilityTimer = 4f;         // first poison cloud after a few seconds
            boss.invulnTimer = TOXIC_INVULN_TIME;   // cannot take damage for the first 3 seconds
        }
        enemies.add(boss);
        bossAlive = true;
        lastMiniBossKilled = false; // reset for next cycle
    }

    // Enemy strength/speed/reward multiplier: x1.0 plus 0.5 per main boss killed this round
    private float enemyMultiplier() {
        return 1f + ENEMY_MULT_PER_BOSS * roundBossKills;
    }

    // Main boss strength by boss number: x1.0 for the first, then +50% for each one after it
    private float bossLevelScale(int level) {
        return 1f + BOSS_LEVEL_GROWTH * (level - 1);
    }

    // Name of the main boss on the field, e.g. "Healer Boss". Mini-bosses keep "Mini-Boss".
    private String aliveMainBossName() {
        for (Enemy e : enemies) {
            if (e.type == Enemy.TYPE_BOSS) return e.name;
        }
        return "Main Boss";
    }

    // HUD line predicting the next boss event, e.g. "Next: Healer Boss in 12s".
    // The next main boss uses the variant that comes after the last one spawned.
    private String nextSpawnLabel() {
        boolean slotIsMain = nextBossTime <= nextMiniBossTime;
        float due = slotIsMain ? nextBossTime : nextMiniBossTime;
        boolean willBeMain = slotIsMain && lastMiniBossKilled && !bossAlive;
        int secondsLeft = Math.max(0, (int) Math.ceil(due - gameTime));
        String what = willBeMain ? VARIANT_NAMES[mainBossSpawnCount % 3] + " Boss" : "Mini-Boss";
        return "Next: " + what + " in " + secondsLeft + "s";
    }

    private float[] randomEdgePosition() {
        int side = random.nextInt(4);
        float x, y;
        // Spawn just outside the visible area, so enemies never pop in on screen
        if (side == 0) {
            x = worldLeft() + random.nextFloat() * (worldRight() - worldLeft());
            y = worldTop() - 50f;
        } else if (side == 1) {
            x = worldLeft() + random.nextFloat() * (worldRight() - worldLeft());
            y = worldBottom() + 50f;
        } else if (side == 2) {
            x = worldLeft() - 50f;
            y = worldTop() + random.nextFloat() * (worldBottom() - worldTop());
        } else {
            x = worldRight() + 50f;
            y = worldTop() + random.nextFloat() * (worldBottom() - worldTop());
        }
        return new float[]{x, y};
    }

    public void drawGame(Canvas canvas) {
        drawScene(canvas);
        if (tutorialActive) drawTutorialOverlay(canvas);
    }

    private void drawScene(Canvas canvas) {
        canvas.drawColor(bgColorInt);

        if (showMenu) {
            if (showSettings) {
                settings.drawSettings(canvas);
            } else if (showStats) {
                drawStats(canvas);
            } else if (showCharacter) {
                drawCharacter(canvas);
            } else if (showCosmetics) {
                drawCosmetics(canvas);
            } else {
                drawMenu(canvas);
            }
            if (updatePromptVisible()) drawUpdatePrompt(canvas);
            return;
        }

        if (showUpgradeScreen) {
            drawDeathShop(canvas);
            drawBanner(canvas);
            return;
        }

        // The world (player, enemies, shots) is zoomed around the player; the HUD below is not
        canvas.save();
        canvas.scale(worldZoom, worldZoom, homeX(), homeY());

        // Player: shakes briefly after a dodge
        float shakeX = 0f;
        float shakeY = 0f;
        if (dodgeShakeTimer > 0f) {
            float k = dodgeShakeTimer / DODGE_SHAKE_TIME;
            shakeX = (float) Math.sin(dodgeShakeTimer * 70f) * 6f * k;
            shakeY = (float) Math.cos(dodgeShakeTimer * 55f) * 4f * k;
        }
        float drawX = playerX + shakeX;
        float drawY = playerY + shakeY;
        drawPlayerBody(canvas, drawX, drawY, playerRadius);
        if (currentShield > 0) {
            canvas.drawCircle(drawX, drawY, playerRadius + 12f, shieldPaint);
        }
        drawAimTriangle(canvas);

        // Healer auras: drawn under the enemies so the enemies inside stay easy to see
        for (Enemy e : enemies) {
            if (e.type == Enemy.TYPE_BOSS && e.variant == VARIANT_HEALER) {
                canvas.drawCircle(e.x, e.y, healerAuraRadius(e), healAuraPaint);
            }
        }

        // Toxic cloud: a warning ring while it is thrown, then a filled cloud around the player
        if (poisonLeft > 0f) canvas.drawCircle(playerX, playerY, TOXIC_RADIUS, poisonPaint);

        // Enemies
        for (Enemy e : enemies) {
            Paint paint;
            if (e.type == Enemy.TYPE_BOSS) {
                paint = e.variant == VARIANT_TOXIC ? toxicBossPaint
                        : e.variant == VARIANT_HEALER ? healerBossPaint
                        : e.variant == VARIANT_COLOSSUS ? colossusBossPaint : bossPaint;
            } else if (e.type == Enemy.TYPE_MINI_BOSS) {
                paint = miniBossPaint;
            } else if (e.type == Enemy.TYPE_TANK) {
                paint = tankPaint;
            } else if (e.type == Enemy.TYPE_RUNNER) {
                paint = runnerPaint;
            } else {
                paint = enemyPaint;
            }
            // Regular enemies follow the scaling palette; bosses keep their own colours
            if (e.type != Enemy.TYPE_BOSS) paint.setColor(enemyPaletteColor(ENEMY_BASE_COLORS[e.type]));
            drawEnemyBody(canvas, e, paint);
            if (e.type == Enemy.TYPE_BOSS && invulnerable(e)) {
                canvas.drawCircle(e.x, e.y, e.radius + 8f, invulnPaint);   // Toxic: cannot take damage yet
            }
            if (e.type == Enemy.TYPE_BOSS && e.shield > 0f) {
                canvas.drawCircle(e.x, e.y, e.radius + 10f, shieldRingPaint);   // Colossus shield is up
            }

            // Health bar
            float barWidth = e.radius * 2.2f;
            float barY = e.y - e.radius - 14;
            canvas.drawRect(e.x - barWidth / 2, barY, e.x - barWidth / 2 + barWidth, barY + 7, barBgPaint);
            canvas.drawRect(e.x - barWidth / 2, barY,
                    e.x - barWidth / 2 + barWidth * (e.health / e.maxHealth),
                    barY + 7, barFgPaint);

            // Boss name above the health bar
            if (!e.name.isEmpty()) {
                smallText.setColor(Color.WHITE);
                canvas.drawText(e.name, e.x - smallText.measureText(e.name) / 2f, barY - 10f, smallText);
            }
        }

        // Exploder zones: a short-lived patch that speeds up enemies inside it
        for (float[] z : explodeZones) {
            float fade = Math.max(0f, z[2] / EXPLODE_ZONE_TIME);
            explodePaint.setAlpha((int) (90 * fade));
            canvas.drawCircle(z[0], z[1], EXPLODE_ZONE_RADIUS, explodePaint);
            invulnPaint.setColor(0xFFFFAB40);
            invulnPaint.setAlpha((int) (200 * fade));
            canvas.drawCircle(z[0], z[1], EXPLODE_ZONE_RADIUS, invulnPaint);
            invulnPaint.setColor(0xFFFFFFFF);
            invulnPaint.setAlpha(160);
        }

        // Consumables on the field
        drawPlacedItems(canvas);

        // Projectiles
        for (Projectile p : projectiles) {
            canvas.drawCircle(p.x, p.y, PROJECTILE_RADIUS, projectilePaint);
        }
        // Toxic poison orbs
        for (EnemyShot s : enemyShots) {
            canvas.drawCircle(s.x, s.y, ENEMY_SHOT_RADIUS, toxicBossPaint);
        }

        canvas.restore();

        // UI: one compact strip across the top, so the map underneath stays visible
        drawHud(canvas);
        drawRunDrops(canvas);

        // In-round MENU button and STAT button (shows how many Stat Codes are held)
        drawHudButton(canvas, hudMenuRect(), "MENU");
        // AUTO STAT on: the button turns amber (the same face as an action button); off: normal grey
        drawButtonFace(canvas, hudStatRect(), "STAT " + statCodes, statAutoSelect, hudButtonScale());
        drawHudButton(canvas, hudShopRect(), "SHOP");
        drawBagButton(canvas);

        // FIRE button: highlighted while held
        float[] fire = fireButtonRect();
        canvas.drawRoundRect(fire[0], fire[1], fire[2], fire[3], 22f, 22f,
                firePressed ? firePressedPaint : accentPaint);
        // Amber when idle (dark text), red while held (white text)
        Paint fireText = firePressed ? textPaint : darkTextPaint;
        fireText.setTextSize(48f * hudButtonScale());
        String fireLabel = autoFire ? "AUTO" : "FIRE";
        canvas.drawText(fireLabel, (fire[0] + fire[2] - fireText.measureText(fireLabel)) / 2f,
                (fire[1] + fire[3]) / 2f + fireText.getTextSize() / 3f, fireText);
        fireText.setTextSize((firePressed ? 42f : 48f) * hudButtonScale());

        // Crit X marks and the dodge word sit over the world, under the menus and shop overlays
        drawCritMarks(canvas);
        drawDamageMarks(canvas);
        if (dodgeTextTimer > 0f) {
            smallText.setTextSize(26f);
            smallText.setColor(COLOR_TEXT);
            smallText.setAlpha((int) (255 * Math.max(0f, dodgeTextTimer / DODGE_TEXT_TIME)));
            String word = "DODGE";
            canvas.drawText(word, homeX() - smallText.measureText(word) / 2f, homeY() - playerRadius - 26f, smallText);
            smallText.setAlpha(255);
        }

        if (inventoryOpen) drawInventory(canvas);
        drawItemGhost(canvas);

        if (statMenuOpen) {
            drawStatMenu(canvas);
        } else if (shopOpen) {
            drawConsumableShop(canvas);
        } else if (paused) {
            drawPauseOverlay(canvas);
        }

        // Last, so the banner shows above the darkened shop and stat overlays
        drawBanner(canvas);
    }

    // Stat menu: 3 random stats to spend a Stat Code on, plus CLOSE
    private void drawStatMenu(Canvas canvas) {
        canvas.drawRect(0, 0, getWidth(), getHeight(), dimPaint);
        float[] p = statMenuPanelRect();
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopPanelPaint);
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopBorderPaint);

        drawCenteredText(canvas, "STAT UPGRADE", p[1] + 80f, titlePaint(56f));
        smallText.setTextSize(34f);
        drawCenteredText(canvas, "Stat Codes: " + statCodes + "   Cost: " + STAT_CODE_COST, p[1] + 130f, smallText);

        for (int i = 0; i < STAT_OFFER_COUNT; i++) {
            float[] r = statOfferRect(i);
            int stat = statOffers[i];
            boolean pressed = pressedAt(r);
            canvas.drawRoundRect(r[0], r[1], r[2], r[3], 16f, 16f, pressed ? buttonPressedPaint : buttonPaint);

            textPaint.setTextSize(40f);
            canvas.drawText(RUN_STAT_NAMES[stat].toUpperCase(Locale.US), r[0] + 30f, r[1] + 52f, textPaint);
            textPaint.setTextSize(42f);

            smallText.setTextSize(28f);
            canvas.drawText("Now " + runStatEffect(stat, runStatStacks[stat]) + "   ->   "
                    + runStatEffect(stat, runStatStacks[stat] + 1), r[0] + 30f, r[1] + 92f, smallText);
        }

        drawButton(canvas, statCloseRect(), "CLOSE");
    }

    // White triangle just outside the character, pointing the way it is aiming
    private void drawAimTriangle(Canvas canvas) {
        float perpX = -aimDirY;
        float perpY = aimDirX;
        float baseDist = playerRadius + 18f;
        float tipDist = playerRadius + 46f;
        float baseX = playerX + aimDirX * baseDist;
        float baseY = playerY + aimDirY * baseDist;

        Path triangle = new Path();
        triangle.moveTo(playerX + aimDirX * tipDist, playerY + aimDirY * tipDist);
        triangle.lineTo(baseX + perpX * 14f, baseY + perpY * 14f);
        triangle.lineTo(baseX - perpX * 14f, baseY - perpY * 14f);
        triangle.close();
        canvas.drawPath(triangle, aimPaint);
    }

    // Draws text, shrinking it if needed so it fits in maxWidth (prevents overlapping columns)
    private void drawFitted(Canvas canvas, String text, float x, float y, float maxWidth, Paint paint) {
        float original = paint.getTextSize();
        float size = original;
        while (size > 16f && paint.measureText(text) > maxWidth) {
            size -= 1f;
            paint.setTextSize(size);
        }
        canvas.drawText(text, x, y, paint);
        paint.setTextSize(original);
    }

    void drawCenteredText(Canvas canvas, String text, float y, Paint paint) {
        canvas.drawText(text, (getWidth() - paint.measureText(text)) / 2f, y, paint);
    }

    // One shared paint: every caller uses the result immediately, so it is reconfigured per call instead of reallocated each frame
    private final Paint titlePaintShared = new Paint(Paint.ANTI_ALIAS_FLAG);
    Paint titlePaint(float size) {
        titlePaintShared.setColor(COLOR_ACCENT);
        titlePaintShared.setTextSize(size);
        titlePaintShared.setTypeface(Typeface.DEFAULT_BOLD);
        return titlePaintShared;
    }

    private void drawMenu(Canvas canvas) {
        drawCenteredText(canvas, "CODE BITS", getHeight() * 0.30f, titlePaint(96f));

        smallText.setTextSize(30f);
        drawCenteredText(canvas, "Survive. Auto-attack. Upgrade.", getHeight() * 0.30f + 60f, smallText);

        drawPrimaryButton(canvas, startButtonRect(), runInProgress() ? "CONTINUE RUN" : "START GAME");
        drawButton(canvas, settingsButtonRect(), "SETTINGS");
        drawButton(canvas, statsButtonRect(), "STATS");
        drawButton(canvas, characterButtonRect(), "CHARACTER");
        drawButton(canvas, cosmeticsButtonRect(), "COSMETICS");
    }

    // True while a finger is on this rectangle and it isn't dragging a list (used for press feedback)
    private boolean pressedAt(float[] r) {
        return touchDown && !listMoved && inside(r, touchX, touchY);
    }

    private boolean pressedAt(float left, float top, float right, float bottom) {
        return touchDown && !listMoved && touchX >= left && touchX <= right && touchY >= top && touchY <= bottom;
    }

    // Standard button: blue face, white text. Shrinks slightly while touched.
    void drawButton(Canvas canvas, float[] r, String label) {
        drawButtonFace(canvas, r, label, false, 1f);
    }

    // HUD buttons (MENU, STAT, SHOP): label scales with the HUD button size
    private void drawHudButton(Canvas canvas, float[] r, String label) {
        drawButtonFace(canvas, r, label, false, hudButtonScale());
    }

    // Main action button: amber face, dark text
    void drawPrimaryButton(Canvas canvas, float[] r, String label) {
        drawButtonFace(canvas, r, label, true, 1f);
    }

    private void drawButtonFace(Canvas canvas, float[] r, String label, boolean primary, float textScale) {
        boolean pressed = pressedAt(r);
        float inset = pressed ? 5f : 0f;
        Paint face = primary ? (pressed ? accentPressedPaint : accentPaint)
                             : (pressed ? buttonPressedPaint : buttonPaint);
        canvas.drawRoundRect(r[0] + inset, r[1] + inset, r[2] - inset, r[3] - inset, 22f, 22f, face);

        Paint text = primary ? darkTextPaint : textPaint;
        text.setTextSize(48f * textScale);
        float textY = (r[1] + r[3]) / 2f + text.getTextSize() / 3f;
        // Centre on the button itself (the HUD MENU button is not screen-centred)
        float textX = (r[0] + r[2] - text.measureText(label)) / 2f;
        canvas.drawText(label, textX, textY, text);
        text.setTextSize(42f);
    }

    // ===== Cosmetics: the player's shape and colour. The shop is bought once, then each shape and colour. =====

    private static String formatNumber(double value) {
        return String.format(Locale.US, "%,d", Math.round(value));
    }

    // Paints the player (and the cosmetic icons) in the chosen colour
    private void applyPlayerColor() {
        int color = Color.parseColor(PLAYER_COLOR_HEX[colorChoice]);
        playerPaint.setColor(color);
        playerStrokePaint.setColor(color);
    }


    // The player's body in the chosen shape and colour. Non-circle shapes turn to face the aim when that setting is on.
    private void drawPlayerBody(Canvas canvas, float x, float y, float r) {
        boolean spin = rotateCosmeticsWithAim && shapeChoice != PLAYER_SHAPE_CIRCLE;
        // The outline is drawn at the origin and moved into place, so it can be cached. Rotation happens about the same centre.
        canvas.save();
        canvas.translate(x, y);
        if (spin) {
            // Shapes point their top along -90 degrees, so 90 is added to turn that top toward the aim
            canvas.rotate((float) Math.toDegrees(aimAngle) + 90f);
        }
        Path body = shapeOutline(shapeChoice, r);
        if (shapeChoice == PLAYER_SHAPE_SPIRAL) {
            playerStrokePaint.setStyle(Paint.Style.STROKE);
            playerStrokePaint.setStrokeWidth(r * SPIRAL_LINE);
            playerStrokePaint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawPath(body, playerStrokePaint);
        } else {
            canvas.drawPath(body, playerPaint);
            if (colorChoice == PLAYER_COLOR_BLACK) {
                playerOutlinePaint.setStyle(Paint.Style.STROKE);
                playerOutlinePaint.setStrokeWidth(4f);
                playerOutlinePaint.setColor(Color.parseColor("#B0BEC5"));
                canvas.drawPath(body, playerOutlinePaint);
            }
        }
        canvas.restore();
    }

    // An enemy's body in its type's shape. Circles keep the original drawing path.
    private void drawEnemyBody(Canvas canvas, Enemy e, Paint paint) {
        int shape = enemyShapeChoice[e.type];
        if (shape == PLAYER_SHAPE_CIRCLE) {
            canvas.drawCircle(e.x, e.y, e.radius, paint);
        } else if (shape == PLAYER_SHAPE_SPIRAL) {
            enemyStrokePaint.setStyle(Paint.Style.STROKE);
            enemyStrokePaint.setStrokeWidth(e.radius * SPIRAL_LINE);
            enemyStrokePaint.setStrokeCap(Paint.Cap.ROUND);
            enemyStrokePaint.setColor(paint.getColor());
            canvas.save();
            canvas.translate(e.x, e.y);
            canvas.drawPath(shapeOutline(shape, e.radius), enemyStrokePaint);
            canvas.restore();
        } else {
            canvas.save();
            canvas.translate(e.x, e.y);
            canvas.drawPath(shapeOutline(shape, e.radius), paint);
            canvas.restore();
        }
    }

    // Outlines are built once per shape and radius at the origin. Radii vary a little (boss sizes), so the cache is bounded.
    private final Map<Long, Path> shapeCache = new HashMap<>();
    private Path shapeOutline(int shape, float r) {
        long key = ((long) shape << 32) | (Float.floatToIntBits(r) & 0xFFFFFFFFL);
        Path p = shapeCache.get(key);
        if (p == null) {
            if (shapeCache.size() > 64) shapeCache.clear();
            p = shapePath(shape, 0f, 0f, r);
            shapeCache.put(key, p);
        }
        return p;
    }

    private void applyBackgroundColor() {
        bgColorInt = Color.parseColor(BG_HEX[bgChoice]);
    }

    private void applyCosmeticColors() {
        applyPlayerColor();
        applyBackgroundColor();
    }

    // A shape icon in the given colour. Unowned items are drawn faded.
    private void drawShapeIcon(Canvas canvas, int shape, float x, float y, float r, int colorIndex, boolean owned) {
        drawShapeIconInColor(canvas, shape, x, y, r, Color.parseColor(PLAYER_COLOR_HEX[colorIndex]), owned,
                colorIndex == PLAYER_COLOR_BLACK);
    }

    // The same icon in any colour. 'outline' adds a light edge, for dark colours.
    private void drawShapeIconInColor(Canvas canvas, int shape, float x, float y, float r, int color,
                                      boolean owned, boolean outline) {
        drawShapeIconAlpha(canvas, shape, x, y, r, color, owned ? 255 : 90, outline);
    }

    // The same icon at a given alpha (used by the fading damage dot)
    private void drawShapeIconAlpha(Canvas canvas, int shape, float x, float y, float r, int color,
                                    int alpha, boolean outline) {
        boolean spiral = shape == PLAYER_SHAPE_SPIRAL;
        if (spiral) {
            tileIconPaint.setStyle(Paint.Style.STROKE);
            tileIconPaint.setStrokeWidth(r * SPIRAL_LINE);
            tileIconPaint.setStrokeCap(Paint.Cap.ROUND);
        } else {
            tileIconPaint.setStyle(Paint.Style.FILL);
        }
        tileIconPaint.setColor(color);
        tileIconPaint.setAlpha(alpha);
        Path body = shapePath(shape, x, y, r);
        canvas.drawPath(body, tileIconPaint);
        if (outline && !spiral) {
            playerOutlinePaint.setStyle(Paint.Style.STROKE);
            playerOutlinePaint.setStrokeWidth(4f);
            playerOutlinePaint.setColor(Color.parseColor("#B0BEC5"));
            playerOutlinePaint.setAlpha(alpha);
            canvas.drawPath(body, playerOutlinePaint);
        }
    }

    private boolean shapeOwnedAt(int i) { return (shapeOwned & (1 << i)) != 0; }
    private boolean colorOwnedAt(int i) { return (colorOwned & (1 << i)) != 0; }

    // Tapping an owned shape or colour equips it. Tapping an unowned one buys it, if the shop is unlocked and
    // the balance covers it. Buying does not equip, so each purchase is a separate tap.
    private boolean cosmeticOwned(int category, int index, int enemyType) {
        switch (category) {
            case CAT_PLAYER_SHAPE: return shapeOwnedAt(index);
            case CAT_PLAYER_COLOR: return colorOwnedAt(index);
            case CAT_BG: return (bgOwned & (1 << index)) != 0;
            case CAT_DOT_SHAPE: return (dotShapeOwned & (1 << index)) != 0;
            case CAT_DOT_COLOR: return (dotColorOwned & (1 << index)) != 0;
            default: return (enemyShapeOwned[enemyType] & (1 << index)) != 0;
        }
    }

    private boolean cosmeticEquipped(int category, int index, int enemyType) {
        switch (category) {
            case CAT_PLAYER_SHAPE: return shapeChoice == index;
            case CAT_PLAYER_COLOR: return colorChoice == index;
            case CAT_BG: return bgChoice == index;
            case CAT_DOT_SHAPE: return dotShapeChoice == index;
            case CAT_DOT_COLOR: return dotColorChoice == index;
            default: return enemyShapeChoice[enemyType] == index;
        }
    }

    private String cosmeticName(int category, int index) {
        switch (category) {
            case CAT_PLAYER_SHAPE:
            case CAT_ENEMY_SHAPE:
            case CAT_DOT_SHAPE: return PLAYER_SHAPE_NAMES[index];
            case CAT_PLAYER_COLOR:
            case CAT_DOT_COLOR: return PLAYER_COLOR_NAMES[index];
            default: return BG_NAMES[index];
        }
    }

    // Tapping an owned item equips it. Tapping an unowned one buys it, if the shop is unlocked and the balance
    // covers it. Buying does not equip, so each purchase is a separate tap.
    private void tapCosmetic(int category, int index, int enemyType) {
        String name = cosmeticName(category, index);
        if (cosmeticOwned(category, index, enemyType)) {
            switch (category) {
                case CAT_PLAYER_SHAPE: shapeChoice = index; break;
                case CAT_PLAYER_COLOR: colorChoice = index; break;
                case CAT_BG: bgChoice = index; break;
                case CAT_DOT_SHAPE: dotShapeChoice = index; break;
                case CAT_DOT_COLOR: dotColorChoice = index; break;
                default: enemyShapeChoice[enemyType] = index; break;
            }
            applyCosmeticColors();
            buttonClickVibe();
            showBanner(name + " equipped");
        } else if (!cosmeticsUnlocked) {
            showBanner("Unlock the cosmetics shop first");
            return;
        } else if (codeBits < COSMETIC_COST) {
            showBanner("Need " + formatNumber(COSMETIC_COST) + " Code Bits");
            return;
        } else {
            codeBits -= COSMETIC_COST;
            switch (category) {
                case CAT_PLAYER_SHAPE: shapeOwned |= 1 << index; break;
                case CAT_PLAYER_COLOR: colorOwned |= 1 << index; break;
                case CAT_BG: bgOwned |= 1 << index; break;
                case CAT_DOT_SHAPE: dotShapeOwned |= 1 << index; break;
                case CAT_DOT_COLOR: dotColorOwned |= 1 << index; break;
                default: enemyShapeOwned[enemyType] |= 1 << index; break;
            }
            buttonClickVibe();
            showBanner(name + " bought. Tap it to equip");
        }
        saveUpgrades();
    }

    private void tapCosmeticsUnlock() {
        if (cosmeticsUnlocked) return;
        if (codeBits < COSMETICS_UNLOCK_COST) {
            showBanner("Need " + formatNumber(COSMETICS_UNLOCK_COST) + " Code Bits");
            return;
        }
        codeBits -= COSMETICS_UNLOCK_COST;
        cosmeticsUnlocked = true;
        buttonClickVibe();
        showBanner("Cosmetics shop unlocked");
        saveUpgrades();
    }

    private float[] cosmeticsUnlockRect() {
        float[] p = shopPanelRect();
        return new float[]{p[0] + 30f, p[1] + 200f, p[2] - 30f, p[1] + 320f};
    }

    // The three tabs across the top of the cosmetics screen
    private float[] cosmeticsTabRect(int t) {
        float[] p = shopPanelRect();
        float gap = 12f;
        float w = (p[2] - p[0] - 60f - (PAGE_COUNT - 1) * gap) / PAGE_COUNT;
        float left = p[0] + 30f + t * (w + gap);
        return new float[]{left, p[1] + 165f, left + w, p[1] + 235f};
    }

    // Tile i of a row of 'count' tiles, from 'top' down 'h' pixels
    private float[] cosmeticGridRect(int i, int count, float top, float h) {
        float[] p = shopPanelRect();
        float gap = 12f;
        float w = (p[2] - p[0] - 60f - (count - 1) * gap) / count;
        float left = p[0] + 30f + i * (w + gap);
        return new float[]{left, top, left + w, top + h};
    }

    private float[] cosmeticsBackRect() { return characterBackRect(); }

    private void handleCosmeticsClick(float x, float y) {
        if (inside(cosmeticsBackRect(), x, y)) {
            showCosmetics = false;
            return;
        }
        if (!cosmeticsUnlocked) {
            if (inside(cosmeticsUnlockRect(), x, y)) tapCosmeticsUnlock();
            return;
        }
        for (int t = 0; t < PAGE_COUNT; t++) {
            if (inside(cosmeticsTabRect(t), x, y)) {
                cosmeticsPage = t;
                return;
            }
        }
        float top = shopPanelRect()[1];
        if (cosmeticsPage == PAGE_PLAYER) {
            for (int i = 0; i < PLAYER_SHAPE_COUNT; i++) {
                if (inside(cosmeticGridRect(i, PLAYER_SHAPE_COUNT, top + 300f, 170f), x, y)) {
                    tapCosmetic(CAT_PLAYER_SHAPE, i, 0);
                    return;
                }
            }
            for (int i = 0; i < PLAYER_COLOR_COUNT; i++) {
                if (inside(cosmeticGridRect(i, PLAYER_COLOR_COUNT, top + 525f, 170f), x, y)) {
                    tapCosmetic(CAT_PLAYER_COLOR, i, 0);
                    return;
                }
            }
        } else if (cosmeticsPage == PAGE_BG) {
            for (int i = 0; i < BG_COUNT; i++) {
                if (inside(cosmeticGridRect(i, BG_COUNT, top + 300f, 170f), x, y)) {
                    tapCosmetic(CAT_BG, i, 0);
                    return;
                }
            }
        } else if (cosmeticsPage == PAGE_ENEMIES) {
            for (int t = 0; t < ENEMY_TYPE_COUNT; t++) {
                if (inside(cosmeticGridRect(t, ENEMY_TYPE_COUNT, top + 300f, 150f), x, y)) {
                    cosmeticsEnemyType = t;
                    return;
                }
            }
            for (int i = 0; i < PLAYER_SHAPE_COUNT; i++) {
                if (inside(cosmeticGridRect(i, PLAYER_SHAPE_COUNT, top + 505f, 170f), x, y)) {
                    tapCosmetic(CAT_ENEMY_SHAPE, i, cosmeticsEnemyType);
                    return;
                }
            }
        } else {
            // DOTS page: same layout as the PLAYER page
            for (int i = 0; i < PLAYER_SHAPE_COUNT; i++) {
                if (inside(cosmeticGridRect(i, PLAYER_SHAPE_COUNT, top + 300f, 170f), x, y)) {
                    tapCosmetic(CAT_DOT_SHAPE, i, 0);
                    return;
                }
            }
            for (int i = 0; i < PLAYER_COLOR_COUNT; i++) {
                if (inside(cosmeticGridRect(i, PLAYER_COLOR_COUNT, top + 525f, 170f), x, y)) {
                    tapCosmetic(CAT_DOT_COLOR, i, 0);
                    return;
                }
            }
        }
    }

    private void drawCosmetics(Canvas canvas) {
        drawShopBorder(canvas);
        float top = shopPanelRect()[1];
        drawCenteredText(canvas, "COSMETICS", top + 70f, titlePaint(72f));
        textPaint.setTextSize(34f);
        drawCenteredText(canvas, "Code Bits: " + codeBits, top + 115f, textPaint);
        textPaint.setTextSize(42f);

        if (!cosmeticsUnlocked) {
            drawPrimaryButton(canvas, cosmeticsUnlockRect(), "UNLOCK " + formatNumber(COSMETICS_UNLOCK_COST));
            smallText.setTextSize(28f);
            drawCenteredText(canvas, "Unlocks the shop for shapes and colours", top + 360f, smallText);
        } else {
            for (int t = 0; t < PAGE_COUNT; t++) {
                if (t == cosmeticsPage) drawPrimaryButton(canvas, cosmeticsTabRect(t), PAGE_NAMES[t]);
                else drawButton(canvas, cosmeticsTabRect(t), PAGE_NAMES[t]);
            }
            smallText.setTextSize(30f);
            if (cosmeticsPage == PAGE_PLAYER) {
                drawCenteredText(canvas, "SHAPE", top + 285f, smallText);
                for (int i = 0; i < PLAYER_SHAPE_COUNT; i++) {
                    drawCosmeticTile(canvas, cosmeticGridRect(i, PLAYER_SHAPE_COUNT, top + 300f, 170f),
                            PLAYER_SHAPE_NAMES[i], CAT_PLAYER_SHAPE, i, 0, ICON_SHAPE);
                }
                drawCenteredText(canvas, "COLOR", top + 510f, smallText);
                for (int i = 0; i < PLAYER_COLOR_COUNT; i++) {
                    drawCosmeticTile(canvas, cosmeticGridRect(i, PLAYER_COLOR_COUNT, top + 525f, 170f),
                            PLAYER_COLOR_NAMES[i], CAT_PLAYER_COLOR, i, 0, ICON_COLOR);
                }
            } else if (cosmeticsPage == PAGE_BG) {
                drawCenteredText(canvas, "BACKGROUND", top + 285f, smallText);
                for (int i = 0; i < BG_COUNT; i++) {
                    drawCosmeticTile(canvas, cosmeticGridRect(i, BG_COUNT, top + 300f, 170f),
                            BG_NAMES[i], CAT_BG, i, 0, ICON_BG);
                }
            } else if (cosmeticsPage == PAGE_DOTS) {
                drawCenteredText(canvas, "DOT SHAPE", top + 285f, smallText);
                for (int i = 0; i < PLAYER_SHAPE_COUNT; i++) {
                    drawCosmeticTile(canvas, cosmeticGridRect(i, PLAYER_SHAPE_COUNT, top + 300f, 170f),
                            PLAYER_SHAPE_NAMES[i], CAT_DOT_SHAPE, i, 0, ICON_DOT_SHAPE);
                }
                drawCenteredText(canvas, "DOT COLOUR", top + 510f, smallText);
                for (int i = 0; i < PLAYER_COLOR_COUNT; i++) {
                    drawCosmeticTile(canvas, cosmeticGridRect(i, PLAYER_COLOR_COUNT, top + 525f, 170f),
                            PLAYER_COLOR_NAMES[i], CAT_DOT_COLOR, i, 0, ICON_DOT_COLOR);
                }
                // Only used when the damage indicator is set to DOT in settings
                smallText.setTextSize(24f);
                drawCenteredText(canvas, "Shown when damage indicator is DOT", top + 730f, smallText);
            } else {
                drawCenteredText(canvas, "ENEMY TYPE", top + 285f, smallText);
                for (int t = 0; t < ENEMY_TYPE_COUNT; t++) {
                    float[] r = cosmeticGridRect(t, ENEMY_TYPE_COUNT, top + 300f, 150f);
                    boolean selected = t == cosmeticsEnemyType;
                    drawTileFace(canvas, r, ENEMY_TYPE_NAMES[t], PLAYER_SHAPE_NAMES[enemyShapeChoice[t]],
                            selected, true, ICON_ENEMY, t, t);
                }
                drawCenteredText(canvas, ENEMY_TYPE_NAMES[cosmeticsEnemyType] + " SHAPE", top + 480f, smallText);
                for (int i = 0; i < PLAYER_SHAPE_COUNT; i++) {
                    drawCosmeticTile(canvas, cosmeticGridRect(i, PLAYER_SHAPE_COUNT, top + 505f, 170f),
                            PLAYER_SHAPE_NAMES[i], CAT_ENEMY_SHAPE, i, cosmeticsEnemyType, ICON_SHAPE);
                }
            }
        }
        drawButton(canvas, cosmeticsBackRect(), "BACK");
    }

    // One tile: an icon, its name, and its status (EQUIPPED, OWNED or the price)
    private void drawCosmeticTile(Canvas canvas, float[] r, String name, int category, int index, int enemyType,
                                  int iconKind) {
        boolean owned = cosmeticOwned(category, index, enemyType);
        boolean equipped = cosmeticEquipped(category, index, enemyType);
        String status = equipped ? "EQUIPPED" : owned ? "OWNED" : formatNumber(COSMETIC_COST);
        drawTileFace(canvas, r, name, status, equipped, owned, iconKind, index, enemyType);
    }

    // A tile: a rounded face, an icon in the upper part, then the name and status underneath.
    // 'highlight' marks the equipped (or selected) tile.
    private void drawTileFace(Canvas canvas, float[] r, String name, String status, boolean highlight,
                              boolean owned, int iconKind, int index, int enemyType) {
        canvas.drawRoundRect(r[0], r[1], r[2], r[3], 22f, 22f, highlight ? accentPaint : buttonPaint);
        float h = r[3] - r[1];
        float cx = (r[0] + r[2]) / 2f;
        float rad = Math.min(34f, h * 0.2f);
        float iy = r[1] + h * 0.33f;
        switch (iconKind) {
            case ICON_SHAPE:
                drawShapeIcon(canvas, index, cx, iy, rad, colorChoice, owned);
                break;
            case ICON_COLOR:
                drawShapeIcon(canvas, PLAYER_SHAPE_CIRCLE, cx, iy, rad, index, owned);
                break;
            case ICON_DOT_SHAPE:
                drawShapeIcon(canvas, index, cx, iy, rad, dotColorChoice, owned);
                break;
            case ICON_DOT_COLOR:
                drawShapeIcon(canvas, PLAYER_SHAPE_CIRCLE, cx, iy, rad, index, owned);
                break;
            case ICON_BG:
                tileIconPaint.setStyle(Paint.Style.FILL);
                tileIconPaint.setColor(Color.parseColor(BG_HEX[index]));
                tileIconPaint.setAlpha(owned ? 255 : 90);
                canvas.drawRoundRect(cx - rad, iy - rad, cx + rad, iy + rad, 10f, 10f, tileIconPaint);
                break;
            default: {
                // Enemy icon: the enemy's base colour (no colour choice for enemies)
                int base = ENEMY_BASE_COLORS[index];
                drawShapeIconInColor(canvas, enemyShapeChoice[index], cx, iy, rad, base, true, base == 0xFF000000);
                break;
            }
        }

        Paint label = highlight ? darkTextPaint : textPaint;
        float oldSize = label.getTextSize();
        label.setTextSize(24f);
        canvas.drawText(name, cx - label.measureText(name) / 2f, r[1] + h * 0.7f, label);
        label.setTextSize(20f);
        canvas.drawText(status, cx - label.measureText(status) / 2f, r[1] + h * 0.9f, label);
        label.setTextSize(oldSize);
    }

    // ===== Tutorial =====

    void startTutorial(boolean replay) {
        tutorialPage = 0;
        tutorialActive = true;
        touchDown = false;
        firePointerId = -1;
        firePressed = false;
        tutFirePointer = -1;
        tutAutoFire = false;
        tutFirePressed = false;
        if (!replay) {
            // Saved now, not when it closes, so the tutorial never repeats even if the app is closed mid-way
            tutorialSeen = true;
            saveUpgrades();
        }
    }

    private void finishTutorial() {
        tutorialActive = false;
        touchDown = false;
        firePressed = false;
    }

    private void handleTutorialClick(float x, float y) {
        if (inside(tutorialSkipRect(), x, y)) {
            finishTutorial();
        } else if (inside(tutorialNextRect(), x, y)) {
            if (tutorialPage < TUTORIAL_TITLES.length - 1) {
                tutorialPage++;
            } else {
                finishTutorial();
            }
        }
    }

    // A fixed-height panel, centred on screen. Short pages no longer leave a large empty box.
    private float[] tutorialPanelRect() {
        float h = Math.min(700f, getHeight() * 0.9f);   // room for the longer pages
        float top = (getHeight() - h) / 2f;
        return new float[]{SHOP_MARGIN, top, getWidth() - SHOP_MARGIN, top + h};
    }

    // Sample FIRE button position on the FIRE page. Drawing and touch use the same rectangle.
    private float[] tutorialFireRect() {
        float[] p = tutorialPanelRect();
        float cx = (p[0] + p[2]) / 2f;
        // Ends above the page counter (drawn at p[3] - 170) with a clear gap
        float top = p[1] + 265f;
        return new float[]{cx - 130f, top, cx + 130f, top + 96f};
    }

    // ===== Update prompt: shown on the main menu when GitHub has a newer release =====
    private boolean updatePromptVisible() {
        return updateAvailableTag != null && !updatePromptDismissed
                && showMenu && !showSettings && !showStats && !showCharacter && !showCosmetics;
    }

    private float[] updatePanelRect() {
        float top = getHeight() * 0.30f;
        return new float[]{SHOP_MARGIN, top, getWidth() - SHOP_MARGIN, top + 400f};
    }

    private float[] updateNowRect() {
        float[] p = updatePanelRect();
        float mid = (p[0] + p[2]) / 2f;
        return new float[]{p[0] + 30f, p[3] - 130f, mid - 10f, p[3] - 30f};
    }

    private float[] updateLaterRect() {
        float[] p = updatePanelRect();
        float mid = (p[0] + p[2]) / 2f;
        return new float[]{mid + 10f, p[3] - 130f, p[2] - 30f, p[3] - 30f};
    }

    private void handleUpdatePromptClick(float x, float y) {
        if (inside(updateNowRect(), x, y)) {
            if (!updater.isBusy()) updater.start(status -> updateStatus = status);
        } else if (inside(updateLaterRect(), x, y)) {
            updatePromptDismissed = true;
        }
    }

    private void drawUpdatePrompt(Canvas canvas) {
        canvas.drawRect(0, 0, getWidth(), getHeight(), dimPaint);
        float[] p = updatePanelRect();
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopPanelPaint);
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopBorderPaint);

        drawCenteredText(canvas, "UPDATE AVAILABLE", p[1] + 80f, titlePaint(48f));

        // Once the update starts, the prompt shows the updater's progress instead
        String message = updateStatus.isEmpty()
                ? "Version " + updateAvailableTag + " is on GitHub. Update now?"
                : updateStatus;
        smallText.setTextSize(34f);
        float y = p[1] + 160f;
        for (String line : wrapText(message, p[2] - p[0] - 80f, smallText)) {
            canvas.drawText(line, p[0] + 40f, y, smallText);
            y += 48f;
        }

        drawButton(canvas, updateLaterRect(), "LATER");
        drawPrimaryButton(canvas, updateNowRect(), updater.isBusy() ? "WORKING..." : "UPDATE NOW");
    }

    // Works like the real FIRE button: hold to fire, quick tap toggles AUTO.
    // Only active on the FIRE page; the real FIRE button stays off during the tutorial.
    private void updateTutorialFire(MotionEvent event) {
        if (tutorialPage != TUTORIAL_FIRE_PAGE) {
            tutFirePointer = -1;
            tutAutoFire = false;
            tutFirePressed = false;
            return;
        }
        int action = event.getActionMasked();
        int idx = event.getActionIndex();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                if (tutFirePointer == -1 && inside(tutorialFireRect(), event.getX(idx), event.getY(idx))) {
                    tutFirePointer = event.getPointerId(idx);
                    tutFireDownMs = System.currentTimeMillis();
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (tutFirePointer != -1 && event.getPointerId(idx) == tutFirePointer) {
                    // A quick tap toggles AUTO on or off, same as the real FIRE button
                    if (System.currentTimeMillis() - tutFireDownMs < FIRE_TAP_MAX_MS) tutAutoFire = !tutAutoFire;
                    tutFirePointer = -1;
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                tutFirePointer = -1;
                break;
        }
        tutFirePressed = tutFirePointer != -1 || tutAutoFire;
    }

    private float[] tutorialSkipRect() {
        float[] p = tutorialPanelRect();
        float mid = (p[0] + p[2]) / 2f;
        return new float[]{p[0] + 30f, p[3] - 150f, mid - 10f, p[3] - 30f};
    }

    private float[] tutorialNextRect() {
        float[] p = tutorialPanelRect();
        float mid = (p[0] + p[2]) / 2f;
        return new float[]{mid + 10f, p[3] - 150f, p[2] - 30f, p[3] - 30f};
    }

    private void drawTutorialOverlay(Canvas canvas) {
        // Dim everything except the HUD piece this page is about, so that piece shows at full brightness
        float[] hole = TUTORIAL_TARGETS[tutorialPage] == TGT_NONE ? null : tutorialTargetRect(TUTORIAL_TARGETS[tutorialPage]);
        if (hole == null) {
            canvas.drawRect(0, 0, getWidth(), getHeight(), dimPaint);
        } else {
            float l = hole[0] - 10f, t = hole[1] - 10f, r = hole[2] + 10f, b = hole[3] + 10f;
            canvas.drawRect(0, 0, getWidth(), t, dimPaint);            // above
            canvas.drawRect(0, b, getWidth(), getHeight(), dimPaint);  // below
            canvas.drawRect(0, t, l, b, dimPaint);                     // left
            canvas.drawRect(r, t, getWidth(), b, dimPaint);            // right
        }
        float[] p = tutorialPanelRect();
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopPanelPaint);
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopBorderPaint);

        drawCenteredText(canvas, TUTORIAL_TITLES[tutorialPage], p[1] + 80f, titlePaint(56f));

        smallText.setTextSize(34f);
        float y = p[1] + 150f;
        for (String line : wrapText(TUTORIAL_BODY[tutorialPage], p[2] - p[0] - 80f, smallText)) {
            canvas.drawText(line, p[0] + 40f, y, smallText);
            y += 48f;
        }

        if (tutorialPage == TUTORIAL_FIRE_PAGE) {
            // Working sample of the in-round FIRE button, styled the same way (amber idle, red held)
            float[] fire = tutorialFireRect();
            canvas.drawRoundRect(fire[0], fire[1], fire[2], fire[3], 22f, 22f,
                    tutFirePressed ? firePressedPaint : accentPaint);
            Paint label = tutFirePressed ? textPaint : darkTextPaint;
            label.setTextSize(tutFirePressed ? 42f : 48f);
            String text = tutAutoFire ? "AUTO" : "FIRE";
            canvas.drawText(text, (fire[0] + fire[2] - label.measureText(text)) / 2f,
                    (fire[1] + fire[3]) / 2f + label.getTextSize() / 3f, label);
        }

        smallText.setTextSize(30f);
        drawCenteredText(canvas, (tutorialPage + 1) + " / " + TUTORIAL_TITLES.length, p[3] - 170f, smallText);

        boolean last = tutorialPage == TUTORIAL_TITLES.length - 1;
        drawButton(canvas, tutorialSkipRect(), "SKIP");
        drawPrimaryButton(canvas, tutorialNextRect(), last ? "DONE" : "NEXT");

        drawTutorialHighlight(canvas, TUTORIAL_TARGETS[tutorialPage]);
    }

    // Screen rectangle of a HUD piece, {left, top, right, bottom}, matching where the game draws it
    private float[] tutorialTargetRect(int target) {
        float w = getWidth();
        switch (target) {
            case TGT_BARS: {
                float barW = Math.min(380f, w * 0.32f);
                return new float[]{20f, 16f, 32f + barW + 12f, 118f};
            }
            case TGT_CODEBITS: return new float[]{w - 300f, 14f, w - 20f, 66f};
            case TGT_STATUS_ROW: return new float[]{20f, 124f, w - 20f, 150f};
            case TGT_BUFFS: {
                float top = inventoryPanelRect()[1];
                return new float[]{20f, top - 4f, w - 20f, top + 48f};
            }
            case TGT_MENU: return hudMenuRect();
            case TGT_STAT: return hudStatRect();
            case TGT_SHOP: return hudShopRect();
            case TGT_FIRE: return fireButtonRect();
            case TGT_BAG: return bagButtonRect();
            default: return null;
        }
    }

    // Outlines the HUD piece a page is about and labels where it is. Labels go below pieces at the top
    // of the screen and above pieces at the bottom.
    private void drawTutorialHighlight(Canvas canvas, int target) {
        if (target == TGT_NONE) return;
        float[] r = tutorialTargetRect(target);
        if (r == null) return;
        tutHighlightPaint.setStyle(Paint.Style.STROKE);
        tutHighlightPaint.setStrokeWidth(6f);
        tutHighlightPaint.setColor(0xFFFFB74D);
        canvas.drawRoundRect(r[0] - 10f, r[1] - 10f, r[2] + 10f, r[3] + 10f, 20f, 20f, tutHighlightPaint);

        String label = TUTORIAL_TARGET_LABELS[target];
        smallText.setTextSize(30f);
        smallText.setColor(0xFFFFB74D);
        float textW = smallText.measureText(label);
        float x = (r[0] + r[2]) / 2f - textW / 2f;
        x = Math.max(20f, Math.min(getWidth() - 20f - textW, x));
        boolean atBottom = r[1] > getHeight() / 2f;
        float y = atBottom ? r[1] - 26f : r[3] + 50f;
        canvas.drawText(label, x, y, smallText);
        smallText.setColor(COLOR_TEXT);
    }

    // Word-wraps each paragraph (split on \n) to the given width
    List<String> wrapText(String text, float maxWidth, Paint paint) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n")) {
            String line = "";
            for (String word : paragraph.split(" ")) {
                String trial = line.isEmpty() ? word : line + " " + word;
                if (!line.isEmpty() && paint.measureText(trial) > maxWidth) {
                    lines.add(line);
                    line = word;
                } else {
                    line = trial;
                }
            }
            lines.add(line);
        }
        return lines;
    }

    // In-round HUD: a translucent strip at the top. Left: HP and shield bars. Right: Code Bits and kills.
    // Bottom row: time and enemy strength on the left, the next boss (or a live boss) on the right.
    private void drawHud(Canvas canvas) {
        float w = getWidth();
        float right = w - 32f;
        canvas.drawRoundRect(12f, 12f, w - 12f, 152f, 18f, 18f, hudBgPaint);

        float barW = Math.min(380f, w * 0.32f);
        String hpLabel = "HP " + (int) currentHealth + "/" + (int) maxHealth;
        if (poisonLeft > 0f) hpLabel += "   POISON -" + Math.round(poisonDps) + "/s";
        drawHudBar(canvas, 32f, 24f, barW, 26f, currentHealth / maxHealth, hpLabel, hudHealthPaint);
        drawHudBar(canvas, 32f, 56f, barW, 26f, maxShield > 0f ? currentShield / maxShield : 0f,
                "SHIELD " + (int) currentShield + "/" + (int) maxShield, hudShieldPaint);
        drawHudBar(canvas, 32f, 88f, barW, 26f, maxStamina > 0f ? currentStamina / maxStamina : 0f,
                "STAMINA " + (int) currentStamina + "/" + (int) maxStamina, hudStaminaPaint);

        textPaint.setTextSize(34f * hudTextScale());
        String bits = "Code Bits " + codeBits;
        canvas.drawText(bits, right - textPaint.measureText(bits), 48f, textPaint);
        textPaint.setTextSize(42f);

        smallText.setTextSize(26f * hudTextScale());
        smallText.setColor(COLOR_TEXT);
        String kills = "Kills " + roundKills + "   Best " + highscore;
        if (multiplierUnlocked) kills += String.format("   Dmg x%.4f", damageMultiplier);
        canvas.drawText(kills, right - smallText.measureText(kills), 88f, smallText);

        smallText.setTextSize(24f * hudTextScale());
        int seconds = (int) gameTime;
        String timeInfo = String.format(Locale.US, "Time %d:%02d   Enemy x%.1f", seconds / 60, seconds % 60, enemyMultiplier());
        canvas.drawText(timeInfo, 32f, 142f, smallText);

        String status;
        if (bossAlive) {
            status = aliveMainBossName().toUpperCase(Locale.US) + " ALIVE";
            smallText.setColor(Color.parseColor("#FFB74D"));
        } else if (miniBossAlive) {
            status = "MINI-BOSS ALIVE";
            smallText.setColor(Color.parseColor("#CE93D8"));
        } else {
            status = nextSpawnLabel();
            smallText.setColor(COLOR_TEXT);
        }
        canvas.drawText(status, right - smallText.measureText(status), 142f, smallText);
        smallText.setColor(COLOR_TEXT);
        smallText.setTextSize(26f * hudTextScale());
    }

    // A filled bar with a label inside it
    private void drawHudBar(Canvas canvas, float x, float y, float barW, float barH, float fraction,
                            String label, Paint fill) {
        canvas.drawRoundRect(x, y, x + barW, y + barH, 8f, 8f, hudBarBgPaint);
        float f = Math.max(0f, Math.min(1f, fraction));
        if (f > 0f) canvas.drawRoundRect(x, y, x + barW * f, y + barH, 8f, 8f, fill);
        smallText.setTextSize(20f * hudTextScale());
        smallText.setColor(COLOR_TEXT);
        canvas.drawText(label, x + 8f, y + barH - 7f, smallText);
        smallText.setTextSize(26f * hudTextScale());
    }

    private void drawPauseOverlay(Canvas canvas) {
        canvas.drawRect(0, 0, getWidth(), getHeight(), dimPaint);
        if (showSettings) {
            settings.drawSettings(canvas);
            return;
        }

        drawCenteredText(canvas, "PAUSED", getHeight() * 0.28f - pauseLiftPx(), titlePaint(72f));

        drawPrimaryButton(canvas, pauseResumeRect(), "RESUME");
        drawButton(canvas, pauseSettingsRect(), "SETTINGS");
        drawButton(canvas, pauseMainMenuRect(), "MAIN MENU");
        drawButton(canvas, pauseNewRunRect(), "NEW RUN");
    }



    // Puts the account back to a fresh install: every saved value is cleared, then the defaults are loaded.
    // Code Bits are then set to 100, like a new account. The device settings are cleared too.
    void resetAllProgress() {
        roundActive = false;
        isGameOver = false;
        showUpgradeScreen = false;
        paused = false;
        showMenu = true;
        showSettings = false;
        showStats = false;
        showCharacter = false;
        showCosmetics = false;
        showResetWarning = false;
        statMenuOpen = false;
        shopOpen = false;
        inventoryOpen = false;
        tutorialActive = false;
        clearRunDrops();
        clearConsumables();
        statCodes = 0;
        clearSavedRun();
        getContext().getSharedPreferences("codebits_save", Context.MODE_PRIVATE).edit().clear().apply();
        loadUpgrades();   // now every value is its default
        codeBits = 100;   // a new account starts with 100 Code Bits, as on a fresh install
        saveUpgrades();
        showBanner("Account reset");
    }

    private void drawStats(Canvas canvas) {
        drawCenteredText(canvas, "STATS", getHeight() * 0.12f, titlePaint(72f));

        // ----- HIGHSCORE section: scoring records and kill counts -----
        int total = 0;
        for (int k : killsByType) total += k;
        String[] scoreLeft = {
                "Highscore: " + highscore + " kills",
                "Longest round: " + formatDuration(longestRound),
                "Total time: " + formatDuration(totalRoundTime),
                "Total kills: " + total,
        };
        String[] scoreRight = {
                "Normal kills: " + killsByType[Enemy.TYPE_NORMAL],
                "Tank kills: " + killsByType[Enemy.TYPE_TANK],
                "Runner kills: " + killsByType[Enemy.TYPE_RUNNER],
                "Mini-Boss kills: " + killsByType[Enemy.TYPE_MINI_BOSS],
                "Main Boss kills: " + killsByType[Enemy.TYPE_BOSS],
        };

        // ----- CHARACTER STATS section: upgradeable attributes only -----
        String[] charLeft = {
                "HP: " + (int) maxHealth,
                "Shield: " + (int) maxShield,
                String.format("Accuracy: %d%%", Math.round(accuracy * 100f)),
                "DMG: " + (int) attackDamage,
                String.format("APS: %.1f", attackSpeed),
                "Turn speed: " + Math.round(movementSpeed / playerRadius * 180f / Math.PI) + " deg/s",
                String.format("Crit chance: %d%%", Math.round(critChance * 100f)),
                String.format("Crit damage: x%.1f", critDamage),
        };
        String[] charRight = {
                String.format("Shield regen: %.1f/s", shieldRegen),
                String.format("Regen delay: %.2fs", shieldRegenDelay),
                String.format("Health regen: %.2f/min", healthRegen * 60f),
                "Projectile speed: " + (int) projectileSpeed,
                "Dmg multiplier: " + (multiplierUnlocked ? "Unlocked" : "Locked"),
                String.format("Greed: x%.2f Code Bits/kill", greedMultiplier),
                String.format("Super crit: %d%%", Math.round(superCritRate() * 100f)),
                String.format("Hyper crit: %d%%", Math.round(hyperCritRate() * 100f)),
        };

        // Fit every stat on screen: one card per stat, scaled down only when the screen is short.
        // Portrait stacks the two sections; landscape puts them side by side.
        float backTop = getHeight() * 0.82f;
        float cardGap = 10f;
        float margin = 50f;
        float colGap = 16f;
        int maxRows = Math.max(Math.max(scoreLeft.length, scoreRight.length), Math.max(charLeft.length, charRight.length));
        if (getWidth() > getHeight()) {
            float top = getHeight() * 0.20f;
            float cardH = Math.min(84f, Math.max(40f, (backTop - top - SECTION_HEADER_H - 20f) / maxRows - cardGap));
            float half = (getWidth() - 2 * margin - colGap) / 2f;
            drawStatSection(canvas, "HIGHSCORE", scoreLeft, scoreRight, margin, margin + half, top, cardH, cardGap);
            drawStatSection(canvas, "CHARACTER STATS", charLeft, charRight,
                    margin + half + colGap, getWidth() - margin, top, cardH, cardGap);
        } else {
            float top = getHeight() * 0.18f;
            int rows = Math.max(scoreLeft.length, scoreRight.length) + Math.max(charLeft.length, charRight.length);
            float cardH = Math.min(84f, Math.max(48f, (backTop - top - 2 * SECTION_HEADER_H - 20f) / rows - cardGap));
            float next = drawStatSection(canvas, "HIGHSCORE", scoreLeft, scoreRight, margin, getWidth() - margin,
                    top, cardH, cardGap);
            drawStatSection(canvas, "CHARACTER STATS", charLeft, charRight, margin, getWidth() - margin,
                    next + 10f, cardH, cardGap);
        }

        drawButton(canvas, statsBackRect(), "BACK");
    }

    // One STATS section: a heading, then a two-column grid where every stat is its own button.
    // Returns the y position just below the section.
    private float drawStatSection(Canvas canvas, String title, String[] left, String[] right,
                                  float x0, float x1, float top, float cardH, float gap) {
        canvas.drawText(title, x0 + 30f, top + 36f, titlePaint(40f));

        float colGap = 16f;
        float colW = (x1 - x0 - colGap) / 2f;
        int rows = Math.max(left.length, right.length);
        float gridTop = top + SECTION_HEADER_H;
        for (int i = 0; i < rows; i++) {
            float y = gridTop + i * (cardH + gap);
            if (i < left.length) drawStatCard(canvas, x0, y, x0 + colW, y + cardH, left[i]);
            if (i < right.length) {
                float x = x0 + colW + colGap;
                drawStatCard(canvas, x, y, x + colW, y + cardH, right[i]);
            }
        }
        return gridTop + rows * (cardH + gap);
    }

    private void drawStatCard(Canvas canvas, float left, float top, float right, float bottom, String text) {
        canvas.drawRoundRect(left, top, right, bottom, 16f, 16f, buttonPaint);
        statPaint.setColor(Color.WHITE);
        statPaint.setTextSize(34f);
        float baseline = (top + bottom) / 2f + 12f;
        drawFitted(canvas, text, left + 20f, baseline, right - left - 40f, statPaint);
    }

    // Character screen from the main menu: stats + upgrade list, plus reset and back
    private void drawCharacter(Canvas canvas) {
        drawShopBorder(canvas);
        float top = shopPanelRect()[1];
        drawCenteredText(canvas, "CHARACTER", top + 70f, titlePaint(72f));
        textPaint.setTextSize(34f);
        drawCenteredText(canvas, "Code Bits: " + codeBits + "   Stat Codes: " + statCodes, top + 115f, textPaint);
        textPaint.setTextSize(42f);

        drawButton(canvas, unlockAllRect(), allStatsMaxed() ? "ALL STATS MAXED"
                : "UNLOCK ALL: " + formatNumber(unlockAllStatsCost()));
        drawUpgradeList(canvas);

        drawButton(canvas, shopFooterRect(), resetArmed ? "TAP AGAIN TO RESET" : "RESET STATS");
        drawButton(canvas, characterBackRect(), "BACK");
    }

    // Death shop: shown after a round ends, with START NEXT RUN inside the bottom of the border
    private void drawDeathShop(Canvas canvas) {
        canvas.drawColor(bgColorInt);
        drawShopBorder(canvas);
        float top = shopPanelRect()[1];

        if (deathPage == 0) {
            textPaint.setTextSize(48f);
            drawCenteredText(canvas, "UPGRADE SHOP", top + 70f, textPaint);
            textPaint.setTextSize(34f);
            drawCenteredText(canvas, "Code Bits: " + codeBits + "   Stat Codes: " + statCodes, top + 115f, textPaint);
            smallText.setTextSize(28f);
            drawCenteredText(canvas, "Last round kills: " + roundKills + "   Best: " + highscore, top + 160f, smallText);
            textPaint.setTextSize(42f);
            drawButton(canvas, unlockAllRect(), allStatsMaxed() ? "ALL STATS MAXED"
                    : "UNLOCK ALL: " + formatNumber(unlockAllStatsCost()));
            drawUpgradeList(canvas);
            drawAutoNextToggle(canvas);
        } else {
            drawDeathStats(canvas, top);
        }

        drawDeathPips(canvas);
        drawButtonFace(canvas, deathMenuRect(), "MAIN MENU", false, 0.8f);
        drawButtonFace(canvas, deathStartRect(), "START NEXT RUN", true, 0.8f);
    }

    // Footer of the death screen: MAIN MENU on the left, START NEXT RUN on the right
    private float[] deathMenuRect() {
        float[] p = shopPanelRect();
        float mid = (p[0] + p[2]) / 2f;
        return new float[]{p[0] + 30f, p[3] - 150f, mid - 10f, p[3] - 30f};
    }

    private float[] deathStartRect() {
        float[] p = shopPanelRect();
        float mid = (p[0] + p[2]) / 2f;
        return new float[]{mid + 10f, p[3] - 150f, p[2] - 30f, p[3] - 30f};
    }

    // Back to the main menu from the death screen. The run is already over, so START GAME starts a new one.
    private void goToMainMenuFromDeath() {
        showUpgradeScreen = false;
        isGameOver = false;
        deathPage = 0;
        listScroll = 0f;
        resetArmed = false;
        showMenu = true;
    }

    // Page 2 of the death screen: the run stats captured when the round ended
    private void drawDeathStats(Canvas canvas, float top) {
        textPaint.setTextSize(48f);
        drawCenteredText(canvas, "RUN STATS", top + 70f, textPaint);
        smallText.setTextSize(28f);
        drawCenteredText(canvas, "Best kills: " + highscore, top + 115f, smallText);

        float y = top + 200f;
        for (String[] row : deathStatRows) {
            smallText.setTextSize(32f);
            canvas.drawText(row[0], 80f, y, smallText);
            smallText.setTextSize(34f);
            canvas.drawText(row[1], getWidth() - 80f - smallText.measureText(row[1]), y, smallText);
            y += 62f;
        }
        textPaint.setTextSize(42f);
    }

    // Page indicator: one pip per page, the current page amber and the others blue-grey.
    // Sits in the margin under the footer button.
    private void drawDeathPips(Canvas canvas) {
        float[] p = shopPanelRect();
        float cy = p[3] - 14f;
        float spacing = 34f;
        float startX = getWidth() / 2f - (DEATH_PAGES - 1) * spacing / 2f;
        for (int i = 0; i < DEATH_PAGES; i++) {
            pipPaint.setColor(i == deathPage ? 0xFFFFB74D : 0xFF4A6A8F);
            canvas.drawCircle(startX + i * spacing, cy, 9f, pipPaint);
        }
    }

    private void drawShopBorder(Canvas canvas) {
        float[] p = shopPanelRect();
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopPanelPaint);
        canvas.drawRoundRect(p[0], p[1], p[2], p[3], 24f, 24f, shopBorderPaint);
    }

    private void drawUpgradeList(Canvas canvas) {
        float[] v = listViewportRect();
        canvas.save();
        canvas.clipRect(v[0], v[1], v[2], v[3]);   // rows scrolled out of view are hidden
        for (int row = 0; row < UPGRADE_ROWS; row++) {
            float y = upgradeRowTop(row);
            if (row == MULTIPLIER_ROW) {
                String levelText = multiplierUnlocked ? "Unlocked" : "Locked";
                String costText = multiplierUnlocked ? "OWNED" : "Cost: " + MULTIPLIER_UNLOCK_COST;
                drawUpgradeButton(canvas, y, "DAMAGE MULTIPLIER", levelText,
                        "+0.0001/kill  +0.001 mini  +0.01 boss  +1/min", costText);
            } else {
                int level = rowLevel(row);
                String costText = (level < maxLevel(row)) ? "Cost: " + rowCost(row, level) : "MAX";
                drawUpgradeButton(canvas, y, rowTitle(row), "Lv." + level + " / " + maxLevel(row), rowValue(row), costText);
            }
        }
        canvas.restore();

        // Scroll indicator, only when the list is taller than the border allows
        float maxScroll = maxListScroll();
        if (maxScroll > 0f) {
            float trackH = v[3] - v[1];
            float contentH = UPGRADE_ROWS * (ROW_HEIGHT + ROW_GAP) - ROW_GAP;
            float thumbH = trackH * trackH / contentH;
            float thumbTop = v[1] + (trackH - thumbH) * (listScroll / maxScroll);
            canvas.drawRoundRect(v[2] + 2f, thumbTop, v[2] + 7f, thumbTop + thumbH, 3f, 3f, accentPaint);
        }
    }

    private String rowTitle(int row) {
        switch (row) {
            case 0: return "HEALTH";
            case 1: return "SHIELD";
            case 2: return "ATTACK";
            case 3: return "ATTACK SPEED";
            case 4: return "PROJECTILE SPEED";
            case 5: return "SHIELD REGEN";
            case 6: return "REGEN DELAY";
            case 7: return "HEALTH REGEN";
            case 8: return "TURN SPEED";
            case 9: return "GREED";
            case 10: return "CRIT CHANCE";
            case 11: return "CRIT DAMAGE";
            case ACCURACY_ROW: return "ACCURACY";
            case ROW_CONS_POWER: return "LIGHTNING TOWER";
            case ROW_CONS_POWER + 1: return "GAS TOWER";
            case ROW_CONS_POWER + 2: return "SPIKED WALL";
            case ROW_CONS_HOLD: return "LIGHTNING HOLD";
            case ROW_CONS_HOLD + 1: return "GAS HOLD";
            case ROW_CONS_HOLD + 2: return "WALL HOLD";
            case ROW_FIELD_SLOTS: return "FIELD SLOTS";
            case ROW_DODGE: return "DODGE";
            case ROW_STAMINA: return "STAMINA";
            case ROW_DODGE_COST: return "DODGE COST";
            case AUTO_UNLOCK_ROW: return "AUTO PLACER";
            case AUTO_HOLD_ROW: return "AUTO PLACER SLOTS";
            default: return "";
        }
    }

    private String rowValue(int row) {
        switch (row) {
            case 0: return "HP: " + (int) maxHealth;
            case 1: return "Shield: " + (int) maxShield;
            case 2: return "DMG: " + (int) attackDamage;
            case 3: return String.format("APS: %.1f", attackSpeed);
            case 4: return "Speed: " + (int) projectileSpeed;
            case 5: return String.format("Regen: %.1f/s", shieldRegen);
            case 6: return String.format("Delay: %.2fs", shieldRegenDelay);
            case 7: return String.format("Regen: %.2f/min", healthRegen * 60f);
            case 8: return "Turn: " + Math.round(movementSpeed / playerRadius * 180f / Math.PI) + " deg/s";
            case 9: return String.format("Bits: x%.2f/kill", greedMultiplier);
            case 10: return String.format("Crit: %d%%", critChanceLevel);
            case 11: return String.format("Dmg: x%.1f", critDamage);
            case ACCURACY_ROW: return String.format("Accuracy: %d%%", Math.round(accuracy * 100f));
            case ROW_CONS_POWER: return "Chains " + consumableChainCount() + ", " + (int) consumableDuration(CONS_LIGHTNING) + "s";
            case ROW_CONS_POWER + 1: return "Area " + Math.round(GAS_RADIUS * consumableSizeMult(CONS_GAS)) + ", " + (int) consumableDuration(CONS_GAS) + "s";
            case ROW_CONS_POWER + 2: return "Length " + Math.round(2f * WALL_HALF_LENGTH * consumableSizeMult(CONS_WALL)) + ", " + wallMaxKills() + " kills";
            case ROW_CONS_HOLD: return "Holds " + consumableHoldMax(CONS_LIGHTNING);
            case ROW_CONS_HOLD + 1: return "Holds " + consumableHoldMax(CONS_GAS);
            case ROW_CONS_HOLD + 2: return "Holds " + consumableHoldMax(CONS_WALL);
            case ROW_FIELD_SLOTS: return "On field " + fieldSlotsMax();
            case ROW_DODGE: return String.format(Locale.US, "Chance: %d%%", Math.round(dodgeChance() * 100f));
            case ROW_STAMINA: return "Max stamina: " + String.format(Locale.US, "%.0f", STAMINA_BASE * Math.pow(STAMINA_GROWTH, staminaLevel));
            case ROW_DODGE_COST: return "Dodge costs " + (int) dodgeCost();
            case AUTO_UNLOCK_ROW: return "Unlocks Auto Placer in the run shop";
            case AUTO_HOLD_ROW: return "Holds " + consumableHoldMax(CONS_AUTO);
            default: return "";
        }
    }

    // One shop row, split into fixed slots: name (top left), level (top right),
    // current value (bottom left), cost (bottom right)
    private void drawUpgradeButton(Canvas canvas, float y, String title, String levelText,
                                   String valueText, String costText) {
        boolean pressed = pressedAt(50f, y, getWidth() - 50f, y + ROW_HEIGHT);
        canvas.drawRoundRect(50f, y, getWidth() - 50f, y + ROW_HEIGHT, 16f, 16f,
                pressed ? buttonPressedPaint : buttonPaint);
        smallText.setTextSize(28f);
        float left = 80f;
        float right = getWidth() - 80f;

        canvas.drawText(title, left, y + 30f, smallText);
        canvas.drawText(levelText, right - smallText.measureText(levelText), y + 30f, smallText);

        float costW = smallText.measureText(costText);
        drawFitted(canvas, valueText, left, y + 58f, right - left - costW - 30f, smallText);
        canvas.drawText(costText, right - costW, y + 58f, smallText);
    }

    // Formats seconds as "1h 02m 03s" or "2m 05s"
    private static String formatDuration(float seconds) {
        int s = (int) seconds;
        int h = s / 3600;
        int m = (s % 3600) / 60;
        int sec = s % 60;
        if (h > 0) {
            return String.format("%dh %02dm %02ds", h, m, sec);
        }
        return String.format("%dm %02ds", m, sec);
    }

}
