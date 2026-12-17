package dev.skysurveyor.detection;

public record Pet(String name, int level, char rarity) {
	public static final Pet NONE = new Pet("", 0, ' ');

	public double perfection() {
		return name.equals("Glacite Golem") && rarity == '6' ? level / 100.0 : 0;
	}
}
