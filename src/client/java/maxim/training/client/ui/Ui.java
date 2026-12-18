package maxim.training.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import maxim.training.client.config.ModConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.Nullable;

/**
 * A small immediate mode widget toolkit.
 * <p>
 * Screens feed it the raw input and call widget functions while drawing. Hit testing uses the
 * topmost widget of the previous frame, so a button on a card wins over the card, and dialogs
 * block everything below them.
 */
public final class Ui {
	public Gfx gfx;
	/** Mouse position in pixels. */
	public float mx = -1;
	public float my = -1;
	/** Seconds since the previous frame (clamped). */
	public float dt;
	public long now;
	public boolean mouseDown;

	private long lastFrame;
	private final List<float[]> clicks = new ArrayList<>();
	private final List<float[]> rightClicks = new ArrayList<>();
	private float pendingScroll;
	/** Typed characters (Integer code points) and key presses for the focused text field, in the order they came. */
	private final List<Object> textInputs = new ArrayList<>();
	/** Ctrl+A in the focused text field: the next key replaces the whole text. */
	private boolean allSelected;

	private @Nullable String hot;
	private @Nullable String hotCandidate;
	private @Nullable String scrollHot;
	private @Nullable String scrollCandidate;
	private @Nullable String active;
	private @Nullable String focus;
	private final Map<String, float[]> anims = new HashMap<>();
	private final Map<String, Float> scroll = new HashMap<>();
	private final Map<String, Float> scrollTarget = new HashMap<>();
	private final Deque<Rect> clips = new ArrayDeque<>();
	private final List<Consumer<Gfx>> overlays = new ArrayList<>();
	private @Nullable String tooltip;
	private int blockerDepth;

	// ------------------------------------------------------------------ input from the screen

	public void mouseMoved(double x, double y) {
		this.mx = (float) x;
		this.my = (float) y;
	}

	public void mouseClicked(double x, double y, int button) {
		this.mx = (float) x;
		this.my = (float) y;
		if (button == 1) {
			this.mouseDown = true;
			this.clicks.add(new float[]{(float) x, (float) y, 0});
		} else if (button == 3) {
			this.rightClicks.add(new float[]{(float) x, (float) y, 0});
		}
	}

	public void mouseReleased(int button) {
		if (button == 1) {
			this.mouseDown = false;
			this.active = null;
		}
	}

	public void mouseScrolled(double amount) {
		this.pendingScroll += (float) amount;
	}

	public void charTyped(int codepoint) {
		this.textInputs.add(codepoint);
	}

	/** Returns true when a focused text field takes the key. */
	public boolean keyPressed(KeyEvent event) {
		if (this.focus != null) {
			this.textInputs.add(event);
			return true;
		}
		return false;
	}

	public boolean hasFocus() {
		return this.focus != null;
	}

	public void clearFocus() {
		this.setFocus(null);
	}

	private void setFocus(@Nullable String id) {
		if (id == null || !id.equals(this.focus)) {
			this.allSelected = false;
		}
		this.focus = id;
	}

	// ------------------------------------------------------------------ frame

	public void beginFrame(Gfx gfx) {
		this.gfx = gfx;
		this.now = System.currentTimeMillis();
		long nano = System.nanoTime();
		this.dt = this.lastFrame == 0 ? 0.016F : Math.min(0.1F, (nano - this.lastFrame) / 1.0E9F);
		this.lastFrame = nano;
		this.hotCandidate = null;
		this.scrollCandidate = null;
		this.tooltip = null;
		this.clips.clear();
		this.blockerDepth = 0;
		this.frameHadClick = !this.clicks.isEmpty();
	}

