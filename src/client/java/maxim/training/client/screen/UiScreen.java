package maxim.training.client.screen;

import maxim.training.client.config.ModConfig;
import maxim.training.client.ui.Gfx;
import maxim.training.client.ui.Theme;
import maxim.training.client.ui.Ui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Base for screens drawn with the pixel exact {@link Ui} toolkit. */
public abstract class UiScreen extends Screen {
	protected final Ui ui = new Ui();
	protected long openedAt;

	protected UiScreen(Component title) {
		super(title);
	}

	@Override
	protected void init() {
		if (this.openedAt == 0) {
			this.openedAt = System.currentTimeMillis();
			this.firstInit();
		}
	}

	protected void firstInit() {
	}

	/** Design to pixel scale for this frame. */
	protected abstract float uiScale(Gfx g);

	protected abstract void draw(Gfx g);

	protected float guiScale() {
		return Minecraft.getInstance().getWindow().getGuiScale();
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor graphics) {
		if (ModConfig.get().blur && this.minecraft.level != null) {
			graphics.blurBeforeThisStratum();
		}
		graphics.fill(0, 0, this.width, this.height, Theme.withAlpha(0x05060A, this.minecraft.level == null ? 235 : 150));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		Gfx g = Gfx.begin(graphics);
		g.u = this.uiScale(g);
		var window = this.minecraft.getWindow();
		this.ui.mx = (float) (this.minecraft.mouseHandler.getScaledXPos(window) * g.guiScale);
		this.ui.my = (float) (this.minecraft.mouseHandler.getScaledYPos(window) * g.guiScale);
		this.ui.beginFrame(g);
		try {
			this.draw(g);
		} finally {
			this.ui.endFrame();
			g.end();
		}
	}

	@Override
	public void mouseMoved(double x, double y) {
		this.ui.mouseMoved(x * this.guiScale(), y * this.guiScale());
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		this.ui.mouseClicked(event.x() * this.guiScale(), event.y() * this.guiScale(), event.button());
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		this.ui.mouseReleased(event.button());
		return true;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
		this.ui.mouseMoved(event.x() * this.guiScale(), event.y() * this.guiScale());
		return true;
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		this.ui.mouseScrolled(scrollY);
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		if (this.ui.hasFocus()) {
			this.ui.charTyped(event.codepoint());
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.ui.keyPressed(event)) {
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void removed() {
		this.ui.release();
		super.removed();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
