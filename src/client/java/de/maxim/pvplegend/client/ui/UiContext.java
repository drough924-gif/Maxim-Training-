package de.maxim.pvplegend.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import de.maxim.pvplegend.client.data.Config;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringUtil;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

/**
 * A small immediate-mode UI: widgets are drawn and registered in one call every frame. Clicks are matched against
 * the regions of the last frame (topmost first), so what reacts is exactly what was visible. Hover and selection
 * changes are animated per widget id.
 */
public final class UiContext {
	public enum Kind {
		PRIMARY,
		SECONDARY,
		GHOST,
		DANGER
	}

	public interface DragHandler {
		void drag(double x, double y);
	}

	public interface FloatConsumer {
		void accept(float value);
	}

	private enum Type {
		CLICK,
		DRAG,
		HOVER,
		SCROLL,
		TEXT
	}

	private record Hit(String id, int x0, int y0, int x1, int y1, Type type, @Nullable Runnable click, @Nullable DragHandler drag) {
		boolean contains(double x, double y) {
			return x >= this.x0 && x < this.x1 && y >= this.y0 && y < this.y1;
		}
	}

	private static final class Scroll {
		float current;
		float target;
		int content;
		int viewport;

		int max() {
			return Math.max(0, this.content - this.viewport);
		}
	}

	private @Nullable GuiGraphicsExtractor g;
	private int mouseX;
	private int mouseY;
	private long now;
	private long lastFrame;
	private float dt;
	private List<Hit> hits = new ArrayList<>();
	private List<Hit> frame = new ArrayList<>();
	private @Nullable String hovered;
	private @Nullable String pressed;
	private @Nullable String dragging;
	private final Map<String, Float> anims = new HashMap<>();
	private final Map<String, Scroll> scrolls = new HashMap<>();
	private final ArrayDeque<int[]> clips = new ArrayDeque<>();
	private @Nullable String tooltip;
	private boolean rendering;
	private @Nullable String focused;
	private final Map<String, StringBuilder> texts = new HashMap<>();
	private final Map<String, Consumer<String>> textListeners = new HashMap<>();
	private final Map<String, Integer> textLimits = new HashMap<>();
	private long caretBlink;

	// ------------------------------------------------------------------------------------------------------------
	// Frame
	// ------------------------------------------------------------------------------------------------------------

	public void begin(GuiGraphicsExtractor graphics) {
		this.g = graphics;
		this.mouseX = graphics.mouseX();
		this.mouseY = graphics.mouseY();
		this.now = Util.getMillis();
		this.dt = this.lastFrame == 0L ? 0.0F : Math.min(0.1F, (this.now - this.lastFrame) / 1000.0F);
		this.lastFrame = this.now;
		this.hovered = null;
		for (int i = this.hits.size() - 1; i >= 0; i--) {
			Hit hit = this.hits.get(i);
			if (hit.type != Type.SCROLL && hit.contains(this.mouseX, this.mouseY)) {
				this.hovered = hit.id;
				break;
			}
		}
		this.frame.clear();
		this.clips.clear();
		this.tooltip = null;
		this.rendering = true;
	}

	public void end() {
		while (!this.clips.isEmpty()) {
			this.popClip();
		}
		if (this.tooltip != null) {
			this.drawTooltip(this.tooltip);
		}
		List<Hit> swap = this.hits;
		this.hits = this.frame;
		this.frame = swap;
		this.rendering = false;
	}

	public GuiGraphicsExtractor g() {
		if (this.g == null) {
			throw new IllegalStateException("UiContext used outside of a frame");
		}
		return this.g;
	}

	public int mouseX() {
		return this.mouseX;
	}

	public int mouseY() {
		return this.mouseY;
	}

	/** Seconds since the last frame (0 on the first one). */
	public float dt() {
		return this.dt;
	}

	public long now() {
		return this.now;
	}

	// ------------------------------------------------------------------------------------------------------------
	// Animation
	// ------------------------------------------------------------------------------------------------------------