	public void endFrame() {
		for (Consumer<Gfx> overlay : this.overlays) {
			overlay.accept(this.gfx);
		}
		this.overlays.clear();
		if (this.tooltip != null) {
			this.drawTooltip(this.tooltip);
		}
		this.hot = this.hotCandidate;
		this.scrollHot = this.scrollCandidate;
		// a click anywhere else removes the text focus
		if (this.frameHadClick && !this.focusClaimed) {
			this.setFocus(null);
		}
		this.focusClaimed = false;
		this.syncTextInput();
		// a click that hit nothing gets one more frame: when the mouse jumped right before the
		// click, the widget under it only becomes the hovered one in the next frame
		age(this.clicks);
		age(this.rightClicks);
		this.pendingScroll = 0.0F;
		this.textInputs.clear();
	}

	private boolean focusClaimed;
	private boolean frameHadClick;
	private boolean textInput;

	/**
	 * Minecraft only sends typed characters while a text field asked for them (the window's text input, which also
	 * places the IME box), so a focused field switches it on and losing the focus switches it off again.
	 */
	private void syncTextInput() {
		boolean want = this.focus != null;
		if (want != this.textInput) {
			this.textInput = want;
			if (want) {
				Minecraft.getInstance().textInputManager().startTextInput(this);
			} else {
				Minecraft.getInstance().textInputManager().stopTextInput(this);
			}
		}
	}

	/** Gives the text input back, for screens that close. */
	public void release() {
		this.setFocus(null);
		this.syncTextInput();
	}

	private static void age(List<float[]> clicks) {
		clicks.removeIf(c -> ++c[2] > 1);
	}

	/** Runs after everything else of the frame (dropdowns, popups). */
	public void overlay(Consumer<Gfx> draw) {
		this.overlays.add(draw);
	}

	// ------------------------------------------------------------------ hit testing

	private boolean inClip(float x, float y) {
		Rect clip = this.clips.peek();
		return clip == null || clip.contains(x, y);
	}

	/** Registers an interactive area and returns whether it is the hovered one. */
	public boolean interact(String id, Rect rect) {
		if (rect.contains(this.mx, this.my) && this.inClip(this.mx, this.my)) {
			this.hotCandidate = id;
		}
		return id.equals(this.hot) && rect.contains(this.mx, this.my) && this.inClip(this.mx, this.my);
	}

	/** Consumes a left click inside {@code rect} if this widget is the hovered one. */
	public boolean clicked(String id, Rect rect) {
		boolean hovered = this.interact(id, rect);
		if (!hovered) {
			return false;
		}
		for (int i = 0; i < this.clicks.size(); i++) {
			float[] c = this.clicks.get(i);
			if (rect.contains(c[0], c[1]) && this.inClip(c[0], c[1])) {
				this.clicks.remove(i);
				return true;
			}
		}
		return false;
	}

	/**
	 * Starts a drag when {@code rect} is clicked and returns true while it lasts (until the left button is let go).
	 */
	public boolean drag(String id, Rect rect) {
		if (this.clicked(id, rect)) {
			this.active = id;
		}
		return id.equals(this.active) && this.mouseDown;
	}

	/** Mouse wheel turns over {@code rect} this frame; taken, so nothing else scrolls with them. */
	public float wheel(String id, Rect rect) {
		if (this.interact(id, rect) && this.pendingScroll != 0.0F) {
			float amount = this.pendingScroll;
			this.pendingScroll = 0.0F;
			return amount;
		}
		return 0.0F;
	}

	public boolean rightClicked(String id, Rect rect) {
		if (!id.equals(this.hot)) {
			return false;
		}
		for (int i = 0; i < this.rightClicks.size(); i++) {
			float[] c = this.rightClicks.get(i);
			if (rect.contains(c[0], c[1]) && this.inClip(c[0], c[1])) {
				this.rightClicks.remove(i);
				return true;
			}
		}
		return false;
	}

	/**
	 * Blocks every widget registered before this call (used under dialogs): it takes the hover, so nothing below can
	 * be hovered or clicked. Clicks are left alone, so a click right after a mouse jump still reaches the dialog's
	 * buttons one frame later, once they are hovered.
	 */
	public void blockBelow(String id) {
		this.interact(id, new Rect(-100000, -100000, 200000, 200000));
		this.blockerDepth++;
	}

