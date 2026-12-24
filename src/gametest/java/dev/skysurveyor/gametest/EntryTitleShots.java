package dev.skysurveyor.gametest;

import java.util.List;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.hud.EntryTemplate;
import dev.skysurveyor.screen.EntryTitleScreen;
import dev.skysurveyor.settings.EntryTitleSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

final class EntryTitleShots {
	private EntryTitleShots() {}

	static void run(ClientGameTestContext context) {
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
}
