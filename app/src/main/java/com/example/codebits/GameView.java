package com.example.codebits;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class GameView extends SurfaceView implements SurfaceHolder.Callback {

    private GameThread thread;

    // Player
    private float playerX = 0f;
    private float playerY = 0f;
    private final float playerRadius = 45f;

    // Stats
    public float maxHealth = 100f;
    public float maxShield = 50f;
    public float attackDamage = 10f;
    public float attackSpeed = 1.0f;
    public float projectileSpeed = 600f;
    public float shieldRegen = 2.0f;
    public float shieldRegenDelay = 3.0f;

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
    public int codeBits = 0;

    // Game state
    private float gameTime = 0f;
    private boolean isGameOver = false;
    private boolean showUpgradeScreen = false;
    private boolean showMenu = true;   // main menu shown on launch
    private boolean showSettings = false; // settings screen inside the menu
    private boolean vibrationEnabled = true;
    private long lastVibrateTime = 0L;
    private final Vibrator vibrator;
    private long lastDamageTime = 0L;

    // Boss / Mini-Boss timers
    private float nextMiniBossTime = 30f;   // first mini boss at 30s
    private float nextBossTime = 60f;       // first boss check at 60s
    private boolean lastMiniBossKilled = true; // start true so first boss can appear
    private boolean miniBossAlive = false;
    private boolean bossAlive = false;

    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<Enemy> enemies = new ArrayList<>();
    private long lastAttackTime = 0L;
    private final Random random = new Random();

    // Paints
    private final Paint playerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shieldPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint enemyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint miniBossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bossPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint projectilePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tankPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint runnerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint smallText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barBgPaint = new Paint();
    private final Paint barFgPaint = new Paint();
    private final Paint buttonPaint = new Paint();
    private final Paint accentPaint = new Paint();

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

        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(42f);
        textPaint.setTypeface(Typeface.DEFAULT_BOLD);

        smallText.setColor(Color.WHITE);
        smallText.setTextSize(26f);

        barBgPaint.setColor(Color.DKGRAY);
        barFgPaint.setColor(Color.GREEN);
        buttonPaint.setColor(Color.parseColor("#1B263B"));
        accentPaint.setColor(Color.parseColor("#00B4D8"));

        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);

        loadUpgrades();
        applyUpgrades();
    }

    private void applyUpgrades() {
        maxHealth           = (float) (100f  * Math.pow(1.5, healthLevel));
        maxShield           = (float) (40f   * Math.pow(1.5, shieldLevel));
        attackDamage        = (float) (12f   * Math.pow(1.5, attackLevel));
        attackSpeed         = (float) (1.0f  * Math.pow(1.5, attackSpeedLevel));
        projectileSpeed     = (float) (600f  * Math.pow(1.5, projectileSpeedLevel));
        shieldRegen         = (float) (2.0f  * Math.pow(1.5, shieldRegenLevel));
        shieldRegenDelay    = (float) (3.0f  / Math.pow(1.5, shieldRegenDelayLevel));

        currentHealth = maxHealth;
        currentShield = maxShield;
    }

    private void loadUpgrades() {
        SharedPreferences prefs = getContext().getSharedPreferences("codebits_save", Context.MODE_PRIVATE);
        healthLevel             = prefs.getInt("healthLevel", 0);
        shieldLevel             = prefs.getInt("shieldLevel", 0);
        attackLevel             = prefs.getInt("attackLevel", 0);
        attackSpeedLevel        = prefs.getInt("attackSpeedLevel", 0);
        projectileSpeedLevel    = prefs.getInt("projectileSpeedLevel", 0);
        shieldRegenLevel        = prefs.getInt("shieldRegenLevel", 0);
        shieldRegenDelayLevel   = prefs.getInt("shieldRegenDelayLevel", 0);
        codeBits                = prefs.getInt("codeBits", 100); // new saves start with 100 Code Bits
        vibrationEnabled        = prefs.getBoolean("vibrationEnabled", true);
    }

    private void saveUpgrades() {
        SharedPreferences prefs = getContext().getSharedPreferences("codebits_save", Context.MODE_PRIVATE);
        prefs.edit()
                .putInt("healthLevel", healthLevel)
                .putInt("shieldLevel", shieldLevel)
                .putInt("attackLevel", attackLevel)
                .putInt("attackSpeedLevel", attackSpeedLevel)
                .putInt("projectileSpeedLevel", projectileSpeedLevel)
                .putInt("shieldRegenLevel", shieldRegenLevel)
                .putInt("shieldRegenDelayLevel", shieldRegenDelayLevel)
                .putInt("codeBits", codeBits)
                .putBoolean("vibrationEnabled", vibrationEnabled)
                .apply();
    }

    private int upgradeCost(int level) {
        return (int) (25 * Math.pow(1.8, level));
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        playerX = getWidth() / 2f;
        playerY = getHeight() / 2f;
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
        saveUpgrades();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() == MotionEvent.ACTION_DOWN) {
            // Same lock as the game loop so touch handling can't modify lists mid-update
            synchronized (getHolder()) {
                if (showMenu) {
                    if (showSettings) {
                        handleSettingsClick(event.getX(), event.getY());
                    } else {
                        handleMenuClick(event.getX(), event.getY());
                    }
                } else if (showUpgradeScreen) {
                    handleUpgradeClick(event.getX(), event.getY());
                } else if (isGameOver) {
                    restartRun();
                }
            }
        }
        return true;
    }

    private float[] menuButtonRect(float top) {
        float w = getWidth() * 0.6f;
        float h = 120f;
        float left = (getWidth() - w) / 2f;
        return new float[]{left, top, left + w, top + h};
    }

    private float[] startButtonRect()    { return menuButtonRect(getHeight() * 0.55f); }
    private float[] settingsButtonRect() { return menuButtonRect(getHeight() * 0.55f + 150f); }
    private float[] settingsToggleRect() { return menuButtonRect(getHeight() * 0.40f); }
    private float[] settingsBackRect()   { return menuButtonRect(getHeight() * 0.70f); }

    private static boolean inside(float[] r, float x, float y) {
        return x >= r[0] && x <= r[2] && y >= r[1] && y <= r[3];
    }

    private void handleMenuClick(float x, float y) {
        if (inside(startButtonRect(), x, y)) {
            showMenu = false;
            restartRun();
        } else if (inside(settingsButtonRect(), x, y)) {
            showSettings = true;
        }
    }

    private void handleSettingsClick(float x, float y) {
        if (inside(settingsToggleRect(), x, y)) {
            vibrationEnabled = !vibrationEnabled;
            saveUpgrades();
        } else if (inside(settingsBackRect(), x, y)) {
            showSettings = false;
        }
    }

    private void vibrateOnShot(long now) {
        if (!vibrationEnabled || vibrator == null || !vibrator.hasVibrator()) return;
        // Shots can fire many times a second - throttle so it stays a gentle tap, not a buzz
        if (now - lastVibrateTime < 150L) return;
        lastVibrateTime = now;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(15L, 60));
        } else {
            vibrator.vibrate(15L);
        }
    }

    private void handleUpgradeClick(float x, float y) {
        float startY = getHeight() * 0.15f;
        float buttonHeight = 72f;
        float gap = 8f;

        if (y >= startY && y <= startY + buttonHeight) {
            tryUpgrade(healthLevel, upgradeCost(healthLevel), 0);
        } else if (y >= startY + 1 * (buttonHeight + gap) && y <= startY + 2 * (buttonHeight + gap)) {
            tryUpgrade(shieldLevel, upgradeCost(shieldLevel), 1);
        } else if (y >= startY + 2 * (buttonHeight + gap) && y <= startY + 3 * (buttonHeight + gap)) {
            tryUpgrade(attackLevel, upgradeCost(attackLevel), 2);
        } else if (y >= startY + 3 * (buttonHeight + gap) && y <= startY + 4 * (buttonHeight + gap)) {
            tryUpgrade(attackSpeedLevel, upgradeCost(attackSpeedLevel), 3);
        } else if (y >= startY + 4 * (buttonHeight + gap) && y <= startY + 5 * (buttonHeight + gap)) {
            tryUpgrade(projectileSpeedLevel, upgradeCost(projectileSpeedLevel), 4);
        } else if (y >= startY + 5 * (buttonHeight + gap) && y <= startY + 6 * (buttonHeight + gap)) {
            tryUpgrade(shieldRegenLevel, upgradeCost(shieldRegenLevel), 5);
        } else if (y >= startY + 6 * (buttonHeight + gap) && y <= startY + 7 * (buttonHeight + gap)) {
            tryUpgrade(shieldRegenDelayLevel, upgradeCost(shieldRegenDelayLevel), 6);
        } else if (y > getHeight() * 0.85f) {
            showUpgradeScreen = false;
            restartRun();
        }
    }

    private void tryUpgrade(int level, int cost, int type) {
        if (codeBits >= cost && level < 10) {
            codeBits -= cost;
            switch (type) {
                case 0: healthLevel++; break;
                case 1: shieldLevel++; break;
                case 2: attackLevel++; break;
                case 3: attackSpeedLevel++; break;
                case 4: projectileSpeedLevel++; break;
                case 5: shieldRegenLevel++; break;
                case 6: shieldRegenDelayLevel++; break;
            }
            applyUpgrades();
            saveUpgrades();
        }
    }

    private void restartRun() {
        isGameOver = false;
        gameTime = 0f;
        currentHealth = maxHealth;
        currentShield = maxShield;
        enemies.clear();
        projectiles.clear();
        lastAttackTime = System.currentTimeMillis();
        lastDamageTime = 0L;

        // Reset boss timers
        nextMiniBossTime = 30f;
        nextBossTime = 60f;
        lastMiniBossKilled = true;
        miniBossAlive = false;
        bossAlive = false;
    }

    public void update(float deltaTime) {
        if (showMenu || isGameOver || showUpgradeScreen) return;

        gameTime += deltaTime;

        // ===== Shield Regeneration (with delay) =====
        long now = System.currentTimeMillis();
        float timeSinceDamage = (now - lastDamageTime) / 1000f;

        if (currentShield < maxShield && timeSinceDamage >= shieldRegenDelay) {
            currentShield += shieldRegen * deltaTime;
            if (currentShield > maxShield) {
                currentShield = maxShield;
            }
        }

        // ===== Boss / Mini-Boss spawning =====
        handleBossSpawns();

        // Difficulty scaling for normal enemies
        float spawnRate = 1.2f + gameTime * 0.08f;
        float enemySpeed = 80f + gameTime * 6f;
        float enemyHealth = 20f + gameTime * 3.5f;

        if (random.nextFloat() < spawnRate * deltaTime) {
            float roll = random.nextFloat();
            if (roll < 0.15f) {
                spawnTankEnemy(enemySpeed, enemyHealth);
            } else if (roll < 0.35f) {
                spawnRunnerEnemy(enemySpeed, enemyHealth);
            } else {
                spawnNormalEnemy(enemySpeed, enemyHealth);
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
                float damage = e.damage;
                if (currentShield > 0) {
                    float absorbed = Math.min(currentShield, damage);
                    currentShield -= absorbed;
                    damage -= absorbed;
                }
                currentHealth -= damage;
                enemyIt.remove();

                // Track if mini-boss / boss was removed by contact
                if (e.type == Enemy.TYPE_MINI_BOSS) {
                    miniBossAlive = false;
                    // Not killed by player → lastMiniBossKilled stays false
                } else if (e.type == Enemy.TYPE_BOSS) {
                    bossAlive = false;
                }

                lastDamageTime = System.currentTimeMillis();

                if (currentHealth <= 0) {
                    currentHealth = 0f;
                    isGameOver = true;
                    showUpgradeScreen = true;
                    saveUpgrades();
                }
            } else {
                e.x += (dx / dist) * e.speed * deltaTime;
                e.y += (dy / dist) * e.speed * deltaTime;
            }
        }

        // Auto attack
        long attackInterval = (long) (1000f / attackSpeed);
        if (now - lastAttackTime >= attackInterval && !enemies.isEmpty()) {
            Enemy nearest = null;
            float minDistSq = Float.MAX_VALUE;

            for (Enemy e : enemies) {
                float dx = e.x - playerX;
                float dy = e.y - playerY;
                float distSq = dx * dx + dy * dy;
                if (distSq < minDistSq) {
                    minDistSq = distSq;
                    nearest = e;
                }
            }

            if (nearest != null) {
                float dx = nearest.x - playerX;
                float dy = nearest.y - playerY;
                float len = (float) Math.sqrt(dx * dx + dy * dy);

                float speed = projectileSpeed;
                projectiles.add(new Projectile(
                        playerX, playerY,
                        (dx / len) * speed,
                        (dy / len) * speed
                ));
                lastAttackTime = now;
                vibrateOnShot(now);
            }
        }

        // Projectiles
        Iterator<Projectile> projIt = projectiles.iterator();
        while (projIt.hasNext()) {
            Projectile p = projIt.next();
            p.x += p.vx * deltaTime;
            p.y += p.vy * deltaTime;

            if (p.x < -50 || p.x > getWidth() + 50 || p.y < -50 || p.y > getHeight() + 50) {
                projIt.remove();
                continue;
            }

            Enemy hit = null;
            for (Enemy e : enemies) {
                float dx = e.x - p.x;
                float dy = e.y - p.y;
                if (dx * dx + dy * dy < (e.radius + 12f) * (e.radius + 12f)) {
                    hit = e;
                    break;
                }
            }

            if (hit != null) {
                hit.health -= attackDamage;
                projIt.remove();
                if (hit.health <= 0) {
                    // Successfully killed
                    if (hit.type == Enemy.TYPE_MINI_BOSS) {
                        miniBossAlive = false;
                        lastMiniBossKilled = true;
                    } else if (hit.type == Enemy.TYPE_BOSS) {
                        bossAlive = false;
                    }
                    enemies.remove(hit);
                    codeBits += hit.reward;
                }
            }
        }
    }

    private void handleBossSpawns() {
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
        }

        // Mini Boss every 30 seconds, unless a boss took its slot above
        if (gameTime >= nextMiniBossTime) {
            spawnMiniBoss();
            nextMiniBossTime += 30f;
        }
    }

    private void spawnNormalEnemy(float speed, float health) {
        float[] pos = randomEdgePosition();
        float damage = 8f + gameTime * 0.4f;
        int reward = 3 + (int) (gameTime / 15);
        enemies.add(new Enemy(pos[0], pos[1], 28f, speed, health, health, damage, reward, Enemy.TYPE_NORMAL));
    }

    // Large and slow: 3x health, half speed, half contact damage, double reward
    private void spawnTankEnemy(float speed, float health) {
        float[] pos = randomEdgePosition();
        float damage = (8f + gameTime * 0.4f) * 0.5f;
        int reward = 2 * (3 + (int) (gameTime / 15));
        float hp = health * 3f;
        enemies.add(new Enemy(pos[0], pos[1], 44f, speed * 0.5f, hp, hp, damage, reward, Enemy.TYPE_TANK));
    }

    // Small and fast: half health, 1.9x speed, double contact damage
    private void spawnRunnerEnemy(float speed, float health) {
        float[] pos = randomEdgePosition();
        float damage = (8f + gameTime * 0.4f) * 2f;
        int reward = 3 + (int) (gameTime / 15);
        float hp = health * 0.5f;
        enemies.add(new Enemy(pos[0], pos[1], 18f, speed * 1.9f, hp, hp, damage, reward, Enemy.TYPE_RUNNER));
    }

    private void spawnMiniBoss() {
        float[] pos = randomEdgePosition();

        // Stronger than normal enemies
        float health = 120f + gameTime * 8f;
        float speed = 70f + gameTime * 3f;
        float damage = 18f + gameTime * 0.7f;
        int reward = 25 + (int) (gameTime / 8);

        enemies.add(new Enemy(pos[0], pos[1], 42f, speed, health, health, damage, reward, Enemy.TYPE_MINI_BOSS));
        miniBossAlive = true;
        lastMiniBossKilled = false; // must be killed to unlock boss
    }

    private void spawnBoss() {
        float[] pos = randomEdgePosition();

        // Much stronger
        float health = 350f + gameTime * 15f;
        float speed = 55f + gameTime * 2.2f;
        float damage = 30f + gameTime * 1.1f;
        int reward = 80 + (int) (gameTime / 5);

        enemies.add(new Enemy(pos[0], pos[1], 58f, speed, health, health, damage, reward, Enemy.TYPE_BOSS));
        bossAlive = true;
        lastMiniBossKilled = false; // reset for next cycle
    }

    private float[] randomEdgePosition() {
        int side = random.nextInt(4);
        float x, y;
        if (side == 0) {
            x = random.nextFloat() * getWidth();
            y = -50f;
        } else if (side == 1) {
            x = random.nextFloat() * getWidth();
            y = getHeight() + 50f;
        } else if (side == 2) {
            x = -50f;
            y = random.nextFloat() * getHeight();
        } else {
            x = getWidth() + 50f;
            y = random.nextFloat() * getHeight();
        }
        return new float[]{x, y};
    }

    public void drawGame(Canvas canvas) {
        canvas.drawColor(Color.parseColor("#0D1B2A"));

        if (showMenu) {
            if (showSettings) {
                drawSettings(canvas);
            } else {
                drawMenu(canvas);
            }
            return;
        }

        if (showUpgradeScreen) {
            drawUpgradeScreen(canvas);
            return;
        }

        // Player
        canvas.drawCircle(playerX, playerY, playerRadius, playerPaint);
        if (currentShield > 0) {
            canvas.drawCircle(playerX, playerY, playerRadius + 12f, shieldPaint);
        }

        // Enemies
        for (Enemy e : enemies) {
            Paint paint;
            if (e.type == Enemy.TYPE_BOSS) {
                paint = bossPaint;
            } else if (e.type == Enemy.TYPE_MINI_BOSS) {
                paint = miniBossPaint;
            } else if (e.type == Enemy.TYPE_TANK) {
                paint = tankPaint;
            } else if (e.type == Enemy.TYPE_RUNNER) {
                paint = runnerPaint;
            } else {
                paint = enemyPaint;
            }
            canvas.drawCircle(e.x, e.y, e.radius, paint);

            // Health bar
            float barWidth = e.radius * 2.2f;
            float barY = e.y - e.radius - 14;
            canvas.drawRect(e.x - barWidth / 2, barY, e.x - barWidth / 2 + barWidth, barY + 7, barBgPaint);
            canvas.drawRect(e.x - barWidth / 2, barY,
                    e.x - barWidth / 2 + barWidth * (e.health / e.maxHealth),
                    barY + 7, barFgPaint);
        }

        // Projectiles
        for (Projectile p : projectiles) {
            canvas.drawCircle(p.x, p.y, 10f, projectilePaint);
        }

        // UI
        canvas.drawText("HP: " + (int) currentHealth + " / " + (int) maxHealth, 40f, 55f, textPaint);
        canvas.drawText("Shield: " + (int) currentShield + " / " + (int) maxShield, 40f, 100f, textPaint);
        canvas.drawText("Code Bits: " + codeBits, 40f, 145f, textPaint);
        canvas.drawText("Time: " + (int) gameTime + "s", getWidth() - 250f, 55f, textPaint);

        // Boss status indicators
        if (miniBossAlive) {
            smallText.setColor(Color.parseColor("#CE93D8"));
            canvas.drawText("MINI-BOSS ALIVE", getWidth() - 280f, 100f, smallText);
        }
        if (bossAlive) {
            smallText.setColor(Color.parseColor("#FFB74D"));
            canvas.drawText("BOSS ALIVE", getWidth() - 230f, 135f, smallText);
        }
        smallText.setColor(Color.WHITE);

        if (isGameOver) {
            textPaint.setTextSize(70f);
            canvas.drawText("YOU DIED", getWidth() / 2f - 160f, getHeight() / 2f - 40f, textPaint);
            textPaint.setTextSize(40f);
            canvas.drawText("Tap to upgrade & continue", getWidth() / 2f - 230f, getHeight() / 2f + 40f, textPaint);
            textPaint.setTextSize(42f);
        }
    }

    private void drawCenteredText(Canvas canvas, String text, float y, Paint paint) {
        canvas.drawText(text, (getWidth() - paint.measureText(text)) / 2f, y, paint);
    }

    private void drawMenu(Canvas canvas) {
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setColor(Color.parseColor("#00B4D8"));
        title.setTextSize(96f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        drawCenteredText(canvas, "CODE BITS", getHeight() * 0.35f, title);

        smallText.setTextSize(30f);
        drawCenteredText(canvas, "Survive. Auto-attack. Upgrade.", getHeight() * 0.35f + 60f, smallText);

        drawButton(canvas, startButtonRect(), "START GAME");
        drawButton(canvas, settingsButtonRect(), "SETTINGS");
    }

    private void drawButton(Canvas canvas, float[] r, String label) {
        canvas.drawRoundRect(r[0], r[1], r[2], r[3], 22f, 22f, accentPaint);
        textPaint.setTextSize(48f);
        float textY = (r[1] + r[3]) / 2f + textPaint.getTextSize() / 3f;
        drawCenteredText(canvas, label, textY, textPaint);
        textPaint.setTextSize(42f);
    }

    private void drawSettings(Canvas canvas) {
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG);
        title.setColor(Color.parseColor("#00B4D8"));
        title.setTextSize(72f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        drawCenteredText(canvas, "SETTINGS", getHeight() * 0.22f, title);

        drawButton(canvas, settingsToggleRect(), "VIBRATION: " + (vibrationEnabled ? "ON" : "OFF"));
        drawButton(canvas, settingsBackRect(), "BACK");
    }

    private void drawUpgradeScreen(Canvas canvas) {
        canvas.drawColor(Color.parseColor("#0D1B2A"));

        textPaint.setTextSize(48f);
        canvas.drawText("UPGRADE SHOP", getWidth() / 2f - 175f, 70f, textPaint);
        textPaint.setTextSize(34f);
        canvas.drawText("Code Bits: " + codeBits, getWidth() / 2f - 120f, 115f, textPaint);

        float startY = getHeight() * 0.15f;
        float buttonHeight = 72f;
        float gap = 8f;

        drawUpgradeButton(canvas, startY + 0 * (buttonHeight + gap), "HEALTH", healthLevel, "HP: " + (int) maxHealth);
        drawUpgradeButton(canvas, startY + 1 * (buttonHeight + gap), "SHIELD", shieldLevel, "Shield: " + (int) maxShield);
        drawUpgradeButton(canvas, startY + 2 * (buttonHeight + gap), "ATTACK", attackLevel, "DMG: " + (int) attackDamage);
        drawUpgradeButton(canvas, startY + 3 * (buttonHeight + gap), "ATTACK SPEED", attackSpeedLevel, String.format("APS: %.1f", attackSpeed));
        drawUpgradeButton(canvas, startY + 4 * (buttonHeight + gap), "PROJECTILE SPEED", projectileSpeedLevel, "Speed: " + (int) projectileSpeed);
        drawUpgradeButton(canvas, startY + 5 * (buttonHeight + gap), "SHIELD REGEN", shieldRegenLevel, String.format("Regen: %.1f/s", shieldRegen));
        drawUpgradeButton(canvas, startY + 6 * (buttonHeight + gap), "REGEN DELAY", shieldRegenDelayLevel, String.format("Delay: %.2fs", shieldRegenDelay));

        canvas.drawRoundRect(80f, getHeight() * 0.87f, getWidth() - 80f, getHeight() * 0.96f, 22f, 22f, accentPaint);
        textPaint.setTextSize(42f);
        canvas.drawText("START NEXT RUN", getWidth() / 2f - 165f, getHeight() * 0.925f, textPaint);
        textPaint.setTextSize(42f);
    }

    private void drawUpgradeButton(Canvas canvas, float y, String title, int level, String currentValue) {
        canvas.drawRoundRect(50f, y, getWidth() - 50f, y + 72f, 16f, 16f, buttonPaint);
        canvas.drawText(title + "  Lv." + level + " / 10", 80f, y + 30f, smallText);
        String costText = (level < 10) ? "Cost: " + upgradeCost(level) : "MAX";
        canvas.drawText(currentValue + "   |   " + costText, 80f, y + 58f, smallText);
    }

    // ===== Inner classes =====
    public static class Enemy {
        public static final int TYPE_NORMAL = 0;
        public static final int TYPE_MINI_BOSS = 1;
        public static final int TYPE_BOSS = 2;
        public static final int TYPE_TANK = 3;    // large, slow, tanky, low contact damage
        public static final int TYPE_RUNNER = 4;  // small, fast, fragile, high contact damage

        public float x, y;
        public final float radius;
        public final float speed;
        public float health;
        public final float maxHealth;
        public final float damage;
        public final int reward;
        public final int type;

        public Enemy(float x, float y, float radius, float speed, float health, float maxHealth,
                     float damage, int reward, int type) {
            this.x = x;
            this.y = y;
            this.radius = radius;
            this.speed = speed;
            this.health = health;
            this.maxHealth = maxHealth;
            this.damage = damage;
            this.reward = reward;
            this.type = type;
        }
    }

    public static class Projectile {
        public float x, y;
        public final float vx, vy;

        public Projectile(float x, float y, float vx, float vy) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
        }
    }
}
