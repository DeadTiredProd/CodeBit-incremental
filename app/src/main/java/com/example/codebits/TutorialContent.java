package com.example.codebits;

// Tutorial text, page targets and labels. Shown by GameView's tutorial overlay.
final class TutorialContent {
    // Tutorial: shown once when the first round starts; SETTINGS > REPLAY TUTORIAL shows it again
    static final String[] TUTORIAL_TITLES = {
            "WELCOME", "YOUR CHARACTER", "FIRE", "CODE BITS", "BOSSES", "BOSS TYPES", "BOSS CLEAR",
            "MINI-BOSS DROPS", "DODGE & STAMINA", "RUN UPGRADES", "DAMAGE & CRIT", "ENEMY SCALING",
            "CONSUMABLES", "INVENTORY", "MENU & RUNS"};

    // HUD pieces a tutorial page can point at. The page outlines the piece and labels where it is.
    static final int TGT_NONE = -1;
    static final int TGT_BARS = 0;         // HP, shield and stamina bars, top left
    static final int TGT_CODEBITS = 1;     // Code Bits total, top right
    static final int TGT_STATUS_ROW = 2;   // timer, enemy strength and boss status, bottom row of the top bar
    static final int TGT_BUFFS = 3;        // run upgrades line, above the bottom buttons
    static final int TGT_MENU = 4;
    static final int TGT_STAT = 5;
    static final int TGT_SHOP = 6;
    static final int TGT_FIRE = 7;
    static final int TGT_BAG = 8;
    static final String[] TUTORIAL_TARGET_LABELS = {
            "HP, SHIELD & STAMINA BARS (top left)",
            "CODE BITS (top right)",
            "TIMER & BOSS STATUS (bottom row of the top bar)",
            "RUN UPGRADES (above the bottom buttons)",
            "MENU (bottom left)",
            "STAT (bottom row, 2nd button)",
            "SHOP (bottom row, 3rd button)",
            "FIRE (bottom right)",
            "BAG (top right)"};
    static final int[] TUTORIAL_TARGETS = {
            TGT_NONE,        // welcome
            TGT_BARS,        // your character
            TGT_FIRE,        // fire (with a sample button on the page)
            TGT_CODEBITS,    // code bits
            TGT_STATUS_ROW,  // bosses
            TGT_NONE,        // boss types
            TGT_NONE,        // boss clear
            TGT_STAT,        // mini-boss drops
            TGT_BARS,        // dodge and stamina
            TGT_BUFFS,       // run upgrades
            TGT_NONE,        // damage and crit
            TGT_STATUS_ROW,  // enemy scaling
            TGT_SHOP,        // consumables
            TGT_BAG,         // inventory
            TGT_MENU};       // menu and runs
    static final String[] TUTORIAL_BODY = {
            "Survive as long as you can. Enemies walk in from the edges toward your character in the centre. When you die, the upgrade shop opens.",
            "Your character stays in the centre and turns to face the nearest threat. Enemies hit your shield first, then your health. The shield refills after a few quiet seconds. Touch the field to aim: while your finger is down you fire toward that point, and auto-aim returns when you lift it.",
            "Hold FIRE to shoot and let go to stop. Tap FIRE to switch AUTO on or off. AUTO keeps firing when you let go and stays on when a menu is open. The real button is bottom right. Try the sample below.",
            "Enemies drop Code Bits, shown top right. Spend them in the upgrade shop after each death. Hold an upgrade to keep buying it. RESET in CHARACTER refunds everything.",
            "Mini-Bosses come every 30 seconds. Kill one to unlock the next Main Boss, which comes every 60 seconds. The bottom row of the top bar shows the timer and what is alive or coming next.",
            "Toxic: invulnerable for 3 seconds after it spawns, then throws poison orbs. Healer: never moves, heals enemies in its aura and has triple health. Colossus: its shield regenerates until it breaks, and it speeds up as its health falls.",
            "When a Main Boss spawns, every regular enemy on screen is cleared with no rewards. Each one cleared adds +1 to Main Boss base health and damage for the run. Mini-Bosses are not cleared. Every 4 minutes a horde of enemies spawns for 5 seconds right after the Main Boss. Each horde doubles the health and damage of enemies spawned after it, for the rest of the run.",
            "Each Mini-Boss your shots kill drops 1 Stat Code. Tap STAT to spend one on 1 of 3 random stats. Hold STAT to switch AUTO STAT on or off: while it is on, the button turns amber and each code is spent on a random stat as soon as you earn it. Stat codes and stat boosts are lost on death.",
            "A contact hit can be dodged. Dodge chance comes from the upgrade shop and the Dodge stat. A dodge costs stamina, which refills over time. The enemy still disappears when you dodge it.",
            "Run upgrades are listed above the bottom buttons: legendaries, stat boosts and synergies. Bounce: shots bounce off edges. Pierce: shots pass through enemies. Splitter: extra streams fire around you. Accuracy: shots scatter at random below 100%, and above 100% it pulls splitter streams in toward your aim.",
            "A crit that kills leaves an X where the enemy died: white for crit, yellow for super crit, red for hyper crit. Crit above 100% becomes Super Crit (x2). Super Crit above 100% becomes Hyper Crit (x3).",
            "Every 3 minutes enemies halve their speed and gain flat health, damage and reward, and their colour changes. Every 4 minutes the arena zooms out. Timer and enemy strength are on the bottom row of the top bar.",
            "Tap SHOP to buy consumables. Lightning Tower zaps and chains. Gas Tower damages everything in its area. Spiked Wall kills what touches it and breaks after 2 kills (more with upgrades). Auto Placer is unlocked in the upgrade shop.",
            "Tap the bag (top right) to open the inventory. Drag an item onto the field and let go to place it. Towers last 5 seconds. Drop a tower onto a placed Auto Placer to store it.",
            "Tap MENU (bottom left) to pause. Leaving to the main menu saves your run, and CONTINUE RUN picks it up. Only a death ends a run. SETTINGS has a GAME SPEED slider (0.33x to 3x) and HUD SIZE, which scales the text and buttons."
    };
    static final int TUTORIAL_FIRE_PAGE = 2;   // page with a working sample FIRE button
}
