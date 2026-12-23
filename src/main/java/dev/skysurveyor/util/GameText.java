package dev.skysurveyor.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public final class GameText {
	private GameText() {
	}

	public static String skyblockId(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? null : data.copyTag().getString("id").orElse(null);
	}

	// the player's own inventory is a container screen too
	public static AbstractContainerScreen<?> container(Screen screen) {
		return screen instanceof AbstractContainerScreen<?> shown && !(screen instanceof InventoryScreen)
				&& !(screen instanceof CreativeModeInventoryScreen) ? shown : null;
	}

	public static List<String> lore(ItemStack stack) {
		ItemLore lore = stack.get(DataComponents.LORE);
		return lore == null ? List.of() : lore.lines().stream().map(TextUtil::toLegacy).toList();
	}

	public static List<String> scoreboardLines(Scoreboard scoreboard) {
		Objective objective = scoreboard.getDisplayObjective(DisplaySlot.SIDEBAR);
		List<String> lines = new ArrayList<>();
		if (objective != null) {
			lines.add(TextUtil.toLegacy(objective.getDisplayName()));
			scoreboard.listPlayerScores(objective).stream()
					.filter(entry -> !entry.isHidden())
					.sorted(Comparator.comparingInt(PlayerScoreEntry::value).reversed()
							.thenComparing(PlayerScoreEntry::owner, String.CASE_INSENSITIVE_ORDER))
					.forEach(entry -> {
						PlayerTeam team = scoreboard.getPlayersTeam(entry.owner());
						lines.add(TextUtil.toLegacy(PlayerTeam.formatNameForTeam(team, entry.ownerName())));
					});
		}
		return lines;
	}

	public static List<String> tabListLines(Minecraft client) {
		return tabListEntries(client).stream().map(info -> tabListLine(client, info)).toList();
	}

	public static List<PlayerInfo> tabListEntries(Minecraft client) {
		ClientPacketListener connection = client.getConnection();
		if (connection == null) return List.of();
		return connection.getListedOnlinePlayers().stream()
				.sorted(Comparator.comparing((PlayerInfo info) -> info.getTeam() == null ? "" : info.getTeam().getName())
						.thenComparing(info -> info.getProfile().name(), String.CASE_INSENSITIVE_ORDER))
				.toList();
	}

	public static String tabListLine(Minecraft client, PlayerInfo info) {
		return TextUtil.toLegacy(client.gui.hud.getTabList().getNameForDisplay(info));
	}
}
