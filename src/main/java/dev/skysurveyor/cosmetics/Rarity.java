package dev.skysurveyor.cosmetics;

// the game's own words and colours, from easy to hard to get
public enum Rarity {
	COMMON("Common", 'f'),
	UNCOMMON("Uncommon", 'a'),
	RARE("Rare", '9'),
	EPIC("Epic", '5'),
	LEGENDARY("Legendary", '6'),
	MYTHIC("Mythic", 'd'),
	SPECIAL("Special", 'c'),
	// not out yet, last so the Locker puts it after everything you can get
	SOON("Coming soon", '7');

	public final String text;
	public final char colour;

	Rarity(String text, char colour) {
		this.text = text;
		this.colour = colour;
	}
}
