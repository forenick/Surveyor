package dev.skysurveyor.progression;

// the game menus the progression tab reads (menu-scan-design.md s2, s5). the commands are a fixed list,
// nothing from data, config or the network ever becomes one. MenuScanTest pins them
public enum Menu {
	// all confirmed by nick 12-12. stats, pets + attributemenu also in SBO's jar (0.8.1-beta.7)
	STATS("Stats & Equipment", "stats", true, true, false, "gear.equipment_screen"),
	PETS("Pets", "pets", true, true, true, "gear.pets_screen"),
	ACCESSORIES("Accessory Bag", "accessories", true, true, true, "gear.bag_screen"),
	HOTM("Heart of the Mountain", "hotm", true, true, false, "gear.hotm_screen"),
	LOADOUTS("Loadouts", "loadouts", true, true, false, "gear.loadouts_screen"),
	// no reader till a game log has this menu, so no row + no button
	ATTRIBUTES("Attribute Menu", "attributemenu", true, false, false, null);

	public final String label;
	// w/o the slash, ClientPacketListener.sendCommand adds none
	final String command;
	public final boolean confirmed;
	// false = no reader, no row, never sent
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
