package com.staffview.gui;

import com.staffview.Config;
import com.staffview.Module;
import com.staffview.StaffViewClient;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.IntConsumer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

/** The menu, with a column layout and a sidebar layout ("Nightglass"). */
public final class ClickGuiScreen extends Screen {
	private enum Focus {
		NONE, SEARCH, PROFILE
	}

	private static final Identifier ROSE = Identifier.of(StaffViewClient.MOD_ID, "textures/gui/background.png");

	// Kept while the game runs, so the menu reopens where it was left.
	private static final Set<String> EXPANDED = new HashSet<>();
	private static Module.Category category = Module.Category.STORAGE;

	/** Small original pixel icons, one per category. */
	private static final String[][] ICONS = {
			{"#######", "#.....#", "#######", "#..#..#", "#.....#", "#######", "......."},
			{"..###..", "..###..", "...#...", ".#####.", "#..#..#", "..#.#..", ".#...#."},
			{"...#...", "..#.#..", ".#...#.", "#..#..#", ".#...#.", "..#.#..", "...#..."},
			{".#####.", "#.....#", "#..#..#", "#.###.#", "#..#..#", "#.....#", ".#####."},
			{".......", "#######", "..##...", ".......", "#######", "....##.", "......."},
	};

	private final Ui ui = new Ui();
	private Ui.Hit dragging;
	private Focus focus = Focus.NONE;
	private String search = "";
	private String profileName = "";
	private String capturingId;
	private IntConsumer capturingSet;
	private boolean closing;
	private long lastFrame;
	private float scroll;
	private final float[] columnScroll = new float[Module.Category.values().length];
	private float maxScroll;
	private final float[] columnMax = new float[Module.Category.values().length];
	private int columnsLeft;
	private float appliedScale = -1;
	private int textureWidth;
	private int textureHeight;

	public ClickGuiScreen() {
		super(Text.literal("StaffView"));
	}

	@Override
	protected void init() {
		lastFrame = System.nanoTime();
		textureWidth = 0;
		client.getResourceManager().getResource(ROSE).ifPresent(resource -> {
			try (DataInputStream in = new DataInputStream(resource.getInputStream())) {
				in.skipNBytes(16);
				textureWidth = in.readInt();
				textureHeight = in.readInt();
			} catch (IOException e) {
				StaffViewClient.LOGGER.warn("Could not read the rose image", e);
			}
		});
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void close() {
		closing = true; // render() closes the screen once the fade has finished
		dragging = null;
	}

	@Override
	public void removed() {
		Config.get().save();
	}

	// ---- used by the settings rows ----

	boolean isCapturing(String id) {
		return id.equals(capturingId);
	}

	void capture(String id, IntConsumer set) {
		capturingId = id;
		capturingSet = set;
		focus = Focus.NONE;
	}

	String profileFieldText() {
		if (focus == Focus.PROFILE) {
			return profileName + "_";
		}
		return profileName.isEmpty() ? "Click to type" : profileName;
	}

	void focusProfileName() {
		focus = Focus.PROFILE;
	}

	void saveProfile() {
		Config.saveProfile(profileName);
		profileName = "";
		focus = Focus.NONE;
	}

	// ---- drawing ----

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		// Drawn in render(), so that it fades with the rest of the menu.
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		long now = System.nanoTime();
		float seconds = Math.min((now - lastFrame) / 1.0e9F, 0.1F);
		lastFrame = now;
		Config config = Config.get();
		ui.begin(context, textRenderer, seconds);

		float open = ui.anim("open", closing ? 0.0F : 1.0F, 0.0F);
		if (closing && open < 0.02F) {
			client.setScreen(null);
			return;
		}
		ui.alpha = open;
		drawBackdrop(context, config);

		double guiScale = client.getWindow().getScaleFactor();
		double pixelsW = width * guiScale;
		double pixelsH = height * guiScale;
		int needW = config.sidebar ? 1060 : 1420;
		int needH = config.sidebar ? 660 : 600;
		if (dragging == null || appliedScale < 0) {
			// Changing size mid-drag would move the scale slider under the mouse.
			double wanted = Math.min(config.guiScale / 100.0, Math.min(pixelsW / needW, pixelsH / needH));
			appliedScale = (float) Math.clamp(Math.floor(wanted * 4.0) / 4.0, 0.5, 2.0);
		}
		ui.scale = appliedScale;
		float unit = (float) (appliedScale / guiScale);
		ui.mouseX = mouseX / unit;
		ui.mouseY = mouseY / unit;
		int screenW = (int) (width / unit);
		int screenH = (int) (height / unit);

		float zoom = 0.96F + 0.04F * open;
		context.getMatrices().pushMatrix();
		context.getMatrices().scale(unit, unit);
		context.getMatrices().translate(screenW / 2.0F, screenH / 2.0F);
		context.getMatrices().scale(zoom, zoom);
		context.getMatrices().translate(-screenW / 2.0F, -screenH / 2.0F);

		List<Entry> entries = Entries.all(this);
		if (config.sidebar) {
			drawSidebar(entries, screenW, screenH);
		} else {
			drawColumns(entries, screenW, screenH);
		}
		context.getMatrices().popMatrix();
	}

