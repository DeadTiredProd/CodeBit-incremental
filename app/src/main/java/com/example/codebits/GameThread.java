package com.example.codebits;

import android.graphics.Canvas;
import android.view.SurfaceHolder;

public class GameThread extends Thread {

    private final SurfaceHolder surfaceHolder;
    private final GameView gameView;
    private volatile boolean running = false;
    private long lastTime = System.nanoTime();

    public GameThread(SurfaceHolder surfaceHolder, GameView gameView) {
        this.surfaceHolder = surfaceHolder;
        this.gameView = gameView;
    }

    public void setRunning(boolean running) {
        this.running = running;
    }

    @Override
    public void run() {
        lastTime = System.nanoTime();
        while (running) {
            Canvas canvas = null;
            try {
                canvas = surfaceHolder.lockCanvas();
                if (canvas == null) {
                    // Surface not available (e.g. app in background) – wait a little, don't spin
                    Thread.sleep(16);
                    continue;
                }
                synchronized (surfaceHolder) {
                    long now = System.nanoTime();
                    float deltaTime = Math.min((now - lastTime) / 1_000_000_000f, 0.05f);
                    lastTime = now;

                    gameView.update(deltaTime);
                    gameView.drawGame(canvas);
                }
            } catch (InterruptedException e) {
                break;
            } catch (RuntimeException e) {
                // Never let a drawing/surface error kill the process
                e.printStackTrace();
            } finally {
                if (canvas != null) {
                    try {
                        surfaceHolder.unlockCanvasAndPost(canvas);
                    } catch (RuntimeException e) {
                        e.printStackTrace();
                    }
                }
            }
        }
    }
}
