package com.example.autobar;

import java.util.ArrayList;
import java.util.List;

/** Mencari bar minigame di gambar layar. Java murni, tanpa kelas Minecraft. */
public final class BarDetector {
	public interface Pixels {
		int argb(int x, int y);
	}

	public record Bar(int zoneLeft, int zoneRight, double cursorX, int row) {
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
		Bar mining = findOrange(p, width, height);
		return mining != null ? mining : findBlue(p, width, height);
	}

	// ----- Bar biru (chopping): target = putih + biru terang di sebelahnya -----

	private static boolean near(int c, int r, int g, int b, int tol) {
		return Math.abs(((c >> 16) & 255) - r) <= tol && Math.abs(((c >> 8) & 255) - g) <= tol
				&& Math.abs((c & 255) - b) <= tol;
	}

	private static boolean isBrightBlue(int c) {
		return near(c, 74, 148, 249, 12);
	}

	private static boolean isTargetWhite(int c) {
		return near(c, 235, 243, 252, 5); // bingkai bar (224,235,244) tidak ikut
	}

	private static boolean isPointer(int c) {
		return near(c, 252, 252, 252, 5) || isBrightBlue(c);
	}

	private static Bar findBlue(Pixels p, int width, int height) {
		int x0 = width / 20, x1 = width - x0;
		int yEnd = (int) (height * 0.85);
		int top = -1;
		for (int y = (int) (height * 0.40); y < yEnd; y += STEP) {
			int blue = 0, white = 0;
			for (int x = x0; x < x1; x++) {
				int c = p.argb(x, y);
				if (isBrightBlue(c)) blue++;
				else if (isTargetWhite(c)) white++;
			}
			if (blue >= width / 50 && white >= width / 100) {
				if (top < 0) top = y;
			} else if (top >= 0) {
				Bar bar = checkBlue(p, width, height, top, y - STEP);
				if (bar != null) return bar;
				top = -1;
			}
		}
		return null;
	}

	private static Bar checkBlue(Pixels p, int width, int height, int top, int bottom) {
		int row = (top + bottom) / 2;
		int t = bottom - top + STEP; // tinggi isi bar
		if (t < 6 || t > height / 10) return null;
		int x0 = width / 20, x1 = width - x0;

		boolean[] target = new boolean[width];
		for (int x = x0; x < x1; x++) {
			int c = p.argb(x, row);
			target[x] = isBrightBlue(c) || isTargetWhite(c);
		}
		int[] zone = null;
		for (int[] run : runs(target, t)) { // celah = tertutup garis panah
			if (zone == null || run[1] - run[0] > zone[1] - zone[0]) zone = run;
		}
		if (zone == null || zone[1] - zone[0] < t * 3) return null;

		// Panah: ujung putih/biru yang ada di ATAS dan di BAWAH bar sekaligus.
		boolean[] pointer = new boolean[width];
		for (int x = x0; x < x1; x++) {
			pointer[x] = pointerCount(p, x, top - t * 2, top - t * 3 / 4, height) * STEP >= t / 4.0
					&& pointerCount(p, x, bottom + t * 3 / 4, bottom + t * 9 / 4, height) * STEP >= t / 4.0;
		}
		for (int[] run : runs(pointer, 2)) {
			int w = run[1] - run[0] + 1;
			if (w >= t * 0.3 && w <= t * 2.5) {
				return new Bar(zone[0], zone[1], (run[0] + run[1]) / 2.0, row);
			}
		}
		return null;
	}

	private static int pointerCount(Pixels p, int x, int from, int to, int height) {
		int n = 0;
		for (int y = Math.max(0, from); y < Math.min(height, to); y += STEP) {
			if (isPointer(p.argb(x, y))) n++;
		}
		return n;
	}

	// ----- Bar oren (mining) -----

	private static Bar findOrange(Pixels p, int width, int height) {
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
		return new Bar(best[0], best[1], cursorX, row);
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
