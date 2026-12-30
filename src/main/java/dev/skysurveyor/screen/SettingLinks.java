package dev.skysurveyor.screen;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.wispforest.owo.ui.component.LabelComponent;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.container.UIContainers;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.money.ItemPanel;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.settings.MoneySettings;
import dev.skysurveyor.settings.Setting.Action;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.util.DataFolder;

import static dev.skysurveyor.screen.ScreenParts.label;

// the settings that have a screen or folder of their own
final class SettingLinks {
	private SettingLinks() {
	}

	static void run(Action action, Screen from) {
		Minecraft minecraft = Minecraft.getInstance();
		switch (action.id()) {
			case SettingsList.PER_ITEM -> minecraft.gui.setScreen(new PerItemScreen(from));
			case SettingsList.MAKE_REPORT -> minecraft.gui.setScreen(new ReportScreen(from));
			case SettingsList.OPEN_LOGS -> {
				Path data = minecraft.gameDirectory.toPath().resolve(DataFolder.NAME);
				ScreenParts.openFolder(Surveyor.EVENT_LOG, "game logs", () -> DataFolder.logs(data));
			}
			case SettingsList.VIDEO_SETTINGS -> minecraft.gui.setScreen(new VideoSettingsScreen(from, minecraft, minecraft.options));
			case SettingsList.DELETE_DATA -> minecraft.gui.setScreen(new ConfirmScreen(yes -> {
				if (yes) Surveyor.COSMETICS.delete();
				minecraft.gui.setScreen(from);
			}, Component.literal("Delete your data?"), Component.literal("Your title goes too.")));
			default -> {
			}
		}
	}

	static void open(String panel, Screen from) {
		Minecraft minecraft = Minecraft.getInstance();
		if (SettingsList.PORTAL_PANEL.equals(panel)) minecraft.gui.setScreen(new PortalScreen(from));
		if (SettingsList.ENTRY_TITLE_PANEL.equals(panel)) minecraft.gui.setScreen(new EntryTitleScreen(from));
	}

	// what the player set per item, one line each
	static List<UIComponent> perItem(MoneySettings money, Font font, int width) {
		ItemRules rules = money.rules();
		if (rules.isEmpty()) {
			LabelComponent all = label("§7Everything follows Sell to.");
			all.horizontalSizing(Sizing.fixed(width));
			all.margins(Insets.top(4));
			return List.of(all);
		}
		Map<String, String> names = new HashMap<>();
		Surveyor.MONEY.allItemIds().forEach((name, id) -> names.putIfAbsent(id, name));
		List<UIComponent> rows = new ArrayList<>();
		for (Map.Entry<String, ItemRules.Rule> rule : rules.rules().entrySet()) {
			ItemRules.Rule r = rule.getValue();
			String state = Boolean.FALSE.equals(r.count()) ? "§8not counted"
					: r.sell() != null ? (money.isIronman() ? "§8" : "§e") + PerItemScreen.chip(r.sell()) : "§fcounted";
			FlowLayout row = UIContainers.horizontalFlow(Sizing.fixed(width), Sizing.content());
			if (rows.isEmpty()) row.margins(Insets.top(4));
			String name = ItemPanel.name(rule.getKey(), names.getOrDefault(rule.getKey(), rule.getKey()));
			row.child(label("§f" + ScreenParts.clip(font, name, width - font.width(ScreenParts.strip(state)) - 6)));
			row.child(UIContainers.horizontalFlow(Sizing.expand(), Sizing.fixed(1)));
			row.child(label(state));
			rows.add(row);
		}
		return rows;
	}
}
