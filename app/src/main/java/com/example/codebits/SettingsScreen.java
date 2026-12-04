package com.example.codebits;

import android.graphics.Canvas;
import android.graphics.Paint;

import java.util.Locale;

// The SETTINGS screen: button layout, taps and drags, the game speed slider, and drawing.
// The values it shows (vibration, HUD size, aim spin, game speed, updater) are owned by GameView and saved with the
// rest of the progress, so this class reads and writes them through the game reference.
final class SettingsScreen {
    private static final String RESET_WARNING_TEXT =
            "This resets your account to as if it was a fresh install.\n"
            + "All progress will be reset.\n"
            + "All Code Bits will be set to 100, as for a new account.\n"
            + "All upgrades will be reset, and Code Bits spent on them will not be refunded.\n"
            + "All cosmetics will relock.\n"
            + "All high scores will be erased.\n"
            + "This cannot be undone.";

    private final GameView g;
    private final Paint sliderTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint sliderKnobPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    SettingsScreen(GameView game) {
        g = game;
        sliderTrackPaint.setColor(0xFF5A6B80);
        sliderTrackPaint.setStrokeWidth(8f);
        sliderKnobPaint.setColor(0xFFFFFFFF);
    }

    private static boolean inside(float[] r, float x, float y) {
        return GameView.inside(r, x, y);
    }

    // ----- Layout: buttons are spaced in pixels from one top point, so they fit portrait and landscape -----
    // The whole settings layout sits 2 cm higher than before
    float settingsTop() { return g.getHeight() * 0.34f - g.cmToPx(2f); }
    float[] settingsToggleRect()  { return g.menuButtonRect(settingsTop()); }
    float[] settingsReplayRect()  { return g.menuButtonRect(settingsTop() + 150f); }
    float[] settingsHudSizeRect() { return g.menuButtonRect(settingsTop() + 300f); }
    float[] settingsRotateRect()  { return g.menuButtonRect(settingsTop() + 450f); }
    float[] settingsCritRect()    { return g.menuButtonRect(settingsTop() + 600f); }
    float[] settingsDamageRect()  { return g.menuButtonRect(settingsTop() + 750f); }
    float[] gameSpeedSliderRect() { return g.menuButtonRect(settingsTop() + 900f); }
    float[] settingsResetRect()   { return g.menuButtonRect(settingsTop() + 1050f); }
    float[] settingsUpdateRect()  { return g.menuButtonRect(settingsTop() + 1200f); }
    float[] settingsBackRect()    { return g.menuButtonRect(settingsTop() + 1380f); }

    // Reset warning: CONFIRM and CANCEL, drawn below the warning text
    float[] resetConfirmRect()    { return g.wideButtonRect(g.getHeight() * 0.70f); }
    float[] resetCancelRect()     { return g.wideButtonRect(g.getHeight() * 0.70f + 150f); }

    // Every settings button, for the tap highlight (the slider is excluded: it reacts to drags)
    boolean tappedSettingsButton(float x, float y) {
        return inside(settingsResetRect(), x, y) || inside(settingsToggleRect(), x, y)
                || inside(settingsReplayRect(), x, y) || inside(settingsHudSizeRect(), x, y)
                || inside(settingsRotateRect(), x, y) || inside(settingsUpdateRect(), x, y)
                || inside(settingsCritRect(), x, y) || inside(settingsDamageRect(), x, y)
                || inside(settingsBackRect(), x, y);
    }

    // ----- Taps -----
    void handleSettingsClick(float x, float y) {
        if (g.showResetWarning) {
            // The warning takes all touches. Only CONFIRM resets anything.
            if (inside(resetConfirmRect(), x, y)) {
                g.resetAllProgress();
            } else if (inside(resetCancelRect(), x, y)) {
                g.showResetWarning = false;
            }
            return;
        }
        if (inside(settingsResetRect(), x, y)) {
            g.showResetWarning = true;
        } else if (inside(settingsToggleRect(), x, y)) {
            g.vibrationEnabled = !g.vibrationEnabled;
            g.saveUpgrades();
        } else if (inside(settingsReplayRect(), x, y)) {
            g.startTutorial(true);
        } else if (inside(settingsHudSizeRect(), x, y)) {
            g.hudSizeIndex = (g.hudSizeIndex + 1) % GameView.HUD_SIZE_NAMES.length;
            g.saveUpgrades();
        } else if (inside(settingsRotateRect(), x, y)) {
            g.rotateCosmeticsWithAim = !g.rotateCosmeticsWithAim;
            g.saveUpgrades();
        } else if (inside(settingsCritRect(), x, y)) {
            g.critIndicatorOn = !g.critIndicatorOn;
            g.saveUpgrades();
        } else if (inside(settingsDamageRect(), x, y)) {
            // handled on touch-down (drag); nothing to do on release
        } else if (inside(settingsUpdateRect(), x, y)) {
            if (!g.updater.isBusy()) {
                g.updater.start(status -> g.updateStatus = status);
            }
        } else if (inside(gameSpeedSliderRect(), x, y)) {
            // handled on touch-down (drag); nothing to do on release
        } else if (inside(settingsBackRect(), x, y)) {
            // Back returns to whichever menu opened settings: main menu, or still paused
            g.showSettings = false;
        }
    }

    void endSettingsSlider() {
        if (g.settingsSliderDragging || g.damageSliderDragging) {
            g.settingsSliderDragging = false;
            g.damageSliderDragging = false;
            g.saveUpgrades();
        }
    }