	/** A value that follows {@code target} smoothly; jumps to it the first time. */
	public float anim(String id, float target, float speed) {
		Float current = this.anims.get(id);
		float value = current == null ? target : Anim.approach(current, target, speed, this.dt);
		if (Math.abs(value - target) < 0.001F) {
			value = target;
		}
		this.anims.put(id, value);
		return value;
	}

	/** Like {@link #anim} but starts at {@code from} the first time. */
	public float animFrom(String id, float from, float target, float speed) {
		if (!this.anims.containsKey(id)) {
			this.anims.put(id, from);
		}
		return this.anim(id, target, speed);
	}

	public void resetAnim(String prefix) {
		this.anims.keySet().removeIf(key -> key.startsWith(prefix));
	}

	public float hoverAnim(String id) {
		return this.anim(id + "#hover", this.isHovered(id) ? 1.0F : 0.0F, 16.0F);
	}

	// ------------------------------------------------------------------------------------------------------------
	// Regions
	// ------------------------------------------------------------------------------------------------------------

	public boolean isHovered(String id) {
		return id.equals(this.hovered);
	}

	public boolean isPressed(String id) {
		return id.equals(this.pressed);
	}

	/** Registers a region that only takes hover (it blocks clicks on what lies below). */
	public boolean hover(String id, int x, int y, int w, int h) {
		return this.register(id, x, y, w, h, Type.HOVER, null, null);
	}

	public boolean clickable(String id, int x, int y, int w, int h, Runnable action) {
		return this.register(id, x, y, w, h, Type.CLICK, action, null);
	}

	public boolean draggable(String id, int x, int y, int w, int h, DragHandler handler) {
		return this.register(id, x, y, w, h, Type.DRAG, null, handler);
	}

	private boolean register(String id, int x, int y, int w, int h, Type type, @Nullable Runnable click, @Nullable DragHandler drag) {
		int x0 = x;
		int y0 = y;
		int x1 = x + w;
		int y1 = y + h;
		int[] clip = this.clips.peek();
		if (clip != null) {
			x0 = Math.max(x0, clip[0]);
			y0 = Math.max(y0, clip[1]);
			x1 = Math.min(x1, clip[2]);
			y1 = Math.min(y1, clip[3]);
		}
		if (x1 <= x0 || y1 <= y0) {
			return false;
		}
		this.frame.add(new Hit(id, x0, y0, x1, y1, type, click, drag));
		return id.equals(this.hovered) && this.mouseX >= x0 && this.mouseX < x1 && this.mouseY >= y0 && this.mouseY < y1;
	}

	public void pushClip(int x0, int y0, int x1, int y1) {
		int[] top = this.clips.peek();
		int[] rect = top == null ? new int[] {x0, y0, x1, y1}
				: new int[] {Math.max(x0, top[0]), Math.max(y0, top[1]), Math.min(x1, top[2]), Math.min(y1, top[3])};
		this.clips.push(rect);
		this.g().enableScissor(x0, y0, x1, y1);
	}

	public void popClip() {
		this.clips.pop();
		this.g().disableScissor();
	}

	/** True if a rectangle is at least partly inside the current clip (skip drawing otherwise). */
	public boolean visible(int x, int y, int w, int h) {
		int[] clip = this.clips.peek();
		return clip == null || x < clip[2] && x + w > clip[0] && y < clip[3] && y + h > clip[1];
	}

	// ------------------------------------------------------------------------------------------------------------
	// Events (called by the screen)
	// ------------------------------------------------------------------------------------------------------------

