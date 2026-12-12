package dev.skysurveyor.progression;

// the game menus the progression tab reads (menu-scan-design.md s2, s5). the commands are a fixed list,
// nothing from data, config or the network ever becomes one. MenuCommandsTest pins them
public enum Menu {
	// from SBO's jar (0.8.1-beta.7): MenuGuide + StatsMenuReader send "stats", PetReader "pets"
	STATS("Stats & Equipment", "stats", true, true, false, "gear.equipment_screen"),
	PETS("Pets", "pets", true, true, true, "gear.pets_screen"),

	// unconfirmed, no button till Nick says the command is right. flip confirmed to turn one on
	ACCESSORIES("Accessory Bag", "accessories", false, true, true, "gear.bag_screen"),
	HOTM("Heart of the Mountain", "hotm", false, true, false, "gear.hotm_screen"),
	LOADOUTS("Loadouts", "loadouts", false, true, false, "gear.loadouts_screen"),
	// no reader (mining shards only seen maxed, design s6), no row
	HUNTING_BOX("Hunting Box", "huntingbox", false, false, false, null);

	public final String label;
	// w/o the slash, ClientPacketListener.sendCommand adds none
	final String command;
	public final boolean confirmed;
	// false = no reader, no row on the tab
	public final boolean read;
	// every (n/m) page counts. loadouts only needs page 1 (the worn set)
	public final boolean paged;
	// title pattern, page + of groups when paged. null = no reader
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