	private void drawBackdrop(DrawContext context, Config config) {
		ui.fill(0, 0, width, height, (config.dim * 255 / 100 << 24) | 0x14110F);
		if (!config.rose || textureWidth <= 0 || textureHeight <= 0) {
			return;
		}
		// Contain scaling: the whole flower, never stretched.
		float fit = Math.min((float) width / textureWidth, (float) height / textureHeight);
		int w = Math.round(textureWidth * fit);
		int h = Math.round(textureHeight * fit);
		int tint = ui.fade(((255 - config.dim * 255 / 200) << 24) | 0xFFFFFF);
		context.drawTexture(RenderPipelines.GUI_TEXTURED, ROSE, (width - w) / 2, height - h,
				0.0F, 0.0F, w, h, w, h, w, h, tint);
	}

	private void drawColumns(List<Entry> entries, int screenW, int screenH) {
		Module.Category[] categories = Module.Category.values();
		int columnW = 275;
		int gap = 6;
		columnsLeft = (screenW - categories.length * columnW - (categories.length - 1) * gap) / 2;
		int top = 20;
		int header = 56;
		int visible = screenH - top - header - 16;

		for (Module.Category current : categories) {
			int index = current.ordinal();
			int x = columnsLeft + index * (columnW + gap);
			List<Entry> own = entries.stream().filter(e -> e.category() == current).toList();
			int content = 12;
			for (Entry entry : own) {
				content += 40 + expandedHeight(entry);
			}
			columnMax[index] = Math.max(0, content - visible);
			columnScroll[index] = Math.clamp(columnScroll[index], 0, columnMax[index]);
			float offset = ui.anim("scroll:" + current, columnScroll[index]);
			int body = Math.min(content, visible);

			ui.rect(x, top, columnW, header + body, 7, 0xFF1A1716);
			ui.rect(x, top, columnW, header, 7, 0xFF11100F);
			ui.fill(x, top + header - 7, x + columnW, top + header, 0xFF11100F);
			boolean hot = ui.mouseX >= x && ui.mouseX < x + columnW;
			float glow = ui.anim("column:" + current, hot ? 1.0F : 0.0F);
			ui.text(current.title, Ui.Face.TITLE, x + 18, top + header / 2, Ui.mix(0xFFAEA8A5, Ui.accent(), glow));

			ui.clip(x, top + header, x + columnW, top + header + body);
			int y = top + header + 6 - Math.round(offset);
			for (Entry entry : own) {
				ui.hover(entry.id(), x, y, columnW, 40, 0);
				boolean on = entry.on() != null && entry.on().getAsBoolean();
				float lit = ui.anim("label:" + entry.id(), on || entry.on() == null ? 1.0F : 0.0F);
				ui.text(entry.name(), Ui.Face.ROW, x + 18, y + 20, Ui.mix(0xFF736D6A, 0xFFFFFFFF, lit));
				boolean expanded = EXPANDED.contains(entry.id());
				int rowY = y;
				if (entry.on() == null) {
					ui.arrow(x + columnW - 28, y + 20, expanded);
					ui.hit(x, rowY, columnW, 40, button -> flip(entry), null);
				} else {
					ui.arrow(x + columnW - 78, y + 20, expanded);
					ui.toggle(entry.id(), x + columnW - 56, y + 9, on);
					ui.hit(x, rowY, columnW - 92, 40, button -> {
						if (button == 1) {
							flip(entry);
						} else {
							entry.toggle().run();
						}
					}, null);
					ui.hit(x + columnW - 92, rowY, 30, 40, button -> flip(entry), null);
					ui.hit(x + columnW - 62, rowY, 62, 40, button -> entry.toggle().run(), null);
				}
				y += 40;
				y += drawExpanded(entry, x, y, columnW);
			}
			ui.unclip();
		}
	}

