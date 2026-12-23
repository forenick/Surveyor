package dev.skysurveyor.gametest;

import java.util.List;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EntryTemplate;
import dev.skysurveyor.money.ItemRules;
import dev.skysurveyor.money.ShaftValue;
import dev.skysurveyor.screen.EntryTitleScreen;
import dev.skysurveyor.screen.PerItemScreen;
import dev.skysurveyor.screen.SettingsScreen;
import dev.skysurveyor.screen.Switch;
import dev.skysurveyor.settings.EntryTitleSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class SettingsShots {
	static void perScale(ClientGameTestContext context, int scale) {
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		context.takeScreenshot("settings-scale" + scale);
		for (String[] cat : new String[][]{{"In a shaft", "shaft"}, {"Mining", "mining"}, {"Journal", "journal"}, {"Badges", "badges"}, {"Bug reports", "dev"}}) {
			clickLabel(context, cat[0]);
			context.waitTicks(10);
			context.takeScreenshot("settings-" + cat[1] + "-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withCountdownAlert(true))));
		clickLabel(context, "Mining");
		context.waitTicks(10);
		hoverLabel(context, "Ability countdown");
		shot(context, "settings-countdown-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withCountdownAlert(false))));
		clickLabel(context, "In a shaft");
		context.waitTicks(10);
		hoverLabel(context, "Shaft summary");
		shot(context, "settings-row-hover-scale" + scale);
		if (scale > 2) {
			openDrop(context, "Shaft summary");
			hover(context, inList("Toast"), "Toast option");
			shot(context, "settings-option-tip-scale" + scale);
			context.getInput().pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(5);
		}
		parkCursor(context);
		perItemShots(context, scale);
	}

	private static void perItemShots(ClientGameTestContext context, int scale) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withItemRules(ItemRules.NONE).withIronman(false))));
		clickLabel(context, "Coins");
		context.waitTicks(10);
		click(context, button("Edit"), "Per item Edit");
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof PerItemScreen)) throw new AssertionError("Edit didnt open the panel");
		shot(context, "per-item-scale" + scale);
		Finder part = up(label("Mined gems…"), 3);
		if (!has(context, part)) {
			skip("per-item-open-scale" + scale + " (no mined gems)");
			context.setScreen(() -> null);
			return;
		}
		click(context, child(child(part, 0), 0), "fold Mined gems");
		context.waitTicks(5);
		clickChip(context, child(part, 1), 1);
		clickChip(context, child(sibling(part, 1), 1), 2);
		click(context, child(sibling(part, 2), -1), "2nd gem switch");
		click(context, child(up(label("Glossy Gemstones"), 3), -1), "Glossy switch");
		context.waitTicks(5);
		ItemRules rules = context.computeOnClient(mc -> Surveyor.SETTINGS.get().money().rules());
		if (rules.get(ItemRules.part(ShaftValue.Part.MINED)).sell() != ItemRules.Sell.SELL_OFFER || rules.rules().size() != 4
				|| !Boolean.FALSE.equals(rules.get(ItemRules.part(ShaftValue.Part.GLOSSY)).count())) {
			throw new AssertionError("Panel clicks gave " + rules.rules());
		}
		shot(context, "per-item-open-scale" + scale);
		hover(context, child(child(sibling(part, 1), 0), 0), "1st gem name");
		shot(context, "per-item-hover-scale" + scale);
		parkCursor(context);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(true))));
		context.waitTicks(5);
		shot(context, "per-item-ironman-scale" + scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(false))));
		context.waitTicks(5);
		if (scale == 2) {
			clickButton(context, "Done");
			context.waitTicks(10);
			hover(context, label("Per item"), "Per item row");
			shot(context, "settings-per-item-help-scale2");
			parkCursor(context);
			click(context, button("Edit"), "Per item Edit");
			context.waitTicks(10);
		}
		clickButton(context, "Reset all");
		context.waitTicks(5);
		if (!context.computeOnClient(mc -> Surveyor.SETTINGS.get().money().rules().isEmpty())) throw new AssertionError("Reset all left rules");
		context.setScreen(() -> null);
	}

	private static void clickChip(ClientGameTestContext context, Finder chips, int i) {
		reveal(context, chips, "chips");
		double[] at = context.computeOnClient(mc -> {
			UIComponent c = need(mc, chips, "chips");
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(c.x() + c.width() * (i + 0.5) / 4) * scale, (c.y() + c.height() / 2.0) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(3);
	}

	static void entryTitles(ClientGameTestContext context) {
		EntryTemplate own = new EntryTemplate("&e&l{shaft_name}",
				List.of("&9{corpses:lapis} Lapis &6{corpses:umber} Umber &7{corpses:tungsten} Tungsten &b{corpses:vanguard} Vanguard",
						"&eEvent: &f{event}", "&7Mayhem: &f{mayhem}", "&7Dry: &f{dry}"),
				"{corpses:vanguard} >= 1 &a");
		EntryTemplate corpseLine = new EntryTemplate("{shaft_name}", List.of("{corpse_list}", "&7Mayhem: &f{mayhem}", "{event}", "{verdict}"), "");
		for (int scale : new int[] {2, 4}) {
			setScale(context, scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(s.entryTitle().withTemplate(EntryTemplate.DEFAULT))));
			context.setScreen(() -> new EntryTitleScreen(null));
			context.waitTicks(10);
			parkCursor(context);
			shot(context, "entry-title-default-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(s.entryTitle().withTemplate(own))));
			context.setScreen(() -> new EntryTitleScreen(null));
			context.waitTicks(10);
			parkCursor(context);
			shot(context, "entry-title-own-scale" + scale);
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(s.entryTitle().withTemplate(corpseLine))));
			context.setScreen(() -> new EntryTitleScreen(null));
			context.waitTicks(10);
			parkCursor(context);
			shot(context, "entry-title-corpses-scale" + scale);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(EntryTitleSettings.DEFAULTS)));
		context.setScreen(() -> null);
		setScale(context, 2);
	}

	static void extras(ClientGameTestContext context) {
		context.setScreen(() -> new SettingsScreen(null));
		context.waitTicks(10);
		clickLabel(context, "In a shaft");
		context.waitTicks(10);
		hover(context, label("Mine or skip"), "Mine or skip row");
		shot(context, "settings-help-verdict-scale2");
		parkCursor(context);
		clickLabel(context, "Journal");
		context.waitTicks(10);
		scrollIn(context, label("Fractional ticks"), -60);
		hover(context, label("Fractional ticks"), "Fractional ticks row");
		shot(context, "settings-help-ticks-scale2");
		parkCursor(context);
		clickLabel(context, "Coins");
		context.waitTicks(10);
		scrollIn(context, label("Ironman"), -60);
		context.takeScreenshot("settings-money-bottom-scale2");
		hover(context, label("Keys"), "keys row");
		shot(context, "settings-help-keys-scale2");
		hover(context, label("Sell price"), "Sell price row");
		shot(context, "settings-help-choice-scale2");
		openDrop(context, "Sell price");
		hover(context, inList("Sell offer"), "Sell offer option");
		shot(context, "settings-dropdown-scale2");
		click(context, label("Ironman"), "outside the list");
		context.waitTicks(5);
		reveal(context, label("Metal tier"), "Metal tier row");
		openDrop(context, "Metal tier");
		hover(context, inList("Plate"), "Plate option");
		shot(context, "settings-metal-tier-scale2");
		click(context, inList("Plate"), "Plate option");
		context.waitTicks(10);
		hover(context, label("Metal tier"), "Metal tier row");
		shot(context, "settings-metal-plate-scale2");
		parkCursor(context);
		reveal(context, label("Rare corpse drops in Coins / h"), "Rare drops row");
		openDrop(context, "Rare corpse drops in Coins / h");
		hover(context, inList("As dropped"), "As dropped option");
		shot(context, "settings-rare-drops-scale2");
		click(context, label("Ironman"), "outside the list");
		context.waitTicks(5);
		reveal(context, label("Vanguard sales"), "Vanguard sales row");
		hover(context, label("Vanguard sales"), "Vanguard sales row");
		shot(context, "settings-vanguard-sales-scale2");
		parkCursor(context);
		reveal(context, label("Ironman"), "Ironman row");
		hover(context, first(Switch.class), "Ironman switch");
		shot(context, "settings-toggle-tip-scale2");
		click(context, first(Switch.class), "Ironman switch");
		context.waitTicks(10);
		context.takeScreenshot("settings-ironman-on-scale2");
		hover(context, sibling(label("Ironman"), 1), "reset icon");
		shot(context, "settings-reset-tip-scale2");
		parkCursor(context);
		context.waitTicks(5);
		hover(context, button("Reset all"), "Reset all");
		shot(context, "settings-reset-all-tip-scale2");
		click(context, button("Reset all"), "Reset all");
		context.waitTicks(5);
		hover(context, button("Really reset all?"), "armed reset all");
		shot(context, "settings-reset-confirm-scale2");
		click(context, button("Really reset all?"), "Really reset all");
		context.waitTicks(10);
		context.takeScreenshot("settings-reset-done-scale2");
		hover(context, label("Bug reports"), "Bug reports entry");
		shot(context, "settings-side-hover-scale2");
		parkCursor(context);

		clickLabel(context, "In a shaft");
		context.waitTicks(10);
		for (String[] row : new String[][]{{"Entry title", "title"}, {"Fossil waypoints", "waypoint"}, {"Toast style", "toast"}}) {
			hover(context, label(row[0]), row[0]);
			shot(context, "settings-preview-" + row[1] + "-scale2");
		}
		pick(context, "Shaft summary", "Both");
		pick(context, "Toast style", "Frame");
		context.waitTicks(5);
		hover(context, label("Shaft summary"), "Shaft summary");
		shot(context, "settings-changed-both-scale2");
		hover(context, label("Toast style"), "Toast style");
		shot(context, "settings-changed-frame-scale2");
		pick(context, "Shaft summary", "Chat");
		context.waitTicks(10);
		hover(context, label("Shaft summary"), "Shaft summary");
		shot(context, "settings-folded-toast-scale2");
		click(context, first(Switch.class), "Entry title switch");
		context.waitTicks(10);
		hover(context, label("Entry title"), "Entry title");
		shot(context, "settings-folded-title-scale2");
		parkCursor(context);

		Finder swatch = child(child(up(label("Fossil waypoints"), 3), 2), 0);
		hover(context, swatch, "waypoint swatch");
		shot(context, "settings-swatch-tip-scale2");
		click(context, swatch, "waypoint swatch");
		context.waitTicks(10);
		context.takeScreenshot("settings-color-picker-scale2");
		click(context, swatch, "waypoint swatch");
		context.waitTicks(5);

		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("toast");
		context.waitTicks(10);
		context.takeScreenshot("settings-search-folded-scale2");
		backspace(context, 5);
		context.getInput().typeChars("price");
		context.waitTicks(10);
		context.takeScreenshot("settings-search-scale2");
		backspace(context, 5);
		context.getInput().typeChars("zzz");
		context.waitTicks(10);
		context.takeScreenshot("settings-search-none-scale2");
		backspace(context, 3);
		context.waitTicks(5);
		parkCursor(context);
		context.waitTicks(5);
		click(context, button("Reset all"), "Reset all");
		context.waitTicks(5);
		click(context, button("Really reset all?"), "Really reset all");
		context.waitTicks(10);

		clickLabel(context, "Bug reports");
		context.waitTicks(10);
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("keep");
		context.waitTicks(10);
		context.takeScreenshot("settings-search-keep-scale2");
		backspace(context, 4);
		context.waitTicks(5);
		pick(context, "Auto-log", "Off");
		context.waitTicks(10);
		pick(context, "Auto-log", "Mining areas");
		context.waitTicks(10);
		context.takeScreenshot("settings-dev-auto-scale2");
		int indent = context.computeOnClient(mc -> findLabel(root(mc), "Keep game logs").x() - findLabel(root(mc), "Auto-log").x());
		if (indent != 10) throw new AssertionError("Keep game logs sits " + indent + " px in, not 10");
		hoverLabel(context, "Developer log");
		context.waitTicks(5);
		hover(context, sibling(nthLabel("Developer log", 1), 1), "developer log info icon");
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(5);
		context.takeScreenshot("settings-dev-log-info-scale2");
		click(context, r -> firstOf(up(label("Developer log"), 3).find(r), Switch.class), "Developer log switch");
		context.waitTicks(5);
		hoverLabel(context, "Log screens");
		shot(context, "settings-dev-log-on-scale2");
		click(context, r -> firstOf(up(label("Developer log"), 3).find(r), Switch.class), "Developer log switch off");
		context.waitTicks(5);
		pick(context, "Auto-log", "Off");
		context.waitTicks(10);

		click(context, button("Edit HUD"), "Edit HUD");
		context.waitTicks(10);
		context.takeScreenshot("settings-hud-editor-scale2");
		click(context, button("Done"), "Edit HUD done");
		context.waitTicks(10);
		context.takeScreenshot("settings-hud-back-scale2");
	}
}
