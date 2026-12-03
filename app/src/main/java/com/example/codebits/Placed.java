package com.example.codebits;

// A consumable on the field. Towers use (x, y) as their centre. A wall runs from (x, y) to (x2, y2).
final class Placed {
    final int type;
    float x, y, x2, y2;
    float timeLeft;      // seconds left (towers)
    float strikeTimer;   // seconds until the next zap (lightning tower)
    int kills;           // enemies destroyed so far (wall)
    float size = 1f;     // area / length multiplier, fixed when placed
    float dmgMult = 1f;  // damage multiplier, fixed when placed
    int chainJumps;      // lightning: enemies it can chain to after the first hit
    // Auto Placer only: the tower type it holds, how many it holds, whether it has been fed,
    // and the tower it placed last (re-placed when that one decays)
    int stored = -1;
    boolean fed = false;
    Placed child;

    Placed(int type, float x, float y, float x2, float y2, float timeLeft, float strikeTimer, int kills) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.x2 = x2;
        this.y2 = y2;
        this.timeLeft = timeLeft;
        this.strikeTimer = strikeTimer;
        this.kills = kills;
    }
}
