package com.staffview.gui;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** One line of settings inside an expanded module. Both layouts draw the same rows. */
abstract class Row {
	static final int PAD = 16;

	abstract int height();

	abstract void draw(Ui ui, int x, int y, int w);

	static Row toggle(String key, String label, BooleanSupplier value, Runnable flip) {
		return new Row() {
			@Override
			int height() {
				return 34;
			}

			@Override
			void draw(Ui ui, int x, int y, int w) {
				ui.hover(key, x + 4, y, w - 8, 34, 6);
				ui.text(label, Ui.Face.SMALL, x + PAD, y + 17, 0xFFAEA8A5);
				ui.toggle(key, x + w - PAD - 38, y + 6, value.getAsBoolean());
				ui.hit(x, y, w, 34, button -> flip.run(), null);
			}
		};
	}

	static Row slider(String key, String label, int min, int max, IntSupplier value, IntConsumer set) {
		return new Row() {
			@Override
			int height() {
				return 44;
			}

			@Override
			void draw(Ui ui, int x, int y, int w) {
				int current = value.getAsInt();
				String shown = Integer.toString(current);
				ui.text(label, Ui.Face.SMALL, x + PAD, y + 13, 0xFFAEA8A5);
				ui.text(shown, Ui.Face.SMALL, x + w - PAD - ui.width(shown, Ui.Face.SMALL), y + 13, 0xFFFFFFFF);
				int barX = x + PAD;
				int barW = w - PAD * 2;
				float fraction = ui.anim("slider:" + key, (current - min) / (float) (max - min));
				int filled = Math.round(barW * fraction);
				ui.rect(barX, y + 27, barW, 6, 3, 0xFF36302E);
				ui.rect(barX, y + 27, filled, 6, 3, Ui.accent());
				ui.rect(barX + filled - 6, y + 24, 12, 12, 6, 0xFFFFFFFF);
				ui.hit(barX - 6, y + 20, barW + 12, 20, null, (mx, my) -> {
					double t = Math.clamp((mx - barX) / barW, 0.0, 1.0);
					set.accept(min + (int) Math.round(t * (max - min)));
				});
			}
		};
	}

	/** Saturation/brightness square plus a hue bar. */
	static Row picker(String key, String label, IntSupplier rgb, IntConsumer set) {
		// Hue is remembered here so it survives picking black or white.
		float[] hsv = toHsv(rgb.getAsInt());
		return new Row() {
			@Override
			int height() {
				return 142;
			}

			@Override
			void draw(Ui ui, int x, int y, int w) {
				float[] shown = PickerState.sync(key, rgb.getAsInt(), hsv);
				ui.text(label, Ui.Face.SMALL, x + PAD, y + 13, 0xFFAEA8A5);
				ui.rect(x + w - PAD - 28, y + 6, 28, 14, 4, 0xFF000000 | rgb.getAsInt());
				int left = x + PAD;
				int width = w - PAD * 2;
				int top = y + 26;
				int columns = 32;
				for (int i = 0; i < columns; i++) {
					int x1 = left + width * i / columns;
					int x2 = left + width * (i + 1) / columns;
					int colour = 0xFF000000 | fromHsv(shown[0], (i + 0.5F) / columns, 1.0F);
					ui.context.fillGradient(x1, top, x2, top + 84, ui.fade(colour), ui.fade(0xFF000000));
				}
				for (int i = 0; i < 36; i++) {
					int x1 = left + width * i / 36;
					int x2 = left + width * (i + 1) / 36;
					ui.fill(x1, top + 92, x2, top + 104, 0xFF000000 | fromHsv((i + 0.5F) / 36, 1.0F, 1.0F));
				}
				int markX = left + Math.round(shown[1] * width);
				int markY = top + Math.round((1.0F - shown[2]) * 84);
				ui.rect(markX - 5, markY - 5, 10, 10, 5, 0xFFFFFFFF);
				ui.rect(markX - 3, markY - 3, 6, 6, 3, 0xFF000000 | rgb.getAsInt());
				ui.rect(left + Math.round(shown[0] * width) - 3, top + 89, 6, 18, 3, 0xFFFFFFFF);
				ui.hit(left, top, width, 84, null, (mx, my) -> {
					shown[1] = (float) Math.clamp((mx - left) / width, 0.0, 1.0);
					shown[2] = 1.0F - (float) Math.clamp((my - top) / 84.0, 0.0, 1.0);
					set.accept(PickerState.remember(key, fromHsv(shown[0], shown[1], shown[2])));
				});
				ui.hit(left, top + 89, width, 18, null, (mx, my) -> {
					shown[0] = (float) Math.clamp((mx - left) / width, 0.0, 0.999);
					set.accept(PickerState.remember(key, fromHsv(shown[0], shown[1], shown[2])));
				});
			}
		};
	}

	static Row bind(String label, Supplier<String> keyName, BooleanSupplier waiting, Runnable start) {
		return action(label, () -> waiting.getAsBoolean() ? "Press a key…" : keyName.get(), start);
	}

	/** A label on the left and clickable text on the right. */
	static Row action(String label, Supplier<String> value, Runnable run) {
		return new Row() {
			@Override
			int height() {
				return 34;
			}

			@Override
			void draw(Ui ui, int x, int y, int w) {
				ui.hover(label, x + 4, y, w - 8, 34, 6);
				ui.text(label, Ui.Face.SMALL, x + PAD, y + 17, 0xFFAEA8A5);
				String text = ui.fit(value.get(), Ui.Face.SMALL, w / 2);
				ui.text(text, Ui.Face.SMALL, x + w - PAD - ui.width(text, Ui.Face.SMALL), y + 17, Ui.accent());
				ui.hit(x, y, w, 34, button -> run.run(), null);
			}
		};
	}

	static float[] toHsv(int rgb) {
		float r = ((rgb >> 16) & 0xFF) / 255.0F;
		float g = ((rgb >> 8) & 0xFF) / 255.0F;
		float b = (rgb & 0xFF) / 255.0F;
		float max = Math.max(r, Math.max(g, b));
		float range = max - Math.min(r, Math.min(g, b));
		float hue = 0.0F;
		if (range > 0.0F) {
			if (max == r) {
				hue = (g - b) / range;
			} else if (max == g) {
				hue = (b - r) / range + 2.0F;
			} else {
				hue = (r - g) / range + 4.0F;
			}
			hue = (hue / 6.0F + 1.0F) % 1.0F;
		}
		return new float[] {hue, max == 0.0F ? 0.0F : range / max, max};
	}

	static int fromHsv(float h, float s, float v) {
		int result = 0;
		for (int offset : new int[] {5, 3, 1}) {
			float k = (offset + h * 6.0F) % 6.0F;
			float channel = v - v * s * Math.max(0.0F, Math.min(Math.min(k, 4.0F - k), 1.0F));
			result = (result << 8) | Math.round(channel * 255.0F);
		}
		return result;
	}
}
