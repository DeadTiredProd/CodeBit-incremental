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

    public Projectile(float x, float y, float vx, float vy, Enemy target) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.target = target;
    }
}
