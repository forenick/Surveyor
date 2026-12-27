package dev.skysurveyor.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import io.wispforest.owo.ui.component.TextBoxComponent;
import io.wispforest.owo.ui.core.ParentUIComponent;
import io.wispforest.owo.ui.core.UIComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.locker.Place;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.settings.WearSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class LockerShots {
	// the pictures and the plates are painted on other threads
	private static final int PAINTED = 40;

	private LockerShots() {}

	static void run(ClientGameTestContext context) {
		for (int scale : SCALES) perScale(context, scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWear(WearSettings.DEFAULTS).withCosmetics(CosmeticSettings.DEFAULTS)));
		context.setScreen(() -> null);
		setScale(context, 2);
	}

	private static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		setScale(context, scale);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWear(WearSettings.DEFAULTS).withCosmetics(CosmeticSettings.DEFAULTS)));
		context.setScreen(SurveyorScreen::new);
		clickButton(context, "Locker");
		painted(context, "locker-new" + end);
		locked(context, end);
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withWear(s.wear().withUnlocked(true))));
		context.waitTicks(5);
		equip(context, Place.HAT, "gemcrown");
		painted(context, "locker-hats" + end);
		equip(context, Place.BACK, "gemwings");
		painted(context, "locker-back" + end);
		turn(context);
		painted(context, "locker-turned" + end);
		equip(context, Place.PET, "icewhelp");
		painted(context, "locker-pets" + end);
		equip(context, Place.AROUND, "keyring");
		painted(context, "locker-around" + end);
		equip(context, Place.GROUND, "compassrose");
		painted(context, "locker-ground" + end);
		if (CosmeticSettings.NAMES) names(context, end);
		context.setScreen(() -> null);
	}

	private static void names(ClientGameTestContext context, String end) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withCosmetics(s.cosmetics().withPlate(Plate.MOUNTAIN).withTitle(Title.SURVEYOR))));
		click(context, id(Place.PLATE.name()), "nameplates");
		painted(context, "locker-plates" + end);
		click(context, id(Place.TITLE.name()), "titles");
		painted(context, "locker-titles" + end);
	}

	private static void locked(ClientGameTestContext context, String end) {
		click(context, id(Place.PET.name()), "pets");
		click(context, id("shaftcat"), "a locked pet");
		painted(context, "locker-locked" + end);
		reveal(context, id("hog2"), "a pet that is coming soon");
		click(context, id("hog2"), "a pet that is coming soon");
		painted(context, "locker-soon" + end);
		clickButton(context, "Locked");
		clickButton(context, "All");
		if (!Surveyor.SETTINGS.get().wear().pet().equals("none")) throw new AssertionError("A locked pet was put on");
		click(context, first(TextBoxComponent.class), "search");
		context.getInput().typeChars("crown");
		painted(context, "locker-search" + end);
		context.getInput().pressKey(InputConstants.KEY_ESCAPE);
		context.waitTicks(3);
		shown(context, id("petrock"), "the pets again after Esc");
	}

	private static void equip(ClientGameTestContext context, Place place, String item) {
		click(context, id(place.name()), place.text);
		reveal(context, id(item), item);
		click(context, id(item), item);
		clickButton(context, "Equip");
		context.waitTicks(3);
		if (!place.worn(Surveyor.SETTINGS.get()).id().equals(item)) throw new AssertionError(item + " isn't on");
	}

	private static void turn(ClientGameTestContext context) {
		double[] at = context.computeOnClient(mc -> new double[] {mc.getWindow().getScreenWidth() * 0.85, mc.getWindow().getScreenHeight() * 0.4});
		context.getInput().setCursorPos(at[0], at[1]);
		context.getInput().scroll(3);
		context.getInput().holdMouse(InputConstants.MOUSE_BUTTON_LEFT);
		context.waitTicks(2);
		context.getInput().setCursorPos(at[0] - 160, at[1]);
		context.waitTicks(2);
		context.getInput().releaseMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}

	private static void painted(ClientGameTestContext context, String name) {
		parkCursor(context);
		context.waitTicks(PAINTED);
		shot(context, name);
	}

	private static Finder id(String id) {
		return root -> find(root, id);
	}

	private static UIComponent find(UIComponent at, String id) {
		if (id.equals(at.id())) return at;
		if (!(at instanceof ParentUIComponent parent)) return null;
		for (UIComponent child : parent.children()) {
			UIComponent found = find(child, id);
			if (found != null) return found;
		}
		return null;
	}
}