    // ----- Damage indicator slider: three notches (OFF, NUMBERS, DOT) -----
    // Sets the notch nearest to screen x, with the same track margins as the game speed slider
    void setDamageModeFromX(float x) {
        float[] r = settingsDamageRect();
        float pad = 60f;
        float t = (x - (r[0] + pad)) / (r[2] - r[0] - 2f * pad);
        int last = GameView.DAMAGE_IND_NAMES.length - 1;
        g.damageIndicatorMode = Math.max(0, Math.min(last, Math.round(t * last)));
    }

    // ----- Game speed slider: five notches, step -2..2, speed = 3^(step/2) -> 0.33x .. 3x -----
    float gameSpeedMultiplier() {
        return (float) Math.pow(3.0, g.gameSpeedStep / 2.0);
    }

    // Sets the notch nearest to screen x (the track sits inside the button, with a margin at each end)
    void setGameSpeedFromX(float x) {
        float[] r = gameSpeedSliderRect();
        float pad = 60f;
        float t = (x - (r[0] + pad)) / (r[2] - r[0] - 2f * pad);
        int s = Math.round(t * 4f) - 2;
        g.gameSpeedStep = Math.max(-2, Math.min(2, s));
    }

    String gameSpeedLabel() {
        float m = gameSpeedMultiplier();
        return String.format(Locale.US, "GAME SPEED  %.2fx", m);
    }

    // ----- Drawing -----
    void drawSettings(Canvas canvas) {
        if (g.showResetWarning) {
            drawResetWarning(canvas);
            return;
        }
        g.drawCenteredText(canvas, "SETTINGS", g.getHeight() * 0.22f - g.cmToPx(2f), g.titlePaint(72f));
        g.drawButton(canvas, settingsResetRect(), "RESET ACCOUNT");

        g.drawButton(canvas, settingsToggleRect(), "VIBRATION: " + (g.vibrationEnabled ? "ON" : "OFF"));
        g.drawButton(canvas, settingsReplayRect(), "REPLAY TUTORIAL");
        g.drawButton(canvas, settingsHudSizeRect(), "HUD SIZE: " + GameView.HUD_SIZE_NAMES[g.hudSizeIndex]);
        g.drawButton(canvas, settingsRotateRect(), "COSMETIC AIM SPIN: " + (g.rotateCosmeticsWithAim ? "ON" : "OFF"));
        g.drawButton(canvas, settingsCritRect(), "CRIT INDICATOR: " + (g.critIndicatorOn ? "ON" : "OFF"));
        // Damage indicator slider: three notches (OFF, NUMBERS, DOT), drawn like the game speed slider
        float[] dr = settingsDamageRect();
        float dx0 = dr[0] + 60f, dx1 = dr[2] - 60f, dTrackY = dr[1] + 90f;
        int last = GameView.DAMAGE_IND_NAMES.length - 1;
        g.smallText.setTextSize(34f);
        g.drawCenteredText(canvas, "DAMAGE INDICATOR  " + GameView.DAMAGE_IND_NAMES[g.damageIndicatorMode], dr[1] + 36f, g.smallText);
        canvas.drawLine(dx0, dTrackY, dx1, dTrackY, sliderTrackPaint);
        for (int i = 0; i <= last; i++) {
            float nx = dx0 + (dx1 - dx0) * i / last;
            canvas.drawLine(nx, dTrackY - 18f, nx, dTrackY + 18f, sliderTrackPaint);
        }
        canvas.drawCircle(dx0 + (dx1 - dx0) * g.damageIndicatorMode / last, dTrackY, 22f, sliderKnobPaint);
        g.drawButton(canvas, settingsUpdateRect(), g.updater.isBusy() ? "CHECKING..." : "UPDATE FROM GITHUB");
        if (!g.updateStatus.isEmpty()) {
            g.smallText.setTextSize(30f);
            g.drawCenteredText(canvas, g.updateStatus, settingsUpdateRect()[3] + 50f, g.smallText);
        }

        // Game speed slider: five notches (step -2..2), knob shows the current one
        float[] sr = gameSpeedSliderRect();
        float sx0 = sr[0] + 60f, sx1 = sr[2] - 60f, trackY = sr[1] + 90f;
        g.smallText.setTextSize(34f);
        g.drawCenteredText(canvas, gameSpeedLabel(), sr[1] + 36f, g.smallText);
        canvas.drawLine(sx0, trackY, sx1, trackY, sliderTrackPaint);
        for (int i = 0; i <= 4; i++) {
            float nx = sx0 + (sx1 - sx0) * i / 4f;
            canvas.drawLine(nx, trackY - 18f, nx, trackY + 18f, sliderTrackPaint);
        }
        canvas.drawCircle(sx0 + (sx1 - sx0) * (g.gameSpeedStep + 2) / 4f, trackY, 22f, sliderKnobPaint);

        g.drawButton(canvas, settingsBackRect(), "BACK");
    }

    // The warning shown before an account reset. Nothing is reset until CONFIRM is tapped.
    private void drawResetWarning(Canvas canvas) {
        g.drawCenteredText(canvas, "RESET ACCOUNT?", g.getHeight() * 0.22f, g.titlePaint(64f));
        g.smallText.setTextSize(34f);
        float y = g.getHeight() * 0.22f + 100f;
        for (String line : g.wrapText(RESET_WARNING_TEXT, g.getWidth() - 160f, g.smallText)) {
            canvas.drawText(line, 80f, y, g.smallText);
            y += 46f;
        }
        g.drawPrimaryButton(canvas, resetConfirmRect(), "YES, RESET EVERYTHING");
        g.drawButton(canvas, resetCancelRect(), "CANCEL");
    }
}
