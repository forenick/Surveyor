package dev.skysurveyor.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.ColorPickerComponent;
import io.wispforest.owo.ui.component.DiscreteSliderComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.screen.EntryTitleScreen;
import dev.skysurveyor.screen.PerItemScreen;
import dev.skysurveyor.screen.PortalScreen;
import dev.skysurveyor.screen.ReportScreen;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.screen.Switch;
import dev.skysurveyor.settings.PerformanceSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SettingsList;
import dev.skysurveyor.sound.AlertSound;

import static dev.skysurveyor.gametest.ShotKit.*;

// Settings, driven the way a player uses it
final class SettingsPageShots {
	private static final String NAME = "ui-settings-";

	private SettingsPageShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		boolean narrow = scale > 2;
		Settings before = settings(context);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(SettingsList::resetAll));
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
		clickButton(context, "Settings");
		context.waitTicks(5);
		categories(context, end, narrow);
		picking(context, end, narrow);
		numbers(context, end, narrow);
		sounds(context, end);
		colours(context, end);
		dependent(context, end, narrow);
		slider(context, end);
		performance(context, end);
		searching(context, end, narrow);
		reset(context, end);
		titles(context, end);
		MeterShots.settings(context, end);
		otherScreens(context, end, narrow);
		opening(context, narrow);
		if (narrow) folding(context, scale, end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> before));
		// closing to the world puts the mouse in the middle, over a row of the next picture
		context.setScreen(SurveyorScreen::new);
		parkCursor(context);
	}

	private static void categories(ClientGameTestContext context, String end, boolean narrow) {
		shot(context, NAME + "coins" + end);
		for (String category : List.of("In a shaft", "Mining", "Journal", "Badges", "Cosmetics", "Looks", "Bug reports")) {
			// the sidebar has a heading called Cosmetics too
			click(context, category.equals("Cosmetics") ? lastLabel(category) : label(category), category);
			parkCursor(context);
			context.waitTicks(3);
			shot(context, NAME + category.toLowerCase(Locale.ROOT).replace(' ', '-') + end);
		}
		click(context, r -> findEnding(r, "can't tell yet"), "fine checks");
		context.waitTicks(3);
		clickLabel(context, "SkyBlock seen");
		shot(context, NAME + "check" + end);
		must(context, label("What to do"), "A check doesn't say what to do");
		click(context, label("Show less"), "show less");
		context.waitTicks(3);
		gone(context, label("SkyBlock seen"), "Show less kept the checks");
		clickLabel(context, "Coins");
		context.waitTicks(3);
		scrollIn(context, label("Ironman"), -60);
		shot(context, NAME + "coins-end" + end);
		pick(context, "Rare corpse drops in Coins / h");
		shot(context, NAME + "choice" + end);
		click(context, label("As dropped"), "option");
		context.waitTicks(3);
		check(context, s -> s.money().rareDrops().name().equals("AS_DROPPED"), "A click on an option didn't pick it");
		shot(context, NAME + "choice-picked" + end);
		if (narrow) escape(context);
	}

	private static void picking(ClientGameTestContext context, String end, boolean narrow) {
		clickLabel(context, "Mining");
		context.waitTicks(3);
		pick(context, SettingsList.COOLDOWN_ALERT);
		shot(context, NAME + "cooldown" + end);
		hover(context, label("Block early entry"), "a row");
		shot(context, NAME + "row-hover" + end);
		parkCursor(context);
		click(context, switchOf("Block early entry"), "switch");
		context.waitTicks(3);
		check(context, s -> s.mining().isBlockEarlyEntry(), "The switch didn't turn on");
		if (narrow) must(context, label("Length"), "A switch closed the picked setting");
		hover(context, sibling(label("Block early entry"), 1), "reset");
		shot(context, NAME + "reset-tip" + end);
		click(context, sibling(label("Block early entry"), 1), "reset");
		context.waitTicks(3);
		check(context, s -> !s.mining().isBlockEarlyEntry(), "Reset kept the switch on");
		// the switch answers over the whole height of its row
		edgeClick(context, switchOf("Block early entry"));
		check(context, s -> s.mining().isBlockEarlyEntry(), "A click above the switch did nothing");
		click(context, sibling(label("Block early entry"), 1), "reset");
		context.waitTicks(3);
	}

	private static void numbers(ClientGameTestContext context, String end, boolean narrow) {
		if (!has(context, label("Length"))) pick(context, SettingsList.COOLDOWN_ALERT);
		type(context, numberBox(), "45");
		context.waitTicks(20);
		check(context, s -> s.mining().cooldownSeconds() == 45, "A typed number wasn't saved after a moment");
		must(context, label("45s"), "The line in the list kept the old number");
		if (!context.computeOnClient(mc -> need(mc, numberBox(), "number box") instanceof TextBoxComponent box && box.isFocused())) throw new AssertionError("Saving a number took the box away");
		type(context, numberBox(), "abc");
		context.waitTicks(15);
		must(context, r -> findLabel(r, "Not a number…"), "Nothing says abc is no number");
		shot(context, NAME + "number-wrong" + end);
		type(context, numberBox(), "50");
		pick(context, "Mining level up");
		check(context, s -> s.mining().cooldownSeconds() == 50, "Picking another setting lost the typed number");
		pick(context, SettingsList.COOLDOWN_ALERT);
		type(context, numberBox(), "55");
		clickButton(context, "Sessions");
		check(context, s -> s.mining().cooldownSeconds() == 55, "Another page lost the typed number");
		clickButton(context, "Settings");
		context.waitTicks(3);
		must(context, label("Length"), "Coming back forgot the picked setting");
		type(context, numberBox(), "35");
		context.setScreen(() -> null);
		check(context, s -> s.mining().cooldownSeconds() == 35, "Closing the screen lost the typed number");
		open(context, "Break after");
		shot(context, NAME + "number" + end);
		type(context, numberBox(), "4");
		context.waitTicks(20);
		check(context, s -> s.journal().breakSeconds() == 240, "A setting that is a number wasn't saved");
	}

	private static void sounds(ClientGameTestContext context, String end) {
		open(context, SettingsList.COOLDOWN_ALERT);
		clickButton(context, "Pling");
		context.waitTicks(10);
		shot(context, NAME + "sounds" + end);
		click(context, label("Chime"), "Chime");
		context.waitTicks(3);
		check(context, s -> s.sounds().pick(AlertSound.COOLDOWN).equals("chime"), "The sound wasn't saved");
		reveal(context, first(DiscreteSliderComponent.class), "volume");
		dragSlider(context, 0.3, null);
		check(context, s -> Math.abs(s.sounds().volume(AlertSound.COOLDOWN) - 30) < 4, "The volume wasn't saved");
		shot(context, NAME + "sounds-picked" + end);
		escape(context);
		must(context, button("Chime"), "The button doesn't say which sound");
		must(context, label("Length"), "Esc closed more than the sounds");
		if (has(context, label("Open sounds folder"))) throw new AssertionError("Esc kept the sounds open");
		clickButton(context, "Chime");
		context.waitTicks(5);
		click(context, label("None"), "None");
		context.waitTicks(3);
		escape(context);
		must(context, button("None"), "A silent alert doesn't say so");
	}

	private static void colours(ClientGameTestContext context, String end) {
		open(context, "Fossil waypoints");
		shot(context, NAME + "colour" + end);
		int before = settings(context).waypoints().colorRgb();
		double[] at = context.computeOnClient(mc -> {
			UIComponent picker = need(mc, first(ColorPickerComponent.class), "colour picker");
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(picker.x() + picker.width() * 0.3) * scale, (picker.y() + 10) * scale, scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(at[0] + 40 * at[2], at[1] + 5 * at[2]);
		context.waitTicks(2);
		shot(context, NAME + "colour-drag" + end);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(20);
		if (settings(context).waypoints().colorRgb() == before) throw new AssertionError("The colour wasn't saved");
		click(context, sibling(label("Fossil waypoints"), 1), "colour reset");
		context.waitTicks(3);
		check(context, s -> s.waypoints().colorRgb() == before, "Reset kept the colour");
	}

	private static void dependent(ClientGameTestContext context, String end, boolean narrow) {
		open(context, SettingsList.ENTRY_TITLE);
		shot(context, NAME + "entry-title" + end);
		int indent = context.computeOnClient(mc -> need(mc, label("Title time"), "child").x() - need(mc, label("Fossil waypoints"), "row").x());
		if (indent != 10) throw new AssertionError("Title time sits " + indent + " px in, not 10");
		clickButton(context, "Title ▾");
		context.waitTicks(3);
		hover(context, inList("Chat"), "Chat option");
		shot(context, NAME + "show-in" + end);
		click(context, inList("Chat"), "Chat option");
		context.waitTicks(3);
		check(context, s -> s.entryTitle().showIn().name().equals("CHAT"), "Show in wasn't saved");
		must(context, button("Chat ▾"), "The button kept the old choice");
		click(context, switchOf(SettingsList.ENTRY_TITLE), "entry title switch");
		context.waitTicks(3);
		gone(context, label("Title time"), "A setting stayed under a parent that is off");
		shot(context, NAME + "entry-title-off" + end);
		click(context, switchOf(SettingsList.ENTRY_TITLE), "entry title switch");
		context.waitTicks(3);
		must(context, label("Title time"), "The setting under the title didn't come back");
		open(context, "Shaft summary");
		click(context, r -> last(r, "Both"), "Both");
		context.waitTicks(3);
		shot(context, NAME + "summary-both" + end);
		click(context, r -> last(r, "Off"), "Off");
		context.waitTicks(3);
		gone(context, label("Toast style"), "Toast settings stayed with the toast off");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(true))));
		open(context, "Sell to");
		shot(context, NAME + "unused" + end);
		must(context, label("Not used while Ironman is on."), "Nothing says why it isn't used");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMoney(s.money().withIronman(false))));
		context.waitTicks(3);
		click(context, switchOf("Sell offer"), "Sell offer switch");
		context.waitTicks(3);
		check(context, s -> s.money().npcOn() && s.money().offerOn(), "The Sell offer switch didn't add offers next to the NPC");
		shot(context, NAME + "sell-to" + end);
		click(context, switchOf("Sell offer"), "Sell offer switch");
		context.waitTicks(3);
		check(context, s -> s.money().npcOn() && !s.money().offerOn(), "The Sell offer switch didn't turn off");
		context.waitTicks(3);
		gone(context, label("Not used while Ironman is on."), "A change from outside isn't on the page");
	}

	private static void slider(ClientGameTestContext context, String end) {
		open(context, "Menu background");
		shot(context, NAME + "background" + end);
		int before = settings(context).looks().panels();
		dragSlider(context, 0.05, () -> {
			shot(context, NAME + "background-low" + end);
			if (settings(context).looks().panels() == 40) throw new AssertionError("The slider reached its end too early");
		});
		check(context, s -> s.looks().panels() == 45, "The slider saved another number than 45");
		must(context, label("45%"), "The line in the list kept the old number");
		shot(context, NAME + "background-saved" + end);
		reveal(context, first(DiscreteSliderComponent.class), "slider");
		hover(context, first(DiscreteSliderComponent.class), "slider");
		context.getInput().scroll(1);
		context.waitTicks(15);
		check(context, s -> s.looks().panels() == 45, "Scrolling over the slider changed the setting");
		click(context, sibling(label("Menu background"), 1), "reset");
		context.waitTicks(3);
		check(context, s -> s.looks().panels() == before, "Reset kept the slider's number");
		open(context, "Highlight");
		click(context, label("Pink"), "Pink");
		context.waitTicks(3);
		shot(context, NAME + "highlight" + end);
		check(context, s -> s.looks().highlight().name().equals("PINK"), "The highlight wasn't saved");
		open(context, "Christmas look");
		click(context, r -> last(r, "On"), "On");
		context.waitTicks(3);
		shot(context, NAME + "christmas" + end);
	}

	private static void performance(ClientGameTestContext context, String end) {
		context.runOnClient(mc -> mc.options.improvedTransparency().set(true));
		open(context, "Video settings");
		must(context, label("1 costs fps"), "Improved Transparency isn't on the page");
		shot(context, NAME + "video" + end);
		there(context, "Open Video Settings", VideoSettingsScreen.class);
		context.runOnClient(mc -> mc.options.improvedTransparency().set(false));
		open(context, "Surveyor's frame time");
		shot(context, NAME + "frame-time" + end);
		open(context, SettingsList.FAR_ARMOR);
		dragSlider(context, 0.99, null);
		check(context, s -> s.performance().armorFrom() == 64 && !s.performance().farArmor(), "The distance wasn't saved, or turned the setting on");
		shot(context, NAME + "far-armor" + end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPerformance(s.performance().withFarPlayers(true))));
		open(context, SettingsList.FAR_PLAYERS);
		must(context, label("Starts once you type /p list, so your party stays."), "Nothing says why Far players waits");
		shot(context, NAME + "far-players" + end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withPerformance(PerformanceSettings.DEFAULTS)));
	}

	private static void searching(ClientGameTestContext context, String end, boolean narrow) {
		open(context, SettingsList.MONEY);
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("toast");
		context.waitTicks(5);
		shot(context, NAME + "search" + end);
		must(context, label("Toast style"), "The search doesn't show settings that are folded away");
		gone(context, label("Ironman"), "The search kept the category");
		backspace(context, 5);
		context.getInput().typeChars("price");
		context.waitTicks(5);
		shot(context, NAME + "search-price" + end);
		pick(context, "Upgrade prices");
		shot(context, NAME + "search-picked" + end);
		if (narrow) {
			escape(context);
			gone(context, label("The lowest sell offer."), "Esc kept the setting open");
		}
		must(context, label("Upgrade prices"), "Esc left the search too early");
		escape(context);
		must(context, label("Ironman"), "Esc didn't leave the search");
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("edit hud");
		context.waitTicks(5);
		must(context, label("Edit HUD is…"), "The search doesn't know Edit HUD");
		backspace(context, 8);
		context.getInput().typeChars("zzz");
		context.waitTicks(5);
		shot(context, NAME + "search-none" + end);
		clickLabel(context, "Looks");
		context.waitTicks(3);
		must(context, label("Menu background"), "A category didn't end the search");
	}

	private static void reset(ClientGameTestContext context, String end) {
		hover(context, button("Reset all"), "Reset all");
		shot(context, NAME + "reset-all" + end);
		clickButton(context, "Reset all");
		context.waitTicks(3);
		hover(context, button("Really reset all?"), "Really reset all");
		shot(context, NAME + "reset-all-armed" + end);
		clickLabel(context, "Coins");
		context.waitTicks(3);
		must(context, button("Reset all"), "A click elsewhere kept the reset armed");
		check(context, s -> s.looks().highlight().name().equals("PINK"), "One click reset everything");
		clickButton(context, "Reset all");
		context.waitTicks(3);
		clickButton(context, "Really reset all?");
		context.waitTicks(3);
		if (!context.computeOnClient(mc -> SettingsList.allDefault(Surveyor.SETTINGS.get()))) throw new AssertionError("Reset all left something");
		shot(context, NAME + "reset-done" + end);
	}

	private static void titles(ClientGameTestContext context, String end) {
		open(context, SettingsList.PITY_ALERT);
		shot(context, NAME + "title" + end);
		Finder title = r -> boxWith(r, "&cPity not going up");
		type(context, title, "&dPity stuck");
		context.waitTicks(15);
		check(context, s -> s.titles().title(AlertText.PITY).equals("&dPity stuck"), "The typed title wasn't saved");
		reveal(context, button("Reset text"), "Reset text");
		shot(context, NAME + "title-typed" + end);
		click(context, button("Reset text"), "Reset text");
		context.waitTicks(3);
		check(context, s -> s.titles().isDefault(AlertText.PITY), "Reset text kept the title");
		must(context, title, "Reset text kept the text in the box");
		type(context, title, "Typed and closed");
		context.setScreen(() -> null);
		check(context, s -> s.titles().title(AlertText.PITY).equals("Typed and closed"), "Closing right after typing lost the title");
		open(context, SettingsList.PITY_ALERT);
		clickButton(context, "Reset all");
		context.waitTicks(3);
		clickButton(context, "Really reset all?");
		context.waitTicks(3);
		must(context, title, "Reset all kept the old title in its box");
		open(context, SettingsList.DEPLOYABLE_ALERT);
		click(context, sibling(label("Title text"), 2), "title info");
		context.waitTicks(3);
		must(context, r -> findLabel(r, "& and a code…"), "The info icon shows nothing");
		shot(context, NAME + "title-info" + end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withTitles(s.titles().reset(AlertText.PITY))));
	}

	private static void otherScreens(ClientGameTestContext context, String end, boolean narrow) {
		open(context, SettingsList.PORTAL_WAYPOINT);
		shot(context, NAME + "portal" + end);
		there(context, "Edit", PortalScreen.class);
		must(context, button("Edit"), "The portal screen didn't come back to its setting");
		open(context, SettingsList.ENTRY_TITLE);
		there(context, "Edit", EntryTitleScreen.class);
		open(context, "Per item");
		shot(context, NAME + "per-item" + end);
		there(context, "Edit", PerItemScreen.class);
		must(context, label("Everything follows Sell to."), "Per item didn't come back to its setting");
		open(context, SettingsList.DEV);
		clickButton(context, "Make a report");
		context.waitTicks(10);
		shown(context, buttonStarting("◀"), "the way back from the report");
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof ReportScreen)) throw new AssertionError("The report didn't open");
		context.waitTicks(20);
		click(context, buttonStarting("◀"), "back");
		context.waitTicks(5);
		if (context.computeOnClient(mc -> mc.gui.screen() instanceof ReportScreen)) click(context, buttonStarting("◀"), "back");
		context.waitTicks(5);
		must(context, button("Open folder"), "The report didn't come back to Bug reports");
	}

	private static void there(ClientGameTestContext context, String button, Class<? extends Screen> screen) {
		click(context, button(button), button);
		context.waitTicks(10);
		if (!context.computeOnClient(mc -> screen.isInstance(mc.gui.screen()))) throw new AssertionError(button + " didn't open " + screen.getSimpleName());
		escape(context);
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof SurveyorScreen)) throw new AssertionError(screen.getSimpleName() + " didn't come back");
	}

	private static void opening(ClientGameTestContext context, boolean narrow) {
		open(context, SettingsList.LOOKS);
		must(context, label("Menu background"), "It didn't open on a category");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(s.entryTitle().withShow(false))));
		open(context, "Title time");
		must(context, label("Show in"), "A setting that is folded away didn't open on its parent");
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withEntryTitle(s.entryTitle().withShow(true))));
		Screen parent = context.computeOnClient(mc -> SurveyorScreen.settings(null, null));
		context.setScreen(() -> SurveyorScreen.settings(parent, "New session after"));
		context.waitTicks(5);
		if (!inView(context, label("New session after"))) throw new AssertionError("The setting it opened on is out of sight");
		if (narrow) escape(context);
		escape(context);
		if (context.computeOnClient(mc -> mc.gui.screen()) != parent) throw new AssertionError("Esc didn't go back to the screen it came from");
	}

	private static void folding(ClientGameTestContext context, int scale, String end) {
		open(context, SettingsList.MINING);
		pick(context, "Deployable alert");
		context.waitTicks(3);
		if (!inView(context, label("Deployable alert"))) throw new AssertionError("The picked setting is out of sight");
		shot(context, NAME + "long-fold" + end);
		clickLabel(context, "Deployable alert");
		context.waitTicks(3);
		gone(context, label("Title text"), "A second click kept the setting open");
		pick(context, "Mining level up");
		escape(context);
		gone(context, label("Title text"), "Esc kept the setting open");
		if (!context.computeOnClient(mc -> mc.gui.screen() instanceof SurveyorScreen)) throw new AssertionError("Esc closed the screen");
		if (scale == 4) {
			clickButton(context, "");
			context.waitTicks(3);
			shot(context, NAME + "folded" + end);
			clickButton(context, "Settings");
			context.waitTicks(3);
			must(context, button("Sessions"), "The sidebar didn't unfold");
		}
	}

	private static Settings settings(ClientGameTestContext context) {
		return context.computeOnClient(mc -> Surveyor.SETTINGS.get());
	}

	static void open(ClientGameTestContext context, String at) {
		context.setScreen(() -> SurveyorScreen.settings(null, at));
		context.waitTicks(5);
	}

	private static void pick(ClientGameTestContext context, String setting) {
		click(context, label(setting), setting);
		context.waitTicks(3);
	}

	private static UIComponent last(UIComponent root, String text) {
		return lastLabel(text).find(root);
	}

	private static Finder switchOf(String setting) {
		return r -> firstOf(up(label(setting), 1).find(r), Switch.class);
	}

	private static Finder numberBox() {
		return r -> {
			List<UIComponent> boxes = new ArrayList<>();
			allOf(r, TextBoxComponent.class, boxes);
			return boxes.size() > 1 ? boxes.get(1) : null;
		};
	}

	private static void edgeClick(ClientGameTestContext context, Finder toggle) {
		double[] at = context.computeOnClient(mc -> {
			UIComponent row = need(mc, toggle, "switch").parent();
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(row.x() + 2) * scale, (row.y() + 1) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(3);
	}

	private static void dragSlider(ClientGameTestContext context, double to, Runnable held) {
		double[] at = context.computeOnClient(mc -> {
			UIComponent slider = need(mc, first(DiscreteSliderComponent.class), "slider");
			int scale = mc.getWindow().getGuiScale();
			return new double[]{(slider.x() + slider.width() * 0.6) * scale, (slider.y() + slider.height() / 2.0) * scale, (slider.x() + 4 + (slider.width() - 8) * to) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(at[2], at[1]);
		context.waitTicks(1);
		if (held != null) held.run();
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
		parkCursor(context);
		context.waitTicks(3);
	}

	private static void type(ClientGameTestContext context, Finder box, String text) {
		click(context, box, text);
		context.getInput().pressKey(InputConstants.KEY_END);
		backspace(context, 30);
		context.getInput().typeChars(text);
		context.waitTicks(2);
	}

	private static void escape(ClientGameTestContext context) {
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(5);
	}

	private static boolean inView(ClientGameTestContext context, Finder finder) {
		return context.computeOnClient(mc -> {
			UIComponent part = finder.find(root(mc));
			return part != null && part.y() >= 0 && part.y() + part.height() <= mc.getWindow().getGuiScaledHeight() && root(mc) instanceof ParentUIComponent all
					&& all.childAt(part.x() + 2, part.y() + 2) == part;
		});
	}

	private static void check(ClientGameTestContext context, Function<Settings, Boolean> right, String wrong) {
		if (!right.apply(settings(context))) throw new AssertionError(wrong);
	}

	private static void must(ClientGameTestContext context, Finder finder, String wrong) {
		if (!has(context, finder)) throw new AssertionError(wrong);
	}

	private static void gone(ClientGameTestContext context, Finder finder, String wrong) {
		if (has(context, finder)) throw new AssertionError(wrong);
	}
}