	/** Left clicks only; {@code left} is {@code MouseButtonEvent.isLeftMouse()} (button numbers follow SDL in 26.x). */
	public boolean mouseClicked(double x, double y, boolean left) {
		if (!left || this.rendering) {
			return false;
		}
		String wasFocused = this.focused;
		this.focused = null;
		for (int i = this.hits.size() - 1; i >= 0; i--) {
			Hit hit = this.hits.get(i);
			if (hit.type == Type.SCROLL || !hit.contains(x, y)) {
				continue;
			}
			this.pressed = hit.id;
			if (hit.type == Type.TEXT) {
				this.focused = hit.id;
				this.caretBlink = Util.getMillis();
				if (!hit.id.equals(wasFocused)) {
					click();
				}
			} else if (hit.type == Type.CLICK && hit.click != null) {
				click();
				hit.click.run();
			} else if (hit.type == Type.DRAG && hit.drag != null) {
				this.dragging = hit.id;
				hit.drag.drag(x, y);
			}
			return true;
		}
		return false;
	}

	public boolean mouseDragged(double x, double y) {
		if (this.dragging == null) {
			return false;
		}
		for (Hit hit : this.hits) {
			if (hit.id.equals(this.dragging) && hit.drag != null) {
				hit.drag.drag(x, y);
				return true;
			}
		}
		return false;
	}

	public boolean mouseReleased() {
		boolean wasDragging = this.dragging != null;
		this.pressed = null;
		this.dragging = null;
		return wasDragging;
	}

	public boolean mouseScrolled(double x, double y, double amount) {
		for (int i = this.hits.size() - 1; i >= 0; i--) {
			Hit hit = this.hits.get(i);
			if (hit.type != Type.SCROLL || !hit.contains(x, y)) {
				continue;
			}
			Scroll scroll = this.scrolls.get(hit.id);
			if (scroll != null && scroll.max() > 0) {
				float before = scroll.target;
				scroll.target = Math.clamp(scroll.target - (float) amount * 30.0F, 0.0F, scroll.max());
				if (scroll.target != before) {
					return true;
				}
			}
		}
		return false;
	}

	/** Whether a text field has the keyboard (the screen should then not use keys as shortcuts). */
	public boolean typing() {
		return this.focused != null;
	}

	public void unfocus() {
		this.focused = null;
	}

	/** Typed characters go to the focused text field. */
	public boolean charTyped(int codepoint) {
		if (this.focused == null || !StringUtil.isAllowedChatCharacter(codepoint)) {
			return false;
		}
		StringBuilder text = this.texts.get(this.focused);
		if (text == null) {
			return false;
		}
		int limit = this.textLimits.getOrDefault(this.focused, 32);
		if (text.length() < limit) {
			text.appendCodePoint(codepoint);
			this.textChanged();
		}
		return true;
	}