	private void flip(Entry entry) {
		if (!EXPANDED.remove(entry.id())) {
			EXPANDED.add(entry.id());
		}
	}

	private float openAmount(Entry entry) {
		float target = EXPANDED.contains(entry.id()) ? 1.0F : 0.0F;
		return ui.anim("expand:" + entry.id(), target);
	}

	private int expandedHeight(Entry entry) {
		float amount = openAmount(entry);
		if (amount <= 0.0F) {
			return 0;
		}
		int total = 0;
		for (Row row : entry.rows().get()) {
			total += row.height();
		}
		return Math.round(total * amount);
	}

	/** Draws an entry's settings, revealed as far as its animation has got. */
	private int drawExpanded(Entry entry, int x, int y, int w) {
		int shown = expandedHeight(entry);
		if (shown <= 0) {
			return 0;
		}
		ui.clip(x, y, x + w, y + shown);
		int rowY = y;
		for (Row row : entry.rows().get()) {
			row.draw(ui, x, rowY, w);
			rowY += row.height();
		}
		ui.unclip();
		return shown;
	}

	private void drawSidebar(List<Entry> entries, int screenW, int screenH) {
		Config config = Config.get();
		int w = 1040;
		int h = Math.min(640, screenH - 16);
		int left = (screenW - w) / 2;
		int top = (screenH - h) / 2;
		int side = 230;

		ui.rect(left, top, w, h, 16, 0xFF0F1526);
		ui.rect(left, top, side, h, 16, 0xFF0A0F1D);
		ui.fill(left + side - 16, top, left + side, top + h, 0xFF0A0F1D);
		icon(3, left + 22, top + 22, 3, Ui.accent());
		ui.text("Nightglass", Ui.Face.TITLE, left + 54, top + 33, 0xFFFFFFFF);

		int listTop = top + 76;
		float indicator = ui.anim("indicator", category.ordinal() * 46);
		ui.rect(left + 10, listTop + Math.round(indicator), side - 20, 40, 10, 0xFF1B2540);
		ui.rect(left + 10, listTop + Math.round(indicator) + 10, 4, 20, 2, Ui.accent());
		for (Module.Category current : Module.Category.values()) {
			int y = listTop + current.ordinal() * 46;
			boolean selected = current == category && search.isEmpty();
			ui.hover("cat:" + current, left + 10, y, side - 20, 40, 10);
			icon(current.ordinal(), left + 26, y + 13, 2, selected ? Ui.accent() : 0xFF7D89A8);
			ui.text(current.title, Ui.Face.ROW, left + 52, y + 20, selected ? 0xFFFFFFFF : 0xFF9AA5C2);
			String count = Long.toString(entries.stream().filter(e -> e.category() == current).count());
			ui.text(count, Ui.Face.SMALL, left + side - 28 - ui.width(count, Ui.Face.SMALL), y + 20, 0xFF7D89A8);
			ui.hit(left + 10, y, side - 20, 40, button -> {
				category = current;
				search = "";
				focus = Focus.NONE;
				scroll = 0;
			}, null);
		}

		int contentX = left + side + 20;
		int contentW = w - side - 40;
		int searchW = contentW - 100;
		ui.rect(contentX, top + 18, searchW, 40, 10, focus == Focus.SEARCH ? 0xFF222E50 : 0xFF182039);
		String shown = search.isEmpty() && focus != Focus.SEARCH
				? "Search modules" : search + (focus == Focus.SEARCH ? "_" : "");
		ui.text(ui.fit(shown, Ui.Face.ROW, searchW - 28), Ui.Face.ROW, contentX + 14, top + 38,
				search.isEmpty() ? 0xFF7D89A8 : 0xFFFFFFFF);
		ui.hit(contentX, top + 18, searchW, 40, button -> focus = Focus.SEARCH, null);
		viewButton(contentX + searchW + 12, top + 18, false);
		viewButton(contentX + searchW + 58, top + 18, true);

		String query = search.toLowerCase(Locale.ROOT).trim();
		List<Entry> cards = entries.stream().filter(e -> query.isEmpty()
				? e.category() == category
				: (e.name() + " " + e.description()).toLowerCase(Locale.ROOT).contains(query)).toList();

		int columns = config.grid ? 2 : 1;
		int cardW = columns == 2 ? (contentW - 10) / 2 : contentW;
		int viewTop = top + 74;
		int viewH = h - 88;
		int[] heights = new int[columns];
		for (int i = 0; i < cards.size(); i++) {
			heights[i % columns] += 64 + expandedHeight(cards.get(i)) + 10;
		}
		int content = columns == 2 ? Math.max(heights[0], heights[1]) : heights[0];
		maxScroll = Math.max(0, content - viewH);
		scroll = Math.clamp(scroll, 0, maxScroll);
		float offset = ui.anim("scroll:sidebar", scroll);

		ui.clip(contentX, viewTop, contentX + contentW, viewTop + viewH);
		int[] next = new int[columns];
		for (int i = 0; i < cards.size(); i++) {
			Entry entry = cards.get(i);
			int column = i % columns;
			int x = contentX + column * (cardW + 10);
			int y = viewTop + next[column] - Math.round(offset);
			int cardH = 64 + expandedHeight(entry);
			next[column] += cardH + 10;

			ui.rect(x, y, cardW, cardH, 12, 0xFF172038);
			ui.hover("card:" + entry.id(), x, y, cardW, 64, 12);
			boolean expanded = EXPANDED.contains(entry.id());
			int textW = cardW - (entry.on() == null ? 70 : 118);
			ui.text(ui.fit(entry.name(), Ui.Face.ROW, textW), Ui.Face.ROW, x + 16, y + 22, 0xFFFFFFFF);
			ui.text(ui.fit(entry.description(), Ui.Face.SMALL, textW), Ui.Face.SMALL, x + 16, y + 44, 0xFF8B97B5);
			if (entry.on() == null) {
				ui.arrow(x + cardW - 28, y + 32, expanded);
				ui.hit(x, y, cardW, 64, button -> flip(entry), null);
			} else {
				ui.arrow(x + cardW - 80, y + 32, expanded);
				ui.toggle(entry.id(), x + cardW - 54, y + 21, entry.on().getAsBoolean());
				ui.hit(x, y, cardW - 64, 64, button -> flip(entry), null);
				ui.hit(x + cardW - 64, y, 64, 64, button -> entry.toggle().run(), null);
			}
			drawExpanded(entry, x, y + 64, cardW);
		}
		if (cards.isEmpty()) {
			ui.text("No modules match your search", Ui.Face.ROW, contentX + 4, viewTop + 24, 0xFF8B97B5);
		}
		ui.unclip();
	}

