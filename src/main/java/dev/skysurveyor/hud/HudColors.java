package dev.skysurveyor.hud;

import dev.skysurveyor.hud.HudValue.Kind;

public final class HudColors {
	// only when the number changes colour, not game limits
	static final int COLD_YELLOW = -50;
	static final int COLD_RED = -80;

	private HudColors() {
	}

	public static boolean comparable(HudValue a, HudValue b) {
		if (!a.hasNumber() || !b.hasNumber()) return false;
		return family(a.kind()) == family(b.kind());
	}

	private static Kind family(Kind kind) {
		return kind == Kind.DECIMAL ? Kind.INTEGER : kind;
	}
}
