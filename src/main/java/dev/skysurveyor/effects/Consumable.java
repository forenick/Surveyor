package dev.skysurveyor.effects;

import dev.skysurveyor.detection.TextPatterns;

// saved ids, never rename
public enum Consumable {
	PRISTINE_POTATO("pristine_potato", "Pristine Potato", "Chilled Pristine Potato"),
	FILET_O_FORTUNE("filet_o_fortune", "Filet O' Fortune", "Filet O' Fortune"),
	COLD_RESISTANCE("cold_resistance", "Cold Resistance", "Cold Resistance potion"),
	FIESTA_FLASK("fiesta_flask", "Fiesta Flask", "Fiesta Flask");

	private final String id;
	private final String label;
	private final String item;

	Consumable(String id, String label, String item) {
		this.id = id;
		this.label = label;
		this.item = item;
	}

	public String item() {
		return item;
	}

	public String id() {
		return id;
	}

	public String label() {
		return label;
	}

	public static Consumable byId(String id) {
		for (Consumable c : values()) {
			if (c.id.equals(id)) return c;
		}
		return null;
	}

	public static Consumable ofItem(TextPatterns patterns, String name) {
		for (Consumable c : values()) {
			if (patterns.matches("consumable." + c.id, name)) return c;
		}
		return null;
	}

	public static Consumable ofEffect(TextPatterns patterns, String effect) {
		for (Consumable c : values()) {
			if (patterns.matches("effect." + c.id, effect)) return c;
		}
		return null;
	}
}
