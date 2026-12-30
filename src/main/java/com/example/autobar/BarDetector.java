package com.example.autobar;

public final class BarDetector {
    public interface Pixels { int argb(int x, int y); }

    // Area layar yang discan (persentase). Ubah kalau bar kamu di luar area ini.
    private static final double X_MIN = 0.02, X_MAX = 0.98, Y_MIN = 0.15, Y_MAX = 0.85;
    private static final int MIN_RUN = 12;   // panjang minimal potongan oranye (piksel)
    private static final int TOLERANCE = 4;  // besarkan kalau sering telat/terlewat

    static boolean isOrange(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return r > 150 && g > 100 && g < 190 && b < 90 && r - g > 25;
    }

    static boolean isArrow(int c) { // putih kebiruan
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return r > 150 && g > 180 && b > 195 && b - r >= 8;
    }

    public record Result(int arrow, int start, int end) {}

    // null kalau bar + panah tidak ada di layar
    public static Result find(int w, int h, Pixels p) {
        int x0 = (int) (w * X_MIN), x1 = (int) (w * X_MAX);
        int y0 = (int) (h * Y_MIN), y1 = (int) (h * Y_MAX);

        // 1. cari baris dengan oranye terbanyak
        int bestY = -1, best = 29, start = 0, end = 0, mid = 0;
        for (int y = y0; y < y1; y++) {
            int total = 0, run = 0, first = -1, last = -1, longest = 0, center = 0;
            for (int x = x0; x <= x1; x++) {
                if (x < x1 && isOrange(p.argb(x, y))) { run++; continue; }
                if (run >= MIN_RUN) {
                    total += run;
                    if (first < 0) first = x - run;
                    last = x - 1;
                    if (run > longest) { longest = run; center = x - run / 2 - 1; }
                }
                run = 0;
            }
            if (total > best) { best = total; bestY = y; start = first; end = last; mid = center; }
        }
        if (bestY < 0) return null;

        // 2. ukur tinggi area oranye (cek 3 kolom, karena satu kolom bisa ketutup panah)
        int top = bestY, bottom = bestY;
        for (int col : new int[]{start, mid, end}) {
            int t = bestY, b = bestY;
            while (t > 0 && isOrangeOrShade(p.argb(col, t - 1))) t--;
            while (b < h - 1 && isOrangeOrShade(p.argb(col, b + 1))) b++;
            if (b - t > bottom - top) { top = t; bottom = b; }
        }
        int bar = bottom - top + 1;
        if (bar < 4) return null;
        // bar asli punya garis hitam panjang di atas dan bawahnya (cegah salah klik)
        if (!hasBlackLine(p, x0, x1, top - bar / 2, top, bar * 8, h)
                || !hasBlackLine(p, x0, x1, bottom, bottom + bar / 2, bar * 8, h)) return null;

        // 3. panah = kolom terang yang menonjol di atas DAN di bawah bar
        long sum = 0;
        int count = 0;
        for (int x = x0; x < x1; x++) {
            if (hasArrow(p, x, top - bar, top - bar / 2, h)
                    && hasArrow(p, x, bottom + bar / 2, bottom + bar, h)) {
                sum += x;
                count++;
            }
        }
        if (count < 3 || count > bar * 2) return null;
        int arrow = (int) (sum / count);
        return new Result(arrow, start - TOLERANCE, end + TOLERANCE);
    }

    private static boolean hasBlackLine(Pixels p, int x0, int x1, int from, int to, int need, int h) {
        for (int y = Math.max(0, from); y <= Math.min(h - 1, to); y++) {
            int run = 0;
            for (int x = x0; x < x1; x++) {
                int c = p.argb(x, y);
                boolean black = (c >> 16 & 255) < 30 && (c >> 8 & 255) < 30 && (c & 255) < 30;
                run = black ? run + 1 : 0;
                if (run >= need) return true;
            }
        }
        return false;
    }

    private static boolean isOrangeOrShade(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return r > 90 && r - b > 60 && g < r;
    }

    private static boolean hasArrow(Pixels p, int x, int from, int to, int h) {
        for (int y = Math.max(0, from); y <= Math.min(h - 1, to); y++) {
            if (isArrow(p.argb(x, y))) return true;
        }
        return false;
    }
}
