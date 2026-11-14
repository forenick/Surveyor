package dev.skysurveyor.hud;

import dev.skysurveyor.hud.HudValue.Kind;

public final class HudColors {
	// nicks pick (2026-11-12)
	static final int COLD_YELLOW = -50;
	// nicks pick (2026-11-12)
	static final int COLD_RED = -80;

	private HudColors() {
	}

	// pre 0.23 lines only, now typed rules from HudRules.preset
	public static boolean hasReadyRule(HudValue value) {
		return value == HudValue.SPAWN_TIMER || value == HudValue.SHAFT_COLD;
	}

	// times only vs times (secs), cold vs cold, counts vs counts. old rule limits
	public static boolean comparable(HudValue a, HudValue b) {
		if (!a.hasNumber() || !b.hasNumber()) return false;
		return family(a.kind()) == family(b.kind());
	}

	private static Kind family(Kind kind) {
		return kind == Kind.DECIMAL ? Kind.INTEGER : kind;
	}
}
