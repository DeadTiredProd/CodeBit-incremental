package com.example.codebits;

public class EnemyShot {
    public float x, y;
    public final float vx, vy;
    public final float dps;     // poison damage per second this orb applies

    public EnemyShot(float x, float y, float vx, float vy, float dps) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.dps = dps;
    }
}