	/** Editing keys for the focused text field: backspace, enter and escape. */
	public boolean textKey(int key) {
		if (this.focused == null) {
			return false;
		}
		StringBuilder text = this.texts.get(this.focused);
		if (key == InputConstants.KEY_BACKSPACE) {
			if (text != null && !text.isEmpty()) {
				text.deleteCharAt(text.length() - 1);
				this.textChanged();
			}
			return true;
		}
		if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER
				|| key == InputConstants.KEY_ESCAPE) {
			this.focused = null;
			return true;
		}
		return true;
	}

	private void textChanged() {
		this.caretBlink = Util.getMillis();
		if (this.focused == null) {
			return;
		}
		Consumer<String> listener = this.textListeners.get(this.focused);
		StringBuilder text = this.texts.get(this.focused);
		if (listener != null && text != null) {
			listener.accept(text.toString());
		}
	}

	public static void click() {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F, 0.18F));
	}

	// ------------------------------------------------------------------------------------------------------------
	// Scrolling
	// ------------------------------------------------------------------------------------------------------------

	/** Starts a scroll area and returns the current scroll offset (subtract it from content y). */
	public int beginScroll(String id, int x, int y, int w, int h) {
		Scroll scroll = this.scrolls.computeIfAbsent(id, key -> new Scroll());
		scroll.viewport = h;
		scroll.target = Math.clamp(scroll.target, 0.0F, scroll.max());
		scroll.current = Anim.approach(scroll.current, scroll.target, 20.0F, this.dt);
		if (Math.abs(scroll.current - scroll.target) < 0.25F) {
			scroll.current = scroll.target;
		}
		this.register(id, x, y, w, h, Type.SCROLL, null, null);
		this.pushClip(x, y, x + w, y + h);
		return Math.round(scroll.current);
	}

	/** Ends a scroll area; {@code contentHeight} is how tall the content turned out to be. */
	public void endScroll(String id, int x, int y, int w, int h, int contentHeight) {
		this.popClip();
		Scroll scroll = this.scrolls.get(id);
		if (scroll == null) {
			return;
		}
		scroll.content = contentHeight;
		int max = scroll.max();
		if (max <= 0) {
			return;
		}
		int trackX = x + w - 3;
		int thumbH = Math.max(18, h * h / contentHeight);
		int thumbY = y + Math.round((h - thumbH) * (scroll.current / max));
		String barId = id + "#bar";
		boolean hot = this.draggable(barId, trackX - 3, y, 8, h, (mx, my) -> {
			float t = (float) ((my - y - thumbH / 2.0) / Math.max(1, h - thumbH));
			scroll.target = Math.clamp(t, 0.0F, 1.0F) * max;
			scroll.current = scroll.target;
		});
		float alpha = this.anim(barId + "#a", hot || barId.equals(this.dragging) ? 0.9F : 0.45F, 12.0F);
		Ui.round(this.g(), trackX, thumbY, 2, thumbH, 1, Theme.alpha(Theme.MUTED, alpha));
	}

	public void scrollTo(String id, float offset) {
		Scroll scroll = this.scrolls.get(id);
		if (scroll != null) {
			scroll.target = offset;
		}
	}

	public void resetScroll(String id) {
		Scroll scroll = this.scrolls.get(id);
		if (scroll != null) {
			scroll.target = 0.0F;
			scroll.current = 0.0F;
		}
	}

	// ------------------------------------------------------------------------------------------------------------
	// Widgets
	// ------------------------------------------------------------------------------------------------------------

	public boolean button(String id, int x, int y, int w, int h, String label, Kind kind, Runnable action) {
		return this.button(id, x, y, w, h, label, kind, null, true, action);
	}

	/** A button. Returns whether it is hovered. */
	public boolean button(String id, int x, int y, int w, int h, String label, Kind kind, @Nullable String icon, boolean enabled,
			Runnable action) {
		GuiGraphicsExtractor g = this.g();
		boolean hot = enabled && this.clickable(id, x, y, w, h, action);
		float hover = enabled ? this.hoverAnim(id) : 0.0F;
		boolean down = enabled && this.isPressed(id) && hot;
		int fill;
		int text;
		int outline = 0;
		switch (kind) {
			case PRIMARY -> {
				fill = Theme.mix(Theme.VIOLET_DEEP, Theme.VIOLET, hover * 0.6F);
				text = 0xFFFFFFFF;
			}
			case SECONDARY -> {
				fill = Theme.mix(Theme.RAISED, Theme.HOVER, hover);
				text = Theme.TEXT;
				outline = Theme.alpha(Theme.LINE, 0.9F);
			}
			case GHOST -> {
				fill = Theme.alpha(Theme.HOVER, hover);
				text = Theme.mix(Theme.MUTED, Theme.TEXT, hover);
			}
			default -> {
				fill = Theme.alpha(Theme.RED, 0.16F + 0.16F * hover);
				text = Theme.mix(Theme.RED, 0xFFFFD4D9, hover * 0.7F);
			}
		}
		if (down) {
			fill = Theme.mix(fill, 0xFF000000, 0.18F);
		}
		if (!enabled) {
			fill = Theme.alpha(fill, 0.4F);
			text = Theme.FAINT;
			outline = Theme.alpha(outline, 0.4F);
		}
		int radius = Math.min(6, h / 2);
		Ui.round(g, x, y, w, h, radius, fill);
		if (outline != 0) {
			Ui.outline(g, x, y, w, h, radius, outline);
		}
		int iconSize = icon == null ? 0 : Math.min(10, h - 8);
		int gap = icon == null || label.isEmpty() ? 0 : 5;
		String shown = Ui.ellipsize(UiFont.STRONG, label, w - 12 - iconSize - gap);
		int total = UiFont.STRONG.width(shown) + iconSize + gap;
		int cx = x + (w - total) / 2;
		if (icon != null) {
			Ui.icon(g, icon, cx, y + (h - iconSize) / 2, iconSize, text);
			cx += iconSize + gap;
		}
		if (!shown.isEmpty()) {
			Ui.text(g, UiFont.STRONG, shown, cx, y + (h - UiFont.STRONG.height() + 1) / 2, text);
		}
		return hot;
	}

	/** A square icon-only button with a tooltip. */
	public boolean iconButton(String id, int x, int y, int size, String icon, String tooltip, int color, Runnable action) {
		GuiGraphicsExtractor g = this.g();
		boolean hot = this.clickable(id, x, y, size, size, action);
		float hover = this.hoverAnim(id);
		Ui.round(g, x, y, size, size, Math.min(6, size / 2), Theme.alpha(Theme.HOVER, hover));
		int iconSize = Math.max(8, size - 10);
		Ui.icon(g, icon, x + (size - iconSize) / 2, y + (size - iconSize) / 2, iconSize, Theme.mix(color, Theme.TEXT, hover * 0.5F));
		if (hot && !tooltip.isEmpty()) {
			this.tooltip(tooltip);
		}
		return hot;
	}

	/**
	 * A row of options with an animated selection pill.
	 *
	 * @param colors optional color per option for the selected pill (e.g. difficulty colors), or null for violet
	 */
	public void segmented(String id, int x, int y, int w, int h, String[] labels, int selected, int @Nullable [] colors,
			IntConsumer onSelect) {
		GuiGraphicsExtractor g = this.g();
		int n = labels.length;
		Ui.round(g, x, y, w, h, Math.min(7, h / 2), Theme.alpha(Theme.BG, 0.9F));
		Ui.outline(g, x, y, w, h, Math.min(7, h / 2), Theme.alpha(Theme.LINE, 0.6F));
		float segment = (w - 4) / (float) n;
		int index = Math.clamp(selected, 0, n - 1);
		float pillX = this.anim(id + "#pill", index * segment, 20.0F);
		int color = colors == null ? Theme.VIOLET_DEEP : colors[index];
		float colorT = this.anim(id + "#pillc", index, 20.0F);
		if (colors != null) {
			int lo = (int) Math.floor(colorT);
			int hi = Math.min(n - 1, lo + 1);
			color = Theme.mix(colors[Math.clamp(lo, 0, n - 1)], colors[hi], colorT - lo);
		}
		Ui.round(g, x + 2 + Math.round(pillX), y + 2, Math.round(segment), h - 4, Math.min(5, (h - 4) / 2), color);
		for (int i = 0; i < n; i++) {
			int sx = x + 2 + Math.round(i * segment);
			int sw = Math.round((i + 1) * segment) - Math.round(i * segment);
			final int choice = i;
			boolean hot = this.clickable(id + "#" + i, sx, y, sw, h, () -> onSelect.accept(choice));
			int text = i == index ? 0xFFFFFFFF : hot ? Theme.TEXT : Theme.MUTED;
			String label = Ui.ellipsize(UiFont.STRONG, labels[i], sw - 6);
			Ui.textCentered(g, UiFont.STRONG, label, sx + sw / 2, y + (h - UiFont.STRONG.height() + 1) / 2, text);
		}
	}

	/** On/off switch, 22 × 12. */
	public void toggle(String id, int x, int y, boolean on, Runnable flip) {
		GuiGraphicsExtractor g = this.g();
		float t = this.anim(id + "#t", on ? 1.0F : 0.0F, 18.0F);
		boolean hot = this.clickable(id, x - 3, y - 3, 28, 18, flip);
		Ui.round(g, x, y, 22, 12, 6, Theme.mix(hot ? Theme.HOVER : Theme.LINE, Theme.VIOLET, t));
		int knob = x + 2 + Math.round(t * 10.0F);
		Ui.circle(g, knob + 4, y + 6, 4, 0xFFFFFFFF);
	}

	/** − value + with a fixed width. */
	public void stepper(String id, int x, int y, int w, int h, String value, boolean canMinus, boolean canPlus, Runnable minus,
			Runnable plus) {
		GuiGraphicsExtractor g = this.g();
		Ui.round(g, x, y, w, h, Math.min(6, h / 2), Theme.alpha(Theme.BG, 0.9F));
		Ui.outline(g, x, y, w, h, Math.min(6, h / 2), Theme.alpha(Theme.LINE, 0.6F));
		this.stepperButton(id + "#minus", x + 2, y + 2, h - 4, "−", canMinus, minus);
		this.stepperButton(id + "#plus", x + w - h + 2, y + 2, h - 4, "+", canPlus, plus);
		String shown = Ui.ellipsize(UiFont.STRONG, value, w - h * 2 - 4);
		Ui.textCentered(g, UiFont.STRONG, shown, x + w / 2, y + (h - UiFont.STRONG.height() + 1) / 2, Theme.TEXT);
	}

	private void stepperButton(String id, int x, int y, int size, String glyph, boolean enabled, Runnable action) {
		GuiGraphicsExtractor g = this.g();
		boolean hot = enabled && this.clickable(id, x, y, size, size, action);
		float hover = enabled ? this.hoverAnim(id) : 0.0F;
		Ui.round(g, x, y, size, size, Math.min(5, size / 2), Theme.alpha(Theme.HOVER, 0.35F + 0.65F * hover));
		int color = !enabled ? Theme.FAINT : hot ? Theme.TEXT : Theme.MUTED;
		Ui.textCentered(g, UiFont.BOLD, glyph, x + size / 2 + 1, y + (size - UiFont.BOLD.height() + 1) / 2, color);
	}

	/** Horizontal slider for 0..1. */
	public void slider(String id, int x, int y, int w, float value, int accent, FloatConsumer onChange) {
		GuiGraphicsExtractor g = this.g();
		float shown = this.anim(id + "#v", value, 24.0F);
		boolean hot = this.draggable(id, x - 4, y - 5, w + 8, 14, (mx, my) -> onChange.accept(Math.clamp((float) ((mx - x) / w), 0.0F, 1.0F)));
		boolean active = hot || id.equals(this.dragging);
		Ui.bar(g, x, y + 1, w, 3, shown, Theme.alpha(Theme.LINE, 0.9F), accent);
		int knob = x + Math.round(w * shown);
		Ui.circle(g, knob, y + 2, active ? 5 : 4, 0xFFFFFFFF);
	}

	/**
	 * A one-line text input. The field keeps its own text while focused; {@code onChange} gets every edit.
	 */
	public void textField(String id, int x, int y, int w, int h, String value, int maxLength, String placeholder, Consumer<String> onChange) {
		GuiGraphicsExtractor g = this.g();
		boolean focus = id.equals(this.focused);
		StringBuilder text = this.texts.computeIfAbsent(id, key -> new StringBuilder(value));
		if (!focus && !text.toString().equals(value)) {
			text.setLength(0);
			text.append(value);
		}
		this.textListeners.put(id, onChange);
		this.textLimits.put(id, maxLength);
		this.register(id, x, y, w, h, Type.TEXT, null, null);
		float hover = this.hoverAnim(id);
		float active = this.anim(id + "#focus", focus ? 1.0F : 0.0F, 18.0F);
		int radius = Math.min(6, h / 2);
		Ui.round(g, x, y, w, h, radius, Theme.alpha(Theme.BG, 0.95F));
		Ui.outline(g, x, y, w, h, radius, Theme.mix(Theme.mix(Theme.alpha(Theme.LINE, 0.7F), Theme.HOVER, hover), Theme.VIOLET, active));
		int ty = y + (h - UiFont.STRONG.height() + 1) / 2;
		String shown = text.toString();
		if (shown.isEmpty() && !focus) {
			Ui.text(g, UiFont.BODY, placeholder, x + 7, ty, Theme.FAINT);
		} else {
			while (!shown.isEmpty() && UiFont.STRONG.width(shown) > w - 16) {
				shown = shown.substring(1);
			}
			int end = x + 7 + Ui.text(g, UiFont.STRONG, shown, x + 7, ty, Theme.TEXT);
			if (focus && ((Util.getMillis() - this.caretBlink) / 500L) % 2L == 0L) {
				g.fill(end + 1, ty - 1, end + 2, ty + UiFont.STRONG.height() + 1, Theme.VIOLET);
			}
		}
	}

	/** Rounded panel with a hairline outline. */
	public void card(int x, int y, int w, int h, int radius) {
		GuiGraphicsExtractor g = this.g();
		Ui.round(g, x, y, w, h, radius, Theme.PANEL);
		Ui.outline(g, x, y, w, h, radius, Theme.alpha(Theme.LINE, 0.55F));
	}

	/** A clickable card that lifts slightly on hover. Returns the hover amount 0..1. */
	public float clickCard(String id, int x, int y, int w, int h, int radius, int accent, Runnable action) {
		GuiGraphicsExtractor g = this.g();
		this.clickable(id, x, y, w, h, action);
		float hover = this.hoverAnim(id);
		Ui.round(g, x, y, w, h, radius, Theme.mix(Theme.PANEL, Theme.RAISED, hover));
		Ui.outline(g, x, y, w, h, radius, Theme.mix(Theme.alpha(Theme.LINE, 0.55F), Theme.alpha(accent, 0.9F), hover));
		return hover;
	}

	/** Small pill with text, e.g. a tier or a tag. Returns its width. */
	public int pill(int x, int y, String text, int color) {
		GuiGraphicsExtractor g = this.g();
		int w = UiFont.STRONG.width(text) + 10;
		Ui.round(g, x, y, w, 13, 6, Theme.alpha(color, 0.16F));
		Ui.text(g, UiFont.STRONG, text, x + 5, y + 3, color);
		return w;
	}

	public void tooltip(String text) {
		this.tooltip = text;
	}

	private void drawTooltip(String text) {
		GuiGraphicsExtractor g = this.g();
		int maxWidth = 190;
		List<FormattedCharSequence> lines = Ui.wrap(UiFont.BODY, text, maxWidth - 14);
		int width = 0;
		for (FormattedCharSequence line : lines) {
			width = Math.max(width, Ui.font().width(line) * UiFont.BODY.scale());
		}
		int w = width + 14;
		int h = lines.size() * 11 + 9;
		int x = this.mouseX + 10;
		int y = this.mouseY + 12;
		if (x + w > g.guiWidth() - 4) {
			x = this.mouseX - w - 6;
		}
		if (y + h > g.guiHeight() - 4) {
			y = this.mouseY - h - 6;
		}
		x = Math.max(4, x);
		y = Math.max(4, y);
		Ui.shadow(g, x, y, w, h, 8, 0.5F);
		Ui.round(g, x, y, w, h, 5, Theme.RAISED);
		Ui.outline(g, x, y, w, h, 5, Theme.LINE);
		Ui.paragraph(g, UiFont.BODY, text, x + 7, y + 6, maxWidth - 14, 11, Theme.TEXT);
	}

	/** Whether the current config uses smooth fonts (for layout decisions). */
	public static boolean smoothFont() {
		return Config.get().smoothFont;
	}
}
