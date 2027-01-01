package dev.skysurveyor.gametest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.TextBoxComponent;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.progression.Gear;
import dev.skysurveyor.progression.HotmTree;
import dev.skysurveyor.progression.LiveHotmPlans;
import dev.skysurveyor.progression.Menu;
import dev.skysurveyor.screen.MenuGuideOverlay;
import dev.skysurveyor.screen.SurveyorScreen;

import static dev.skysurveyor.gametest.ShotKit.*;
import static dev.skysurveyor.gametest.TestMenus.AT;
import static dev.skysurveyor.gametest.UpgradeShots.escape;
import static dev.skysurveyor.gametest.UpgradeShots.must;

final class HotmShots {
	private static final String NAME = "ui-hotm-";
	private static final String TREE = "Shaft gems";
	private static final int LEFT = InputConstants.MOUSE_BUTTON_LEFT;
	private static final int RIGHT = InputConstants.MOUSE_BUTTON_RIGHT;

	private HotmShots() {}

	static void perScale(ClientGameTestContext context, int scale) {
		String end = "-scale" + scale;
		String gear = context.computeOnClient(mc -> Surveyor.PROGRESSION.gear().toJson().toString());
		notRead(context, end);
		feed(context);
		open(context);
		check(plan(context, p -> p.tree().equals("crystaline")), "The planner opened on another tree");
		shot(context, NAME + "yours" + end);
		if (has(context, button("Open HOTM"))) throw new AssertionError("Nothing is planned, but there is something to buy");
		clicks(context, end);
		planned(context, end);
		inMenu(context, end);
		help(context, end);
		saves(context, end);
		codes(context, end, scale == 4);
		reset(context, end);
		trees(context, end);
		best(context, end);
		if (scale == 2) seeThrough(context);
		if (scale == 4) {
			folded(context, end);
			smallWindow(context);
		}
		context.runOnClient(mc -> {
			plans().startOver();
			List.copyOf(plans().saved().keySet()).forEach(plans()::deleteTree);
		});
		UpgradeShots.gear(context, Gear.fromJson(gear));
		context.setScreen(() -> null);
		context.waitTicks(20);
	}

	private static LiveHotmPlans plans() {
		return Surveyor.HOTM_PLANS;
	}

	private static <T> T plan(ClientGameTestContext context, Function<LiveHotmPlans, T> of) {
		return context.computeOnClient(mc -> of.apply(plans()));
	}

	private static void check(boolean ok, String wrong) {
		if (!ok) throw new AssertionError(wrong);
	}

	private static void open(ClientGameTestContext context) {
		context.setScreen(SurveyorScreen::new);
		context.waitTicks(5);
		clickButton(context, "HOTM");
		context.waitTicks(20);
	}

	private static void notRead(ClientGameTestContext context, String end) {
		open(context);
		check(plan(context, p -> p.tree() == null), "The seed has a tree already");
		must(context, label("Heart of the Mountain"), "Nothing to open before the menu was read");
		check(!context.computeOnClient(mc -> find(root(mc), "Open").active()), "The menu can be opened without SkyBlock");
		shot(context, NAME + "open" + end);
		context.runOnClient(mc -> MenuGuideOverlay.started(Menu.HOTM, UpgradeShots.back(mc.gui.screen(), "HotmPage")));
		context.setScreen(() -> TestMenus.pages("Heart of the Mountain"));
		context.waitTicks(10);
		context.setScreen(() -> null);
		context.waitTicks(20);
		check(context.computeOnClient(mc -> mc.gui.screen() instanceof SurveyorScreen), "Closing the menu didn't bring the page back");
		must(context, label("Heart of the Mountain"), "The menu came back to another page");
	}

