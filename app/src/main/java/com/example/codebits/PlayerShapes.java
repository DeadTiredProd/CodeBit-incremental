package com.example.codebits;

import android.graphics.Path;

// Player and enemy outline shapes. shapePath is pure geometry: it depends only on its arguments.
final class PlayerShapes {
    static final int PLAYER_SHAPE_CIRCLE = 0, PLAYER_SHAPE_STAR = 1, PLAYER_SHAPE_SQUARE = 2,
            PLAYER_SHAPE_CRESCENT = 3, PLAYER_SHAPE_SPIRAL = 4, PLAYER_SHAPE_COUNT = 5;
    // The outline of a shape, centred on (x, y) with radius r. The spiral is drawn as a line instead.
    static Path shapePath(int shape, float x, float y, float r) {
        Path path = new Path();
        switch (shape) {
            case PLAYER_SHAPE_STAR: {
                for (int i = 0; i < 10; i++) {
                    float rad = (i % 2 == 0) ? r : r * 0.45f;
                    double a = -Math.PI / 2 + i * Math.PI / 5;
                    float px = x + (float) Math.cos(a) * rad;
                    float py = y + (float) Math.sin(a) * rad;
                    if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                }
                path.close();
                return path;
            }
            case PLAYER_SHAPE_SQUARE: {
                float s = r * 0.85f;
                path.addRect(x - s, y - s, x + s, y + s, Path.Direction.CW);
                return path;
            }
            case PLAYER_SHAPE_CRESCENT: {
                Path outer = new Path();
                outer.addCircle(x, y, r, Path.Direction.CW);
                Path inner = new Path();
                inner.addCircle(x + r * 0.45f, y - r * 0.1f, r * 0.85f, Path.Direction.CW);
                outer.op(inner, Path.Op.DIFFERENCE);
                return outer;
            }
            case PLAYER_SHAPE_SPIRAL: {
                // Archimedean spiral, three turns from the centre out to 0.9 r
                int steps = 90;
                for (int i = 0; i <= steps; i++) {
                    float t = i / (float) steps;
                    double a = t * 3.0 * 2.0 * Math.PI;
                    float rad = r * 0.9f * t;
                    float px = x + (float) Math.cos(a) * rad;
                    float py = y + (float) Math.sin(a) * rad;
                    if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
                }
                return path;
            }
            default:
                path.addCircle(x, y, r, Path.Direction.CW);
                return path;
        }
    }
}