	public boolean isHot(String id) {
		return id.equals(this.hot);
	}

	public boolean isActive(String id) {
		return id.equals(this.active);
	}

	// ------------------------------------------------------------------ animation state

	/** Animated 0..1 value per id and slot, smoothly following {@code target}. */
	public float anim(String id, int slot, float target, float speed) {
		float[] a = this.anims.computeIfAbsent(id, k -> new float[]{Float.NaN, Float.NaN, Float.NaN, Float.NaN});
		if (Float.isNaN(a[slot])) {
			a[slot] = target;
		}
		a[slot] = ModConfig.get().animations ? Anim.approach(a[slot], target, speed, this.dt) : target;
		return a[slot];
	}

	public float hoverAnim(String id, boolean hovered) {
		return this.anim(id, 0, hovered ? 1.0F : 0.0F, 18.0F);
	}

	public void resetAnim(String id) {
		this.anims.remove(id);
	}

	// ------------------------------------------------------------------ clipping & scrolling

	public void pushClip(Rect rect) {
		Rect parent = this.clips.peek();
		Rect r = rect;
		if (parent != null) {
			float x0 = Math.max(parent.x(), rect.x());
			float y0 = Math.max(parent.y(), rect.y());
			float x1 = Math.min(parent.right(), rect.right());
			float y1 = Math.min(parent.bottom(), rect.bottom());
			r = new Rect(x0, y0, Math.max(0, x1 - x0), Math.max(0, y1 - y0));
		}
		this.clips.push(r);
		this.gfx.clip(r.x(), r.y(), r.w(), r.h());
	}

	public void popClip() {
		this.clips.pop();
		this.gfx.unclip();
	}

	/**
	 * Begins a vertically scrolling area. Draw the content at {@code y - offset}; call
	 * {@link #endScroll} with the content height afterwards.
	 */
	public float beginScroll(String id, Rect view) {
		if (view.contains(this.mx, this.my) && this.inClip(this.mx, this.my)) {
			this.scrollCandidate = id;
		}
		float target = this.scrollTarget.getOrDefault(id, 0.0F);
		if (id.equals(this.scrollHot) && this.pendingScroll != 0.0F) {
			target -= this.pendingScroll * this.gfx.dpf(56.0F);
			this.pendingScroll = 0.0F;
		}
		this.scrollTarget.put(id, target);
		float current = this.scroll.getOrDefault(id, target);
		current = ModConfig.get().animations ? Anim.approach(current, target, 16.0F, this.dt) : target;
		this.scroll.put(id, current);
		this.pushClip(view);
		return current;
	}

	public void endScroll(String id, Rect view, float contentHeight) {
		this.popClip();
		float max = Math.max(0.0F, contentHeight - view.h());
		float target = Math.clamp(this.scrollTarget.getOrDefault(id, 0.0F), 0.0F, max);
		this.scrollTarget.put(id, target);
		float current = Math.clamp(this.scroll.getOrDefault(id, 0.0F), -this.gfx.dpf(40), max + this.gfx.dpf(40));
		this.scroll.put(id, current);
		if (max > 0.0F) {
			// slim scrollbar
			float trackH = view.h() - this.gfx.dpf(8);
			float thumbH = Math.max(this.gfx.dpf(28), trackH * view.h() / contentHeight);
			float t = Math.clamp(current / max, 0.0F, 1.0F);
			float y = view.y() + this.gfx.dpf(4) + (trackH - thumbH) * t;
			float x = view.right() - this.gfx.dpf(5);
			boolean near = new Rect(view.right() - this.gfx.dpf(14), view.y(), this.gfx.dpf(14), view.h()).contains(this.mx, this.my);
			float vis = this.anim(id + "#bar", 0, near ? 1.0F : 0.0F, 10.0F);
			this.gfx.round(x, y, this.gfx.dpf(3), thumbH, this.gfx.dpf(1.5F), Theme.withAlpha(0xFFFFFF, Math.round(38 + 50 * vis)));
		}
	}

