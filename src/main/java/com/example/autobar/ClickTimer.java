package com.example.autobar;

/** Memutuskan kapan klik, berdasarkan kecepatan kursor yang diukur langsung. */
public final class ClickTimer {
	private BarDetector.Bar last;
	private long lastMoveMs;
	private double velocity; // piksel per milidetik
	private boolean clicked;
	private long clickedMs;
	private int missingFrames;

	/** @param timeMs waktu gambar diambil; @param aheadMs seberapa jauh ke depan kursor diperkirakan */
	public boolean update(BarDetector.Bar bar, long timeMs, double aheadMs, double margin) {
		if (bar == null) {
			// Bar hilang beberapa frame = ronde selesai, siap untuk ronde berikutnya.
			if (++missingFrames >= 3) reset();
			return false;
		}
		missingFrames = 0;

		if (last == null || Math.abs(bar.zoneLeft() - last.zoneLeft()) > 40
				|| Math.abs(bar.zoneRight() - last.zoneRight()) > 40) {
			reset(); // zona pindah = ronde baru
			last = bar;
			lastMoveMs = timeMs;
			return false;
		}

		double moved = bar.cursorX() - last.cursorX();
		if (Math.abs(moved) > 2) {
			long dt = Math.max(1, timeMs - lastMoveMs);
			double v = moved / dt;
			// Haluskan, kecuali saat pertama atau saat kursor berbalik arah.
			velocity = velocity == 0 || v * velocity < 0 ? v : velocity * 0.5 + v * 0.5;
			last = bar;
			lastMoveMs = timeMs;
		} else if (timeMs - lastMoveMs > 250) {
			velocity = 0;
		}

		// Kalau sudah klik tapi bar masih ada lama, boleh coba lagi.
		if (clicked && timeMs - clickedMs > 600) clicked = false;
		if (clicked || velocity == 0) return false;

		int width = bar.zoneRight() - bar.zoneLeft();
		double lo = bar.zoneLeft() + width * margin;
		double hi = bar.zoneRight() - width * margin;
		double predicted = bar.cursorX() + velocity * aheadMs;
		// Klik kalau perkiraan posisi ada di zona aman, atau panah sudah di zona aman
		// dan belum akan keluar dari zona.
		boolean willBeInside = predicted >= lo && predicted <= hi;
		boolean stillInside = bar.cursorX() >= lo && bar.cursorX() <= hi
				&& predicted >= bar.zoneLeft() && predicted <= bar.zoneRight();
		if (!willBeInside && !stillInside) return false;

		clicked = true;
		clickedMs = timeMs;
		return true;
	}

	public void reset() {
		last = null;
		velocity = 0;
		clicked = false;
	}
}
