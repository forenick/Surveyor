package dev.skysurveyor.badges;

import java.util.ArrayList;
import java.util.List;

// the ids are in badges.json, renaming one takes that badge off everyone
public enum Role {
	DEVELOPER("developer", "minecraft:item/spyglass", "§cSurveyor Developer", "§7Makes the Surveyor mod.", "§c§lSPECIAL BADGE"),
	CONTRIBUTOR("contributor", "minecraft:item/golden_apple", "§6Surveyor Contributor", "§7Helped make Surveyor.", "§6§lLEGENDARY BADGE"),
	RESPECTED_MINER("respected_miner", "minecraft:item/golden_pickaxe", "§6Respected Miner", "§7Known in the mining community.",
			"§6§lLEGENDARY BADGE");

	public final String id;
	public final String sprite;
	private final String title;
	private final String lore;
	private final String rarity;

	Role(String id, String sprite, String title, String lore, String rarity) {
		this.id = id;
		this.sprite = sprite;
		this.title = title;
		this.lore = lore;
		this.rarity = rarity;
	}

	public static Role of(String id) {
		for (Role role : values()) {
			if (role.id.equals(id)) return role;
		}
		return null;
	}

	public List<String> card(String note) {
		List<String> lines = new ArrayList<>();
		lines.add(title);
		lines.add(lore);
		if (note != null && !note.isBlank()) lines.add("§7" + note.strip());
		lines.add("");
		lines.add("§8Badge from Surveyor");
		lines.add("");
		lines.add(rarity);
		return lines;
	}
}