	public void scrollTo(String id, float value) {
		this.scrollTarget.put(id, value);
	}

	public void resetScroll(String id) {
		this.scrollTarget.put(id, 0.0F);
		this.scroll.put(id, 0.0F);
	}

	// ------------------------------------------------------------------ tooltip

	public void tooltip(String text) {
		this.tooltip = text;
	}

	private void drawTooltip(String text) {
		Gfx g = this.gfx;
		Fonts.Style style = Fonts.SMALL;
		float maxW = g.dpf(260);
		List<String> lines = g.wrap(text, style, maxW);
		float w = 0;
		for (String line : lines) {
			w = Math.max(w, g.width(line, style));
		}
		float lh = g.dpf(16);
		float pad = g.dpf(9);
		float bw = w + pad * 2;
		float bh = lines.size() * lh + pad * 2 - g.dpf(4);
		float x = this.mx + g.dpf(12);
		float y = this.my + g.dpf(14);
		if (x + bw > g.width - g.dpf(6)) {
			x = this.mx - bw - g.dpf(8);
		}
		if (y + bh > g.height - g.dpf(6)) {
			y = this.my - bh - g.dpf(8);
		}
		g.shadow(x, y, bw, bh, 0, 0x90000000);
		g.round(x, y, bw, bh, g.dpf(7), 0xF2141826);
		g.border(x, y, bw, bh, g.dpf(7), 1, Theme.BORDER_STRONG);
		float ty = y + pad - g.dpf(2);
		for (String line : lines) {
			g.text(line, style, x + pad, ty + lh / 2.0F, Theme.TEXT);
			ty += lh;
		}
	}

	// ------------------------------------------------------------------ sound

