package com.example.codebits;

public class Enemy {
    public String name = "";                  // bosses only, e.g. "Healer Boss"
    public static final int TYPE_NORMAL = 0;
    public static final int TYPE_MINI_BOSS = 1;
    public static final int TYPE_BOSS = 2;
    public static final int TYPE_TANK = 3;    // large, slow, tanky, low contact damage
    public static final int TYPE_RUNNER = 4;  // small, fast, fragile, high contact damage
    public static final int TYPE_EXPLODER = 5; // bursts when killed, leaving a speed-up zone

    public float x, y;
    public float invulnTimer = 0f;    // Toxic boss: seconds left before it can take damage
    public float buffTimer = 0f;      // Exploder zone: seconds left of the speed buff
    public final float radius;
    public float speed;               // the Colossus changes this as its health drops; the Healer stays at 0
    public float baseSpeed;           // halved by each 3-minute enemy scaling step
    public int level = 0;             // main bosses: boss number this round (1, 2, ...), sets its strength
    public int variant = 0;           // main bosses: 0 = Toxic, 1 = Healer, 2 = Colossus
    public float abilityTimer = 0f;   // seconds until the next ability step
    public float shield = 0f;         // Colossus: absorbs hits before health
    public float maxShield = 0f;
    public float health;
    public float maxHealth;           // raised by the 3-minute enemy scaling
    public float damage;              // raised by the 3-minute enemy scaling
    public int reward;                // raised by the 3-minute enemy scaling
    public final int type;

    public Enemy(float x, float y, float radius, float speed, float health, float maxHealth,
                 float damage, int reward, int type) {
        this.x = x;
        this.y = y;
        this.radius = radius;
        this.speed = speed;
        this.baseSpeed = speed;
        this.health = health;
        this.maxHealth = maxHealth;
        this.damage = damage;
        this.reward = reward;
        this.type = type;
    }
}

// Toxic poison orb: flies in a straight line; if it reaches the player it starts poison
