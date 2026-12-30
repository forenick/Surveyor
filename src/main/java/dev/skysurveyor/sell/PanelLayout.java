package dev.skysurveyor.sell;

public record PanelLayout(Box panel, boolean narrow, boolean folded, int pad, Box toggle, Box npc, Box offer, int subY, int rowsY, int rows, int footY, Box go) {
	public static final int WIDE = 216;
	public static final int NARROW = 144;
	public static final int MIN = 100;
	public static final int GAP = 3;
	public static final int EDGE = 2;
	public static final int PAD_Y = 4;
	public static final int HEADER = 16;
	public static final int SUB = 10;
	public static final int BUTTON = 14;
	public static final int ROW = 18;
	public static final int FOOT = 12;
	public static final int BIG = 20;

	public record Box(int x, int y, int w, int h) {
		public boolean contains(double mx, double my) {
			return mx >= x && mx < x + w && my >= y && my < y + h;
		}
	}

	public static PanelLayout of(int chestX, int chestY, int chestW, int chestH, int screenW, boolean folded, int npcW, int offerW) {
		return of(chestX, chestY, chestW, chestH, screenW, folded, npcW, offerW, false, false);
	}

	public static PanelLayout of(int chestX, int chestY, int chestW, int chestH, int screenW, boolean folded, int npcW, int offerW, boolean open,
			boolean small) {
		int right = screenW - (chestX + chestW) - GAP - EDGE;
		int left = chestX - GAP - EDGE;
		int w;
		int x;
		if (right >= WIDE) {
			w = WIDE;
			x = chestX + chestW + GAP;
		} else if (left >= WIDE) {
			w = WIDE;
			x = chestX - GAP - w;
		} else if (right >= MIN) {
			w = Math.min(right, NARROW);
			x = chestX + chestW + GAP;
		} else if (left >= MIN) {
			w = Math.min(left, NARROW);
			x = chestX - GAP - w;
		} else {
			return null;
		}
		boolean narrow = w < WIDE;
		int pad = narrow ? 3 : 5;
		Box toggle = new Box(x < chestX ? x + w - BIG : x, chestY, BIG, BIG);
		int subY = chestY + PAD_Y + HEADER + 1;
		int buttonY = subY + SUB + 3;
		Box npc = new Box(x + pad, buttonY, npcW, BUTTON);
		Box offer = new Box(npc.x() + npcW + 2, buttonY, offerW, BUTTON);
		int rowsY = buttonY + BUTTON + 4;
		int h = small ? rowsY + ROW + PAD_Y - chestY : chestH;
		Box go = open ? new Box(x + pad, chestY + h - PAD_Y - BIG, w - 2 * pad, BIG) : null;
		int footY = (go == null ? chestY + h - PAD_Y : go.y() - 2) - FOOT;
		int rows = folded ? 0 : Math.max(0, (footY - rowsY) / ROW);
		return new PanelLayout(folded ? toggle : new Box(x, chestY, w, h), narrow, folded, pad, toggle, npc, offer, subY, rowsY, rows, footY, go);
	}

	public boolean contains(double mx, double my) {
		return panel.contains(mx, my);
	}

	public String hit(double mx, double my) {
		if (!contains(mx, my)) return null;
		if (toggle.contains(mx, my)) return "toggle";
		if (npc.contains(mx, my)) return "npc";
		if (offer.contains(mx, my)) return "offer";
		if (go != null && go.contains(mx, my)) return "go";
		return "";
	}

	public int row(double mx, double my) {
		if (folded || !contains(mx, my) || my < rowsY) return -1;
		int i = (int) Math.floor((my - rowsY) / ROW);
		return i < rows ? i : -1;
	}
}