	public static void click() {
		if (ModConfig.get().uiSounds) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F, 0.35F));
		}
	}

	public static void tick(float pitch) {
		if (ModConfig.get().uiSounds) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch, 0.18F));
		}
	}

	// ------------------------------------------------------------------ widgets

	public enum Kind {
		PRIMARY,
		SECONDARY,
		GHOST,
		DANGER,
		SUCCESS
	}

	/** A button; returns true when clicked. */
	public boolean button(String id, Rect r, String label, @Nullable String icon, Kind kind, boolean enabled) {
		Gfx g = this.gfx;
		boolean hovered = enabled && this.interact(id, r);
		boolean clicked = enabled && this.clicked(id, r);
		float h = this.hoverAnim(id, hovered);
		boolean pressed = hovered && this.mouseDown;
		float p = this.anim(id, 1, pressed ? 1.0F : 0.0F, 30.0F);
		float radius = Math.min(g.dpf(9), r.h() / 2.0F);
		int text = Theme.TEXT;
		switch (kind) {
			case PRIMARY, DANGER, SUCCESS -> {
				int a = kind == Kind.PRIMARY ? Theme.VIOLET : kind == Kind.DANGER ? 0xFFEF4444 : 0xFF16A34A;
				int b = kind == Kind.PRIMARY ? Theme.INDIGO : kind == Kind.DANGER ? 0xFFDC2626 : 0xFF15803D;
				if (!enabled) {
					a = Theme.mix(a, Theme.PANEL_2, 0.7F);
					b = Theme.mix(b, Theme.PANEL_2, 0.7F);
					text = Theme.TEXT_3;
				}
				float bright = 1.0F + 0.12F * h - 0.1F * p;
				a = Theme.shade(a, bright);
				b = Theme.shade(b, bright);
				if (enabled) {
					g.glow(r.cx(), r.cy() + g.dpf(4), r.w() * 0.62F, r.h() * 1.15F, Theme.withAlpha(a, Math.round(40 + 50 * h)));
				}
				this.roundGradientH(r, radius, a, b);
				g.border(r, radius, Theme.withAlpha(0xFFFFFF, Math.round(28 + 20 * h)));
			}
			case SECONDARY -> {
				int bg = Theme.mix(Theme.CARD, Theme.CARD_HOVER, h);
				g.round(r, radius, enabled ? Theme.shade(bg, 1.0F - 0.06F * p) : Theme.mix(Theme.CARD, Theme.BG, 0.4F));
				g.border(r, radius, Theme.mix(Theme.BORDER, Theme.BORDER_STRONG, h));
				if (!enabled) {
					text = Theme.TEXT_4;
				}
			}
			case GHOST -> {
				g.round(r, radius, Theme.withAlpha(0xFFFFFF, Math.round(16 * h + 8 * p)));
				text = enabled ? Theme.mix(Theme.TEXT_2, Theme.TEXT, h) : Theme.TEXT_4;
			}
		}
		Fonts.Style style = r.h() < g.dpf(30) ? Fonts.SMALL_B : Fonts.BODY_B;
		float iconSize = r.h() < g.dpf(30) ? g.dpf(14) : g.dpf(16);
		float tw = label.isEmpty() ? 0 : g.width(label, style);
		float gap = label.isEmpty() || icon == null ? 0 : g.dpf(7);
		float total = tw + (icon != null ? iconSize + gap : 0);
		float x = r.cx() - total / 2.0F;
		if (icon != null) {
			g.icon(icon, x, r.cy() - iconSize / 2.0F, Math.round(iconSize), text);
			x += iconSize + gap;
		}
		if (!label.isEmpty()) {
			g.text(label, style, x, r.cy(), text);
		}
		if (clicked) {
			click();
		}
		return clicked;
	}

	public boolean button(String id, Rect r, String label, @Nullable String icon, Kind kind) {
		return this.button(id, r, label, icon, kind, true);
	}

	/** Square icon button. */
	public boolean iconButton(String id, Rect r, String icon, int color, @Nullable String tip) {
		Gfx g = this.gfx;
		boolean hovered = this.interact(id, r);
		boolean clicked = this.clicked(id, r);
		float h = this.hoverAnim(id, hovered);
		g.round(r, Math.min(g.dpf(8), r.h() / 2), Theme.withAlpha(0xFFFFFF, Math.round(18 * h)));
		int size = Math.round(Math.min(r.w(), r.h()) * 0.55F);
		g.iconC(icon, r.cx(), r.cy(), size, Theme.mix(color, Theme.TEXT, h * 0.5F));
		if (hovered && tip != null) {
			this.tooltip(tip);
		}
		if (clicked) {
			click();
		}
		return clicked;
	}

	/** Horizontal gradient inside a rounded rectangle. */
	public void roundGradientH(Rect r, float radius, int left, int right) {
		Gfx g = this.gfx;
		int x0 = Math.round(r.x());
		int y0 = Math.round(r.y());
		int x1 = Math.round(r.right());
		int y1 = Math.round(r.bottom());
		int rad = Math.clamp(Math.round(radius), 0, Math.min(Math.min(x1 - x0, y1 - y0) / 2, 48));
		if (rad > 0) {
			g.round(x0, y0, rad, y1 - y0, rad, 0, rad, 0, left);
			g.round(x1 - rad, y0, rad, y1 - y0, 0, rad, 0, rad, right);
		}
		if (x1 - x0 > rad * 2) {
			g.gradientH(x0 + rad, y0, x1 - x0 - rad * 2, y1 - y0, left, right);
		}
	}

	/** Segmented control; returns the selected index. */
	public int segmented(String id, Rect r, String[] options, int selected) {
		Gfx g = this.gfx;
		float radius = Math.min(g.dpf(9), r.h() / 2.0F);
		g.round(r, radius, Theme.INPUT);
		g.border(r, radius, Theme.BORDER_SOFT);
		float pad = g.dpf(3);
		Rect inner = r.inset(pad);
		float segW = inner.w() / options.length;
		float pos = this.anim(id, 0, selected, 16.0F);
		Rect pill = new Rect(inner.x() + segW * pos, inner.y(), segW, inner.h());
		g.round(pill, radius - pad, Theme.CARD_ACTIVE);
		g.border(pill, radius - pad, Theme.withAlpha(Theme.VIOLET, 110));
		int result = selected;
		for (int i = 0; i < options.length; i++) {
			Rect seg = new Rect(inner.x() + segW * i, inner.y(), segW, inner.h());
			String sid = id + "#" + i;
			boolean hovered = this.interact(sid, seg);
			if (this.clicked(sid, seg) && i != selected) {
				result = i;
				click();
			}
			float hv = this.hoverAnim(sid, hovered);
			float sel = 1.0F - Math.min(1.0F, Math.abs(pos - i));
			int color = Theme.mix(Theme.mix(Theme.TEXT_3, Theme.TEXT_2, hv), Theme.TEXT, sel);
			Fonts.Style style = Fonts.SMALL_B;
			String label = g.ellipsize(options[i], style, seg.w() - g.dpf(8));
			g.textCenter(label, style, seg.cx(), seg.cy(), color);
		}
		return result;
	}

	/** Toggle switch; returns the new state. */
	public boolean toggle(String id, Rect r, boolean value) {
		Gfx g = this.gfx;
		boolean hovered = this.interact(id, r);
		boolean result = value;
		if (this.clicked(id, r)) {
			result = !value;
			click();
		}
		float t = this.anim(id, 0, result ? 1.0F : 0.0F, 16.0F);
		float h = this.hoverAnim(id + "#h", hovered);
		float th = g.dpf(20);
		float tw = g.dpf(36);
		Rect track = new Rect(r.right() - tw, r.cy() - th / 2.0F, tw, th);
		g.round(track, th / 2.0F, Theme.mix(Theme.mix(0xFF262B3D, 0xFF2E3448, h), Theme.VIOLET, t));
		float knob = th - g.dpf(6);
		float kx = track.x() + g.dpf(3) + (tw - knob - g.dpf(6)) * Anim.easeInOutCubic(t);
		g.circle(kx + knob / 2.0F, track.cy() + g.dpf(1), knob + g.dpf(2), 0x40000000);
		g.circle(kx + knob / 2.0F, track.cy(), knob, 0xFFFFFFFF);
		return result;
	}

	/**
	 * Slider; returns the new value.
	 *
	 * @param step rounding step, 0 for none
	 */
	public float slider(String id, Rect r, float value, float min, float max, float step, int accent) {
		Gfx g = this.gfx;
		boolean hovered = this.interact(id, r);
		if (this.clicked(id, r)) {
			this.active = id;
		}
		float result = value;
		float pad = g.dpf(8);
		float x0 = r.x() + pad;
		float x1 = r.right() - pad;
		if (id.equals(this.active) && this.mouseDown) {
			float t = Math.clamp((this.mx - x0) / (x1 - x0), 0.0F, 1.0F);
			result = min + (max - min) * t;
			if (step > 0.0F) {
				result = Math.round(result / step) * step;
			}
			result = Math.clamp(result, min, max);
		}
		float t = (result - min) / (max - min);
		float shown = this.anim(id, 0, t, 28.0F);
		float h = this.hoverAnim(id + "#h", hovered || id.equals(this.active));
		float th = g.dpf(5);
		float ty = r.cy() - th / 2.0F;
		g.round(x0, ty, x1 - x0, th, th / 2.0F, 0xFF232838);
		float fw = (x1 - x0) * shown;
		if (fw > 1) {
			this.roundGradientH(new Rect(x0, ty, Math.max(th, fw), th), th / 2.0F, Theme.shade(accent, 0.8F), accent);
		}
		float kx = x0 + fw;
		float kd = g.dpf(14 + 2 * h);
		g.glow(kx, r.cy(), kd * 1.4F, kd * 1.4F, Theme.withAlpha(accent, Math.round(70 * h)));
		g.circle(kx, r.cy() + g.dpf(1), kd + g.dpf(2), 0x50000000);
		g.circle(kx, r.cy(), kd, 0xFFFFFFFF);
		g.circle(kx, r.cy(), kd * 0.42F, accent);
		return result;
	}

	/**
	 * Single line text input.
	 *
	 * @return the (possibly edited) text
	 */
	public String textField(String id, Rect r, String value, String placeholder, int maxLength) {
		Gfx g = this.gfx;
		boolean hovered = this.interact(id, r);
		if (this.clicked(id, r)) {
			this.setFocus(id);
			this.focusClaimed = true;
		}
		boolean focused = id.equals(this.focus);
		String text = value;
		if (focused) {
			int scale = Math.max(1, g.guiScale);
			Minecraft.getInstance().textInputManager().setTextInputArea(Math.round(r.x() / scale), Math.round(r.y() / scale), Math.round(r.right() / scale),
				Math.round(r.bottom() / scale));
			for (Object input : this.textInputs) {
				if (!focused) {
					break;
				}
				if (input instanceof Integer c) {
					if (c >= 32 && c != 127) {
						text = this.insert(text, new String(Character.toChars(c)), maxLength);
					}
				} else if (input instanceof KeyEvent key) {
					text = this.editKey(key, text, maxLength);
					focused = id.equals(this.focus);
				}
			}
			this.textInputs.clear();
		}
		float h = this.hoverAnim(id, hovered);
		float f = this.anim(id, 1, focused ? 1.0F : 0.0F, 16.0F);
		float radius = g.dpf(8);
		g.round(r, radius, Theme.INPUT);
		g.border(r, radius, Theme.mix(Theme.mix(Theme.BORDER, Theme.BORDER_STRONG, h), Theme.VIOLET, f));
		Fonts.Style style = Fonts.BODY;
		float tx = r.x() + g.dpf(12);
		if (text.isEmpty() && !focused) {
			g.text(placeholder, style, tx, r.cy(), Theme.TEXT_3);
		} else {
			if (focused && this.allSelected && !text.isEmpty()) {
				float sh = g.metrics(style).capHeight() * 1.9F;
				g.round(new Rect(tx - g.dpf(2), r.cy() - sh / 2.0F, g.width(text, style) + g.dpf(4), sh), g.dpf(3), Theme.withAlpha(Theme.VIOLET, 110));
			}
			float end = g.text(text, style, tx, r.cy(), Theme.TEXT);
			if (focused && (this.now / 530) % 2 == 0) {
				float ch = g.metrics(style).capHeight() * 1.45F;
				g.rect(end + g.dpf(1), r.cy() - ch / 2.0F, Math.max(1, g.dpf(1.5F)), ch, Theme.VIOLET);
			}
		}
		return text;
	}

	/**
	 * Applies one key to the focused field's text: Ctrl+A selects all (the next input replaces it), Ctrl+C/X/V copy, cut
	 * and paste the whole text, (Ctrl+)Backspace deletes a character (word), Enter/Escape/Tab end the editing.
	 */
	private String editKey(KeyEvent key, String text, int maxLength) {
		int k = key.key();
		if (key.isSelectAll()) {
			this.allSelected = !text.isEmpty();
			return text;
		}
		if (key.isPaste()) {
			return this.insert(text, Minecraft.getInstance().keyboardHandler.getClipboard(), maxLength);
		}
		boolean selected = this.allSelected;
		this.allSelected = false;
		if (key.isCopy() || key.isCut()) {
			if (text.isEmpty()) {
				return text;
			}
			Minecraft.getInstance().keyboardHandler.setClipboard(text);
			return key.isCut() ? "" : text;
		}
		if (k == InputConstants.KEY_BACKSPACE || k == InputConstants.KEY_DELETE) {
			if (selected) {
				return "";
			}
			if (k == InputConstants.KEY_BACKSPACE && !text.isEmpty()) {
				return key.hasControlDownWithQuirk() ? dropLastWord(text) : text.substring(0, text.offsetByCodePoints(text.length(), -1));
			}
			return text;
		}
		if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER || k == InputConstants.KEY_ESCAPE || k == InputConstants.KEY_TAB) {
			this.setFocus(null);
			return text;
		}
		// any other key (arrows, Home, End...) keeps the text and just drops the selection, unless it is a lone modifier
		if (isModifier(k)) {
			this.allSelected = selected;
		}
		return text;
	}

	private static boolean isModifier(int key) {
		return key == InputConstants.KEY_LSHIFT || key == InputConstants.KEY_RSHIFT || key == InputConstants.KEY_LCONTROL || key == InputConstants.KEY_RCONTROL
			|| key == InputConstants.KEY_LALT || key == InputConstants.KEY_RALT || key == InputConstants.KEY_LGUI || key == InputConstants.KEY_RGUI;
	}

	/** Appends typed or pasted text (line breaks become spaces, other control characters are dropped), replacing a Ctrl+A selection. */
	private String insert(String text, String added, int maxLength) {
		StringBuilder out = new StringBuilder(this.allSelected ? "" : text);
		this.allSelected = false;
		added.codePoints().forEach(c -> {
			int cp = c == '\n' || c == '\t' ? ' ' : c;
			if (cp >= 32 && cp != 127 && out.length() + Character.charCount(cp) <= maxLength) {
				out.appendCodePoint(cp);
			}
		});
		return out.toString();
	}

	private static String dropLastWord(String text) {
		int end = text.length();
		while (end > 0 && text.charAt(end - 1) == ' ') {
			end--;
		}
		while (end > 0 && text.charAt(end - 1) != ' ') {
			end--;
		}
		return text.substring(0, end);
	}

	/** Small pill label. */
	public float chip(float x, float cy, String label, int color, boolean filled) {
		Gfx g = this.gfx;
		Fonts.Style style = Fonts.TINY;
		float tw = g.width(label, style);
		float h = g.dpf(18);
		float w = tw + g.dpf(14);
		Rect r = new Rect(x, cy - h / 2.0F, w, h);
		g.round(r, h / 2.0F, Theme.withAlpha(color, filled ? 255 : 34));
		if (!filled) {
			g.border(r, h / 2.0F, Theme.withAlpha(color, 70));
		}
		g.textCenter(label, style, r.cx(), r.cy(), filled ? 0xFFFFFFFF : Theme.mix(color, 0xFFFFFFFF, 0.35F));
		return w;
	}

	/** Progress bar with rounded ends. */
	public void progress(Rect r, float t, int from, int to) {
		Gfx g = this.gfx;
		float radius = r.h() / 2.0F;
		g.round(r, radius, 0xFF20253A);
		float w = r.w() * Math.clamp(t, 0.0F, 1.0F);
		if (w >= 1.0F) {
			this.roundGradientH(new Rect(r.x(), r.y(), Math.max(w, r.h()), r.h()), radius, from, to);
		}
	}

	/** Hover state of a clickable card; returns the hover animation (0..1), sets {@code out[0]} on click. */
	public float card(String id, Rect r, boolean[] clickOut) {
		boolean hovered = this.interact(id, r);
		if (this.clicked(id, r)) {
			clickOut[0] = true;
			click();
		}
		return this.hoverAnim(id, hovered);
	}

	public boolean isBlocked() {
		return this.blockerDepth > 0;
	}
}
