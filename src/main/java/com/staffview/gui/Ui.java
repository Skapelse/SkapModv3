package com.staffview.gui;

import com.staffview.Config;
import com.staffview.StaffViewClient;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * Drawing, animation and hit testing. All coordinates are "design units"; the screen
 * scales them so that one unit is exactly {@code scale} real pixels.
 */
final class Ui {
	enum Face {
		ROW("row", 14), TITLE("title", 20), SMALL("small", 11);

		final String id;
		final int capHeight;

		Face(String id, int capHeight) {
			this.id = id;
			this.capHeight = capHeight;
		}
	}

	interface Click {
		void run(int button);
	}

	interface Drag {
		void at(double x, double y);
	}

	record Hit(int x1, int y1, int x2, int y2, Click click, Drag drag) {
		boolean contains(double x, double y) {
			return x >= x1 && x < x2 && y >= y1 && y < y2;
		}
	}

	final List<Hit> hits = new ArrayList<>();
	private final Map<String, Float> animations = new HashMap<>();
	private final Deque<int[]> clips = new ArrayDeque<>();

	DrawContext context;
	TextRenderer textRenderer;
	double mouseX;
	double mouseY;
	/** Real pixels per design unit: a multiple of 0.25, matching a prepared font size. */
	float scale = 1.0F;
	/** Fade of the whole menu, 0 to 1. */
	float alpha = 1.0F;
	private float delta;

	void begin(DrawContext drawContext, TextRenderer renderer, float seconds) {
		context = drawContext;
		textRenderer = renderer;
		delta = seconds;
		hits.clear();
		clips.clear();
	}

	/** Eases a named value towards its target at the same speed at any frame rate. */
	float anim(String key, float target) {
		return anim(key, target, target);
	}

	float anim(String key, float target, float initial) {
		Config config = Config.get();
		float current = animations.getOrDefault(key, initial);
		if (!config.animations) {
			current = target;
		} else {
			current += (target - current) * (float) (1.0 - Math.exp(-config.animationSpeed * delta));
			if (Math.abs(target - current) < 0.002F) {
				current = target;
			}
		}
		animations.put(key, current);
		return current;
	}

	static int accent() {
		return 0xFF000000 | Config.get().accent;
	}

	static int mix(int from, int to, float amount) {
		int result = 0;
		for (int shift = 0; shift <= 24; shift += 8) {
			int a = (from >>> shift) & 0xFF;
			int b = (to >>> shift) & 0xFF;
			result |= Math.round(a + (b - a) * amount) << shift;
		}
		return result;
	}

	int fade(int color) {
		int a = Math.round((color >>> 24) * alpha);
		return (a << 24) | (color & 0xFFFFFF);
	}

	void fill(int x1, int y1, int x2, int y2, int color) {
		context.fill(x1, y1, x2, y2, fade(color));
	}

	/** A filled rounded rectangle with softened edges. */
	void rect(int x, int y, int w, int h, int radius, int color) {
		if (w <= 0 || h <= 0) {
			return;
		}
		int c = fade(color);
		int r = Math.min(radius, Math.min(w, h) / 2);
		int a = c >>> 24;
		for (int row = 0; row < r; row++) {
			double dy = r - row - 0.5;
			double inset = r - Math.sqrt(r * r - dy * dy);
			int solid = (int) Math.ceil(inset);
			int edge = ((int) (a * (solid - inset)) << 24) | (c & 0xFFFFFF);
			for (int line : new int[] {y + row, y + h - row - 1}) {
				context.fill(x + solid, line, x + w - solid, line + 1, c);
				if (solid > 0) {
					context.fill(x + solid - 1, line, x + solid, line + 1, edge);
					context.fill(x + w - solid, line, x + w - solid + 1, line + 1, edge);
				}
			}
		}
		context.fill(x, y + r, x + w, y + h - r, c);
	}

	private Text styled(String value, Face face) {
		Identifier font = Identifier.of(StaffViewClient.MOD_ID, face.id + "_" + Math.round(scale * 100));
		return Text.literal(value).setStyle(Style.EMPTY.withFont(new StyleSpriteSource.Font(font)));
	}

	int width(String value, Face face) {
		return textRenderer.getWidth(styled(value, face));
	}

	/** Draws text vertically centred on {@code centreY}. */
	void text(String value, Face face, int x, int centreY, int color) {
		int faded = fade(color);
		if ((faded >>> 24) < 8) {
			return;
		}
		// Minecraft puts the baseline 7 units below the y it is given.
		int y = centreY + face.capHeight / 2 - 7;
		context.drawText(textRenderer, styled(value, face), x, y, faded, false);
	}

	/** Shortens text with an ellipsis so it fits the given width. */
	String fit(String value, Face face, int maxWidth) {
		if (width(value, face) <= maxWidth) {
			return value;
		}
		String shortened = value;
		while (!shortened.isEmpty() && width(shortened + "…", face) > maxWidth) {
			shortened = shortened.substring(0, shortened.length() - 1);
		}
		return shortened + "…";
	}

	void clip(int x1, int y1, int x2, int y2) {
		int[] previous = clips.peek();
		int[] next = previous == null ? new int[] {x1, y1, x2, y2} : new int[] {
				Math.max(x1, previous[0]), Math.max(y1, previous[1]),
				Math.min(x2, previous[2]), Math.min(y2, previous[3])};
		clips.push(next);
		context.enableScissor(x1, y1, x2, y2);
	}

	void unclip() {
		clips.pop();
		context.disableScissor();
	}

	/** Registers a clickable area, trimmed to whatever is currently visible. */
	void hit(int x, int y, int w, int h, Click click, Drag drag) {
		int x1 = x;
		int y1 = y;
		int x2 = x + w;
		int y2 = y + h;
		int[] clip = clips.peek();
		if (clip != null) {
			x1 = Math.max(x1, clip[0]);
			y1 = Math.max(y1, clip[1]);
			x2 = Math.min(x2, clip[2]);
			y2 = Math.min(y2, clip[3]);
		}
		if (x2 > x1 && y2 > y1) {
			hits.add(new Hit(x1, y1, x2, y2, click, drag));
		}
	}

	boolean hovered(int x, int y, int w, int h) {
		int[] clip = clips.peek();
		boolean visible = clip == null
				|| (mouseX >= clip[0] && mouseX < clip[2] && mouseY >= clip[1] && mouseY < clip[3]);
		return visible && mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
	}

	/** Highlight that fades in while the mouse is over an area. */
	void hover(String key, int x, int y, int w, int h, int radius) {
		float amount = anim("hover:" + key, hovered(x, y, w, h) ? 1.0F : 0.0F, 0.0F);
		if (amount > 0.01F) {
			rect(x, y, w, h, radius, (Math.round(18 * amount) << 24) | 0xFFFFFF);
		}
	}

	/** A pill switch whose knob slides between the two ends. */
	void toggle(String key, int x, int y, boolean on) {
		float t = anim("toggle:" + key, on ? 1.0F : 0.0F);
		rect(x, y, 38, 22, 11, mix(0xFF36302E, accent(), t));
		rect(x + 3 + Math.round(16 * t), y + 3, 16, 16, 8, mix(0xFFAAA5A2, 0xFF1A1716, t));
	}

	/** Triangle that points down when closed and up when open. */
	void arrow(int centreX, int centreY, boolean open) {
		for (int i = 0; i < 6; i++) {
			int half = open ? i + 1 : 6 - i;
			fill(centreX - half, centreY - 3 + i, centreX + half, centreY - 2 + i, 0xFFAEA8A5);
		}
	}
}
