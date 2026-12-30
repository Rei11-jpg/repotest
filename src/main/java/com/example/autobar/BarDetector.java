package com.example.autobar;

import java.util.ArrayList;
import java.util.List;

/** Mencari bar minigame di gambar layar. Java murni, tanpa kelas Minecraft. */
public final class BarDetector {
	public interface Pixels {
		int argb(int x, int y);
	}

	public record Bar(int zoneLeft, int zoneRight, double cursorX) {
	}

	private static final int STEP = 2;

	private static boolean isOrange(int c) {
		int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
		return r > 170 && r < 225 && g > 115 && g < 160 && b < 60;
	}

	private static boolean isCursor(int c) {
		int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
		return r > 160 && g > 175 && b > 185 && b - r >= 8 && b - r < 50;
	}

	public static Bar find(Pixels p, int width, int height) {
		int x0 = width / 20, x1 = width - x0;
		int yEnd = (int) (height * 0.80);
		int minPixels = width / 40;
		int top = -1;
		for (int y = (int) (height * 0.50); y < yEnd; y += STEP) {
			int n = 0;
			for (int x = x0; x < x1; x++) {
				if (isOrange(p.argb(x, y))) n++;
			}
			if (n >= minPixels) {
				if (top < 0) top = y;
			} else if (top >= 0) {
				Bar bar = check(p, width, height, top, y - STEP);
				if (bar != null) return bar;
				top = -1;
			}
		}
		return null;
	}

	private static Bar check(Pixels p, int width, int height, int top, int bottom) {
		int row = (top + bottom) / 2;
		int t = bottom - top + STEP; // tebal garis oren, dipakai sebagai satuan ukuran
		if (t < 6 || t > height / 20) return null;
		int x0 = width / 20, x1 = width - x0;

		boolean[] orange = new boolean[width];
		for (int x = x0; x < x1; x++) orange[x] = isOrange(p.argb(x, row));

		// Posisi kursor: kolom putih kebiruan yang ada di ATAS dan di BAWAH bar sekaligus.
		boolean[] cursor = new boolean[width];
		for (int x = x0; x < x1; x++) {
			cursor[x] = count(p, x, row - t * 7 / 2, row - t, height) * STEP >= t * 0.7
					&& count(p, x, row + t * 3 / 5, row + t * 3, height) * STEP >= t * 0.7;
		}
		double cursorX = -1;
		for (int[] run : runs(cursor, 2)) {
			int w = run[1] - run[0] + 1;
			if (w >= t * 0.3 && w <= t * 2.5) {
				cursorX = (run[0] + run[1]) / 2.0;
				break;
			}
		}
		if (cursorX < 0) return null;

		// Zona oren; celah kecil diisi karena kursor bisa menutupi sebagian zona.
		int[] best = null;
		for (int[] run : runs(orange, t * 3)) {
			if (best == null || run[1] - run[0] > best[1] - best[0]) best = run;
		}
		if (best == null || best[1] - best[0] < t * 4) return null;
		return new Bar(best[0], best[1], cursorX);
	}

	private static int count(Pixels p, int x, int from, int to, int height) {
		int n = 0;
		for (int y = Math.max(0, from); y < Math.min(height, to); y += STEP) {
			if (isCursor(p.argb(x, y))) n++;
		}
		return n;
	}

	private static List<int[]> runs(boolean[] v, int maxGap) {
		List<int[]> out = new ArrayList<>();
		int[] cur = null;
		for (int i = 0; i < v.length; i++) {
			if (!v[i]) continue;
			if (cur != null && i - cur[1] <= maxGap + 1) {
				cur[1] = i;
			} else {
				cur = new int[] {i, i};
				out.add(cur);
			}
		}
		return out;
	}
}
