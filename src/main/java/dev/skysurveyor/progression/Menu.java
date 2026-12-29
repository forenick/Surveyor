package dev.skysurveyor.progression;

// the commands stay a fixed list in the code, never built from data, config or the network
public enum Menu {
	STATS("Stats & Equipment", "stats", true, true, false, "gear.equipment_screen"),
	PETS("Pets", "pets", true, true, true, "gear.pets_screen"),
	ACCESSORIES("Accessory Bag", "accessories", true, true, true, "gear.bag_screen"),
	HOTM("Heart of the Mountain", "hotm", true, true, false, "gear.hotm_screen"),
	LOADOUTS("Loadouts", "loadouts", true, true, false, "gear.loadouts_screen"),
	ATTRIBUTES("Attribute Menu", "attributemenu", true, true, true, "gear.attributes_screen"),
	LEVELS("SkyBlock Leveling", "levels", true, true, false, "gear.levels_screen");

	public final String label;
	final String command;
	public final boolean confirmed;
	public final boolean read;
	public final boolean paged;
	public final String title;

	Menu(String label, String command, boolean confirmed, boolean read, boolean paged, String title) {
		this.label = label;
		this.command = command;
		this.confirmed = confirmed;
		this.read = read;
		this.paged = paged;
		this.title = title;
	}

	public String command() {
		return command;
	}
}
