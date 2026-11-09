package com.cursedtech.state;

import java.util.Arrays;

public class PlayerState {
    public float energy;
    public final int[] cooldowns = new int[8];
    public int lock;
    public int passiveTimer;
    public int syncTimer;
    /** Ticks until the player may switch character again. Not cleared by reset(). */
    public int switchCooldown;

    public void reset(float energy) {
        this.energy = energy;
        Arrays.fill(cooldowns, 0);
        lock = 0;
    }
}