	private void viewButton(int x, int y, boolean grid) {
		boolean selected = Config.get().grid == grid;
		ui.rect(x, y, 40, 40, 10, selected ? 0xFF222E50 : 0xFF182039);
		ui.hover("view:" + grid, x, y, 40, 40, 10);
		int color = selected ? Ui.accent() : 0xFF7D89A8;
		for (int i = 0; i < 3; i++) {
			if (grid) {
				if (i < 2) {
					ui.rect(x + 11, y + 11 + i * 10, 8, 8, 2, color);
					ui.rect(x + 21, y + 11 + i * 10, 8, 8, 2, color);
				}
			} else {
				ui.rect(x + 11, y + 12 + i * 7, 18, 3, 1, color);
			}
		}
		ui.hit(x, y, 40, 40, button -> Config.get().grid = grid, null);
	}

	private void icon(int index, int x, int y, int size, int color) {
		String[] rows = ICONS[index];
		for (int row = 0; row < rows.length; row++) {
			for (int col = 0; col < rows[row].length(); col++) {
				if (rows[row].charAt(col) == '#') {
					ui.fill(x + col * size, y + row * size, x + (col + 1) * size, y + (row + 1) * size, color);
				}
			}
		}
	}

	// ---- input ----

	@Override
	public boolean mouseClicked(Click click, boolean doubled) {
		if (closing) {
			return true;
		}
		focus = Focus.NONE;
		// Later areas are drawn on top, so test them first.
		for (int i = ui.hits.size() - 1; i >= 0; i--) {
			Ui.Hit hit = ui.hits.get(i);
			if (!hit.contains(ui.mouseX, ui.mouseY)) {
				continue;
			}
			if (hit.drag() != null) {
				dragging = hit;
				hit.drag().at(ui.mouseX, ui.mouseY);
			} else if (hit.click() != null) {
				hit.click().run(click.button());
			}
			return true;
		}
		return true;
	}

