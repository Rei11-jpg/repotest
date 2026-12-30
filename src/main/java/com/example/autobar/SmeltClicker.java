package com.example.autobar;

/** Smelting: klik berulang supaya panah tetap di area oren. Tiap klik mendorong panah ke kanan. */
public final class SmeltClicker {
    private static final double TARGET = 0.6;     // titik yang dikejar di dalam zona (0 = kiri, 1 = kanan)
    private static final double LOOK_AHEAD = 80;  // ms, supaya berhenti sebelum kelewatan

    private double lastX = -1, velocity;
    private long lastMoveMs, lastClickMs;

    public boolean update(BarDetector.Bar bar, long timeMs, int cps) {
        if (bar == null) {
            reset();
            return false;
        }
        if (lastX < 0) {
            lastX = bar.cursorX();
            lastMoveMs = timeMs;
        } else if (Math.abs(bar.cursorX() - lastX) > 2) {
            velocity = (bar.cursorX() - lastX) / Math.max(1, timeMs - lastMoveMs);
            lastX = bar.cursorX();
            lastMoveMs = timeMs;
        } else if (timeMs - lastMoveMs > 150) {
            velocity = 0;
        }

        double target = bar.zoneLeft() + (bar.zoneRight() - bar.zoneLeft()) * TARGET;
        // Hanya gerak ke kanan yang diprediksi; gerak turun tidak boleh bikin klik tertunda.
        double predicted = bar.cursorX() + Math.max(0, velocity) * LOOK_AHEAD;
        if (predicted >= target || timeMs - lastClickMs < 1000 / cps) return false;
        lastClickMs = timeMs;
        return true;
    }

    public void reset() {
        lastX = -1;
        velocity = 0;
    }
}
