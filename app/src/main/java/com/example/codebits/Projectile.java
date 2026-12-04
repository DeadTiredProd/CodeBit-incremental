package com.example.codebits;

import java.util.ArrayList;
import java.util.List;

public class Projectile {
    public float x, y;
    public float vx, vy;         // not final: bounces flip the direction
    public final Enemy target;   // enemy this shot was aimed at (used to avoid overkill)
    public int bouncesLeft = 0;  // Bounce stacks still available for this shot
    public int piercesLeft = 0;  // Pierce stacks still available for this shot
    public final List<Enemy> struck = new ArrayList<>();   // enemies already hit by this shot
    public boolean isCopy = false;   // a Barrage copy: it cannot split again
    public boolean homing = false;   // Homing legendary: steers toward the nearest enemy
    public Enemy lockTarget = null;  // enemy a homing shot is locked onto
    public boolean isEcho = false;   // Echo from Homing + Splitter: weaker, straight, never echoes
    public float damageScale = 1f;   // multiplier on this shot's damage
    public int homingPicks = 0;      // enemies this shot may lock onto: one per Homing stack
    public int relayLeft = 0;        // Relay teleports left: one per Bounce stack
    public float carryDamage = 0f;   // Double Tap: a second hit whose target died first, added to the next hit
    public float driftX, driftY;     // momentum from the character's turning; cleared on a bounce

    public Projectile(float x, float y, float vx, float vy, Enemy target) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.target = target;
    }
}
