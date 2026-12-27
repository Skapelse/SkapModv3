package com.staffview.gui;

import java.util.HashMap;
import java.util.Map;

/** Keeps each colour picker's hue stable while its colour is black, white or grey. */
final class PickerState {
	private static final Map<String, float[]> HSV = new HashMap<>();
	private static final Map<String, Integer> RGB = new HashMap<>();

	private PickerState() {
	}

	static float[] sync(String key, int rgb, float[] fallback) {
		Integer known = RGB.get(key);
		if (known == null || known != rgb) {
			HSV.put(key, known == null ? fallback : Row.toHsv(rgb));
			RGB.put(key, rgb);
		}
		return HSV.get(key);
	}

	static int remember(String key, int rgb) {
		RGB.put(key, rgb);
		return rgb;
	}
}
