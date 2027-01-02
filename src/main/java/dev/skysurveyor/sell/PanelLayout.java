package dev.skysurveyor.sell;

public record PanelLayout(Box panel, boolean narrow, boolean folded, int pad, Box toggle, Box npc, Box offer, int gainY, int rowsY, int rows, int nextY, Box go) {
	public static final int WIDE = 216;
	public static final int NARROW = 144;
	public static final int MIN = 100;
	public static final int GAP = 3;
	public static final int EDGE = 2;
	public static final int PAD_Y = 5;
	public static final int GAIN = 16;
	public static final int ROW = 18;
	public static final int BIG = 20;
	// the line that says Next, and the step under it
	public static final int STEP = 12;
	public static final int FOOT = STEP + 10;
	private static final int ROWS_Y = 42;
	private static final int ROWS_GAP = 4;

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
		Box box = beside(chestX, chestY, chestW, small ? ROWS_Y + ROW + PAD_Y : chestH, screenW);
		return box == null ? null : at(box, box.x() < chestX, folded, npcW, offerW, open);
	}

	// null = no room on either side
	public static Box beside(int chestX, int chestY, int chestW, int h, int screenW) {
		int right = screenW - (chestX + chestW) - GAP - EDGE;
		int left = chestX - GAP - EDGE;
		int w;
		boolean onRight = right >= WIDE || left < WIDE && right >= MIN;
		if (right >= WIDE || left >= WIDE) w = WIDE;
		else if (right >= MIN || left >= MIN) w = Math.min(onRight ? right : left, NARROW);
		else return null;
		return new Box(onRight ? chestX + chestW + GAP : chestX - GAP - w, chestY, w, h);
	}

	// without a chest: Open goes above the rows, so however many there are
	// it sits in the middle, where the game puts the mouse when a screen opens
	public static PanelLayout alone(int screenW, int screenH, int npcW, int offerW, int rows) {
		int top = ROWS_Y + FOOT + GAP;
		int y = Math.max(EDGE, screenH / 2 - top - BIG / 2);
		int fixed = top + BIG + ROWS_GAP + PAD_Y;
		int shown = Math.clamp((screenH - EDGE - y - fixed) / ROW, 0, rows);
		int w = Math.min(WIDE, screenW - 2 * EDGE);
		PanelLayout base = at(new Box((screenW - w) / 2, y, w, fixed + shown * ROW), false, false, npcW, offerW, true);
		Box go = new Box(base.go.x(), y + top, base.go.w(), BIG);
		return new PanelLayout(base.panel, base.narrow, false, base.pad, base.toggle, base.npc, base.offer, base.gainY, go.y() + BIG + ROWS_GAP, shown,
				y + ROWS_Y, go);
	}

	private static PanelLayout at(Box box, boolean toggleRight, boolean folded, int npcW, int offerW, boolean open) {
		boolean narrow = box.w() < WIDE;
		int pad = narrow ? 4 : 6;
		int bottom = box.y() + box.h() - PAD_Y;
		Box toggle = new Box(toggleRight ? box.x() + box.w() - BIG : box.x(), box.y(), BIG, BIG);
		int gainY = box.y() + BIG + 1;
		Box offer = new Box(box.x() + box.w() - pad - offerW, gainY, offerW, GAIN);
		Box npc = new Box(offer.x() - (narrow ? 4 : 8) - npcW, gainY, npcW, GAIN);
		int rowsY = box.y() + ROWS_Y;
		Box go = open ? new Box(box.x() + pad, bottom - BIG, box.w() - 2 * pad, BIG) : null;
		int nextY = (go == null ? bottom : go.y() - GAP) - FOOT;
		int rows = folded ? 0 : Math.max(0, (nextY - ROWS_GAP - rowsY) / ROW);
		return new PanelLayout(folded ? toggle : box, narrow, folded, pad, toggle, npc, offer, gainY, rowsY, rows, nextY, go);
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
