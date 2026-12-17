package maxim.training.client.ui;

/** An axis aligned rectangle in pixels. */
public record Rect(float x, float y, float w, float h) {
	public float right() {
		return this.x + this.w;
	}

	public float bottom() {
		return this.y + this.h;
	}

	public float cx() {
		return this.x + this.w / 2.0F;
	}

	public float cy() {
		return this.y + this.h / 2.0F;
	}

	public boolean contains(double px, double py) {
		return px >= this.x && py >= this.y && px < this.x + this.w && py < this.y + this.h;
	}

	public Rect inset(float d) {
		return new Rect(this.x + d, this.y + d, Math.max(0.0F, this.w - d * 2.0F), Math.max(0.0F, this.h - d * 2.0F));
	}

	public Rect inset(float dx, float dy) {
		return new Rect(this.x + dx, this.y + dy, Math.max(0.0F, this.w - dx * 2.0F), Math.max(0.0F, this.h - dy * 2.0F));
	}

	public Rect offset(float dx, float dy) {
		return new Rect(this.x + dx, this.y + dy, this.w, this.h);
	}

	public Rect withH(float nh) {
		return new Rect(this.x, this.y, this.w, nh);
	}

	public Rect withW(float nw) {
		return new Rect(this.x, this.y, nw, this.h);
	}

	public Rect withY(float ny) {
		return new Rect(this.x, ny, this.w, this.h);
	}

	/** Left part of width {@code width}. */
	public Rect left(float width) {
		return new Rect(this.x, this.y, width, this.h);
	}

	/** Right part of width {@code width}. */
	public Rect rightPart(float width) {
		return new Rect(this.x + this.w - width, this.y, width, this.h);
	}

	public Rect top(float height) {
		return new Rect(this.x, this.y, this.w, height);
	}

	public Rect bottomPart(float height) {
		return new Rect(this.x, this.y + this.h - height, this.w, height);
	}

	/** Splits into {@code n} columns with {@code gap} between them. */
	public Rect[] columns(int n, float gap) {
		Rect[] out = new Rect[n];
		float cw = (this.w - gap * (n - 1)) / n;
		for (int i = 0; i < n; i++) {
			out[i] = new Rect(this.x + i * (cw + gap), this.y, cw, this.h);
		}
		return out;
	}

	/** Splits into {@code n} rows with {@code gap} between them. */
	public Rect[] rows(int n, float gap) {
		Rect[] out = new Rect[n];
		float rh = (this.h - gap * (n - 1)) / n;
		for (int i = 0; i < n; i++) {
			out[i] = new Rect(this.x, this.y + i * (rh + gap), this.w, rh);
		}
		return out;
	}

	public static Rect centered(float cx, float cy, float w, float h) {
		return new Rect(cx - w / 2.0F, cy - h / 2.0F, w, h);
	}
}