	@Override
	public boolean mouseDragged(Click click, double offsetX, double offsetY) {
		if (dragging != null) {
			dragging.drag().at(ui.mouseX, ui.mouseY);
		}
		return true;
	}

	@Override
	public boolean mouseReleased(Click click) {
		dragging = null;
		return true;
	}

	@Override
	public void mouseMoved(double mouseX, double mouseY) {
		double unit = appliedScale / client.getWindow().getScaleFactor();
		ui.mouseX = mouseX / unit;
		ui.mouseY = mouseY / unit;
		if (dragging != null) {
			dragging.drag().at(ui.mouseX, ui.mouseY);
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		float step = (float) vertical * -48.0F;
		if (Config.get().sidebar) {
			scroll = Math.clamp(scroll + step, 0, maxScroll);
		} else {
			int index = (int) Math.floor((ui.mouseX - columnsLeft) / 281.0);
			if (index >= 0 && index < columnScroll.length) {
				columnScroll[index] = Math.clamp(columnScroll[index] + step, 0, columnMax[index]);
			}
		}
		return true;
	}

	@Override
	public boolean charTyped(CharInput input) {
		if (focus == Focus.NONE || !input.isValidChar()) {
			return false;
		}
		if (focus == Focus.SEARCH && search.length() < 30) {
			search += input.asString();
			scroll = 0;
		} else if (focus == Focus.PROFILE && profileName.length() < 24) {
			profileName += input.asString();
		}
		return true;
	}

	@Override
	public boolean keyPressed(KeyInput input) {
		long window = client.getWindow().getHandle();
		boolean escape = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_ESCAPE) == GLFW.GLFW_PRESS;
		if (capturingId != null) {
			// Escape clears the bind; any other key is assigned.
			int code = -1;
			for (int key = GLFW.GLFW_KEY_SPACE; !escape && code < 0 && key <= GLFW.GLFW_KEY_LAST; key++) {
				if (GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS) {
					code = key;
				}
			}
			if (code >= 0 || escape) {
				capturingSet.accept(code);
				capturingId = null;
			}
			return true;
		}
		if (focus != Focus.NONE) {
			if (escape) {
				focus = Focus.NONE;
			} else if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_BACKSPACE) == GLFW.GLFW_PRESS) {
				if (focus == Focus.SEARCH && !search.isEmpty()) {
					search = search.substring(0, search.length() - 1);
				} else if (focus == Focus.PROFILE && !profileName.isEmpty()) {
					profileName = profileName.substring(0, profileName.length() - 1);
				}
			}
			if (!StaffViewClient.menuKey.matchesKey(input)) {
				return true;
			}
		}
		if (StaffViewClient.menuKey.matchesKey(input)) {
			close();
			return true;
		}
		return super.keyPressed(input);
	}
}