	private static void feed(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			Surveyor.PROGRESSION.gear().hotm(10, 0, AT);
			TestMenus.feed("HOTM 1", true, TestMenus.SHAFT, List.of("Keep It Cool"), AT);
			TestMenus.feed("crystaline", false, TestMenus.TUNNEL, List.of(), AT + 1);
			Surveyor.PROGRESSION.upgradesChanged();
		});
		context.waitTicks(20);
		context.runOnClient(mc -> {
			if (!plans().tree().equals("crystaline")) plans().swap();
			plans().startOver();
		});
		context.waitTicks(20);
	}

	private static void clicks(ClientGameTestContext context, String end) {
		press(context, "Professional", LEFT, 0);
		level(context, "Professional", 2);
		press(context, "Professional", LEFT, InputConstants.MOD_SHIFT);
		level(context, "Professional", 12);
		press(context, "Professional", RIGHT, 0);
		level(context, "Professional", 11);
		parkCursor(context);
		shot(context, NAME + "half" + end);
		press(context, "Professional", LEFT, InputConstants.MOD_CONTROL);
		level(context, "Professional", 140);
		int dug = plan(context, p -> p.plan().levels().size());
		press(context, "Professional", RIGHT, InputConstants.MOD_SHIFT);
		check(plan(context, p -> p.plan().levels().size()) < dug, "Shift + right-click took nothing out");
		slot(context, 7, 10);
		context.getInput().pressMouse(LEFT);
		context.waitTicks(5);
		check(plan(context, p -> p.view().changes().done()), "Start over kept the plan");
	}

	private static void planned(ClientGameTestContext context, String end) {
		context.runOnClient(mc -> TestMenus.MAXED.forEach(HotmShots::max));
		context.waitTicks(20);
		parkCursor(context);
		shot(context, "ui-hotm" + end);
		must(context, label("Next"), "The plan has no steps");
		perk(context, "Speedy Mineman");
		shot(context, NAME + "perk" + end);
		String next = plan(context, p -> p.next().perk().name());
		hover(context, label(next), next);
		shot(context, NAME + "row" + end);
		slot(context, 4, 10);
		shot(context, NAME + "left" + end);
		parkCursor(context);
	}

	private static void inMenu(ClientGameTestContext context, String end) {
		check(!context.computeOnClient(mc -> find(root(mc), "Open HOTM").active()), "The menu can be opened without SkyBlock");
		check(outlined(context), "The menu shows nothing");
		open(context);
	}

	private static boolean outlined(ClientGameTestContext context) {
		context.setScreen(() -> TestMenus.hotm(5));
		context.waitTicks(10);
		return context.computeOnClient(mc -> plans().menu((ContainerScreen) mc.gui.screen()) != null);
	}

	private static void help(ClientGameTestContext context, String end) {
		clickButton(context, "?");
		shot(context, NAME + "help" + end);
		must(context, label("takes it out"), "No help for the clicks");
		escape(context);
		must(context, button("Saved trees"), "Esc didn't go back from the help");
	}

	private static void saves(ClientGameTestContext context, String end) {
		clickButton(context, "Saved trees");
		shot(context, NAME + "no-saves" + end);
		type(context, TREE);
		context.getInput().pressKey(InputConstants.KEY_RETURN);
		context.waitTicks(5);
		check(plan(context, p -> p.saved().containsKey(TREE)), "Enter saved nothing");
		context.runOnClient(mc -> plans().change(plans().plan().down(perk("Mole"), 100)));
		context.waitTicks(5);
		type(context, "Powder with a very long tree name");
		clickButton(context, "Save");
		check(plan(context, p -> p.saved().size() == 2 && p.saved().values().stream().anyMatch(p::planned)), "The Save button saved nothing");
		type(context, TREE);
		must(context, button("Overwrite"), "A name that's taken doesn't say Overwrite");
		context.runOnClient(mc -> plans().change(plans().plan().down(perk("Mole"), 10)));
		context.waitTicks(5);
		must(context, r -> boxWith(r, TREE), "A new plan lost the typed name");
		parkCursor(context);
		shot(context, NAME + "saves" + end);
		click(context, label(TREE), TREE);
		context.waitTicks(5);
		check(plan(context, p -> p.planned(p.saved().get(TREE))), "The saved tree wasn't loaded");
		must(context, button("Saved trees"), "Loading a tree kept Saved trees open");
		clickButton(context, "Saved trees");
		click(context, label("x"), "x");
		must(context, label("Delete it?"), "A tree goes without asking");
		check(plan(context, p -> p.saved().size() == 2), "One click deleted a tree");
		click(context, label("x"), "x");
		check(plan(context, p -> p.saved().size() == 1), "The x deleted nothing");
		clickButton(context, "Done");
		must(context, button("Saved trees"), "Done kept Saved trees open");
	}

	private static void codes(ClientGameTestContext context, String end, boolean small) {
		String copy = small ? "Copy" : "Copy code";
		String paste = small ? "Paste" : "Paste code";
		clickButton(context, "Saved trees");
		var planned = plan(context, p -> p.plan().levels());
		clickButton(context, copy);
		must(context, button("Copied"), "Copy doesn't say it copied");
		String code = context.computeOnClient(mc -> mc.keyboardHandler.getClipboard());
		check(plan(context, p -> p.code().equals(code)), "The clipboard has another code: " + code);
		context.runOnClient(mc -> plans().change(plans().plan().down(perk("Mining Speed"), 7)));
		context.waitTicks(5);
		clickButton(context, paste);
		context.waitTicks(5);
		check(plan(context, p -> p.plan().levels().equals(planned)), "The code gave another tree");
		clickButton(context, "Saved trees");
		context.runOnClient(mc -> mc.keyboardHandler.setClipboard("no code"));
		clickButton(context, paste);
		must(context, label("Not a tree code"), "A wrong code says nothing");
		shot(context, NAME + "paste-wrong" + end);
		escape(context);
		must(context, button("Saved trees"), "Esc didn't close Saved trees");
	}

	private static void reset(ClientGameTestContext context, String end) {
		// the menu of the step before took the tunnels from this tree
		context.runOnClient(mc -> {
			TestMenus.feed("crystaline", false, TestMenus.TUNNEL, List.of(), AT + 2);
			Surveyor.PROGRESSION.upgradesChanged();
		});
		context.waitTicks(20);
		context.runOnClient(mc -> plans().startOver());
		context.waitTicks(5);
		press(context, "Surveyor", RIGHT, InputConstants.MOD_SHIFT);
		context.waitTicks(10);
		parkCursor(context);
		counted(context);
		shot(context, NAME + "reset" + end);
		must(context, label(end.endsWith("4") ? "Reset" : "Needs a reset"), "Taking a perk out doesn't ask for a reset");
		var before = plan(context, p -> p.plan().levels());
		slot(context, 7, 10);
		context.waitTicks(5);
		shot(context, NAME + "tnt" + end);
		context.getInput().pressMouse(RIGHT);
		context.waitTicks(20);
		check(plan(context, p -> p.plan().picked().isEmpty()), "Right-click on the TNT didn't empty the tree");
		parkCursor(context);
		counted(context);
		shot(context, NAME + "empty" + end);
		clickButton(context, "Undo");
		check(plan(context, p -> p.plan().levels().equals(before)), "Undo gave another tree");
		context.runOnClient(mc -> plans().startOver());
	}

	private static void counted(ClientGameTestContext context) {
		context.waitFor(mc -> plans().view() != null && plans().view().plan() == plans().plan());
		context.waitTicks(5);
	}

	private static void trees(ClientGameTestContext context, String end) {
		slot(context, 2, 10);
		context.getInput().pressMouse(LEFT);
		context.waitTicks(20);
		check(plan(context, p -> p.tree().equals("HOTM 1")), "The chest slot didn't change the tree");
		perk(context, "Rags to Riches");
		shot(context, NAME + "other-tree" + end);
		slot(context, 2, 10);
		context.getInput().pressMouse(LEFT);
		context.waitTicks(20);
		check(plan(context, p -> p.tree().equals("crystaline")), "The chest slot didn't change back");
		parkCursor(context);
	}

	private static void best(ClientGameTestContext context, String end) {
		context.runOnClient(mc -> {
			Surveyor.PROGRESSION.gear().hotm(10, 0, AT + 2);
			TestMenus.feed("crystaline", false, "Core of the Mountain=10", List.of(), AT + 2);
			Surveyor.PROGRESSION.upgradesChanged();
		});
		context.waitTicks(20);
		context.runOnClient(mc -> plans().startOver());
		for (int i = 0; i < 40 && !plan(context, LiveHotmPlans::hasBetter); i++) context.waitTicks(5);
		context.waitTicks(5);
		parkCursor(context);
		shot(context, NAME + "best-offer" + end);
		context.runOnClient(mc -> plans().best());
		context.waitTicks(20);
		check(plan(context, p -> p.plan().tokens() == 25 && !p.hasBetter()), "Best tree didn't fill in the tree");
		shot(context, NAME + "best" + end);
		press(context, "Mole", RIGHT, 0);
		context.waitTicks(20);
		parkCursor(context);
		shot(context, NAME + "best-less" + end);
		context.runOnClient(mc -> plans().undo());
		check(plan(context, p -> !p.hasBetter()), "Undo didn't bring the best tree back");
		context.waitTicks(20);
	}

	private static void seeThrough(ClientGameTestContext context) {
		pack(context, true);
		open(context);
		shot(context, NAME + "see-through-scale2");
		pack(context, false);
	}

	private static void pack(ClientGameTestContext context, boolean on) {
		context.runOnClient(mc -> {
			Path folder = mc.getResourcePackDirectory().resolve("see-through-chest");
			String chest = "textures/gui/container/generic_54.png";
			if (on) {
				Path file = folder.resolve("assets/minecraft/" + chest);
				try (InputStream in = mc.getResourceManager().open(Identifier.withDefaultNamespace(chest)); NativeImage image = NativeImage.read(in)) {
					for (int x = 0; x < image.getWidth(); x++) {
						for (int y = 0; y < image.getHeight(); y++) image.setPixel(x, y, ARGB.color(ARGB.alpha(image.getPixel(x, y)) / 8, image.getPixel(x, y)));
					}
					Files.createDirectories(file.getParent());
					image.writeToFile(file);
					int format = SharedConstants.RESOURCE_PACK_FORMAT_MAJOR;
					Files.writeString(folder.resolve("pack.mcmeta"), "{\"pack\":{\"description\":\"test\",\"min_format\":" + format + ",\"max_format\":" + format + "}}");
				} catch (IOException e) {
					throw new AssertionError(e);
				}
			}
			mc.getResourcePackRepository().reload();
			String id = "file/see-through-chest";
			check(on ? mc.getResourcePackRepository().addPack(id) : mc.getResourcePackRepository().removePack(id), "The pack isn't there");
			mc.reloadResourcePacks();
		});
		context.waitTicks(5);
		context.waitFor(mc -> mc.gui.overlay() == null, 1200);
		context.waitTicks(10);
	}

	private static void folded(ClientGameTestContext context, String end) {
		click(context, first(ButtonComponent.class), "fold");
		context.waitTicks(3);
		check(!has(context, button("Sessions")), "The sidebar didn't fold");
		shot(context, NAME + "folded" + end);
		perk(context, "Mole");
		context.getInput().pressMouse(RIGHT);
		context.waitTicks(5);
		check(plan(context, LiveHotmPlans::hasBetter), "The chest moved with the sidebar");
		clickButton(context, "HOTM");
		must(context, button("Sessions"), "The sidebar didn't come back");
	}

	// the smallest screen a normal window gives
	private static void smallWindow(ClientGameTestContext context) {
		if (cantResize("HOTM at 720p")) return;
		context.getInput().resizeWindow(1280, 720);
		setScale(context, 3);
		open(context);
		shot(context, NAME + "720p");
		perk(context, "Mining Speed Boost");
		shot(context, NAME + "720p-perk");
		clickButton(context, "Saved");
		shot(context, NAME + "720p-saves");
		context.getInput().resizeWindow(1920, 1080);
		setScale(context, 4);
	}

	private static HotmTree.Perk perk(String name) {
		return HotmTree.defaults().perk(name);
	}

	private static void max(String name) {
		plans().change(plans().plan().up(perk(name), 1_000));
	}

	private static void level(ClientGameTestContext context, String name, int level) {
		int is = plan(context, p -> p.plan().level(p.plan().table().perk(name)));
		check(is == level, name + " is " + is + ", not " + level);
	}

	private static void type(ClientGameTestContext context, String text) {
		click(context, first(TextBoxComponent.class), "tree name");
		backspace(context, 40);
		context.getInput().typeChars(text);
		context.waitTicks(3);
	}

	// the test's own mouse knows no Shift or Ctrl
	private static void press(ClientGameTestContext context, String name, int button, int held) {
		perk(context, name);
		context.runOnClient(mc -> {
			int scale = mc.getWindow().getGuiScale();
			MouseButtonInfo info = new MouseButtonInfo(button, held);
			mc.gui.screen().mouseClicked(new MouseButtonEvent(mc.mouseHandler.xpos() / scale, mc.mouseHandler.ypos() / scale, info), false);
		});
		context.waitTicks(5);
	}

	private static void perk(ClientGameTestContext context, String name) {
		slot(context, perk(name).column() - 1, 10 - perk(name).tier());
	}

	// from where the game puts its own six row chest, so a chest anywhere else fails every click
	private static void slot(ClientGameTestContext context, int column, int row) {
		double[] at = context.computeOnClient(mc -> {
			int scale = mc.getWindow().getGuiScale();
			int left = (mc.getWindow().getGuiScaledWidth() - 176) / 2;
			int top = (mc.getWindow().getGuiScaledHeight() - 222) / 2;
			return new double[] {(left + 16 + column * 18) * scale, (top + 26 + row * 18) * scale};
		});
		context.getInput().setCursorPos(at[0], at[1]);
		context.waitTicks(2);
	}
}
