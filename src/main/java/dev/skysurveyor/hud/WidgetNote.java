package dev.skysurveyor.hud;

import java.util.List;

public enum WidgetNote {
	EFFECTS(List.of("§cEffects widget not in tab", "§7Turn it on in /tab, 5+ effects"), false),
	PITY(List.of("§cPity widget not in tab", "§7Turn it on in /tab"), true),
	ABILITY(List.of("§cPickaxe Ability widget not in tab", "§7Turn it on in /tab"), false);

	private final List<String> text;
	private final boolean hidesLine;

	WidgetNote(List<String> text, boolean hidesLine) {
		this.text = text;
		this.hidesLine = hidesLine;
	}

	public List<String> text() {
		return text;
	}

	public boolean hidesLine() {
		return hidesLine;
	}

	public boolean covers(HudValue value) {
		return switch (this) {
			case EFFECTS -> value.consumable() != null;
			case PITY -> value == HudValue.PITY;
			case ABILITY -> value == HudValue.PICKAXE_ABILITY;
		};
	}
}
