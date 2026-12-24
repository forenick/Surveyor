package dev.skysurveyor.hud;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import dev.skysurveyor.hud.HudLayout.Box;
import dev.skysurveyor.journal.ToastText;
import dev.skysurveyor.settings.EntryTitleSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.SummarySettings;
import dev.skysurveyor.settings.TitleSettings;

// the shaft toast, the alerts and the entry title: they only have a place and a size, and no box of their own
// until the player moves them
final class EditorSpots {
	private final EditHudScreen screen;
	private final LiveHud hud;
	private final Supplier<Settings> settings;
	// kept as one object until the player moves it, picking and drawing compare by identity
	private Box defaultToast;
	private Box defaultAlerts;
	private Box defaultEntryTitle;
	private TitleSettings alertExampleFor;
	private EntryTitle.Text alertExample;
	private EntryTitleSettings entryExampleFor;
	private EntryTitle.Text entryExample;

	EditorSpots(EditHudScreen screen, LiveHud hud, Supplier<Settings> settings) {
		this.screen = screen;
		this.hud = hud;
		this.settings = settings;
	}

	private Font font() {
		return screen.getFont();
	}

	// null when it's in Minecraft's own place or off
	Box toast() {
		if (!settings.get().summary().movableToast()) return null;
		if (hud.layout().toast != null) return hud.layout().toast;
		if (defaultToast == null) defaultToast = HudDefaults.toast();
		return defaultToast;
	}

	Box alerts() {
		if (hud.layout().alerts != null) return hud.layout().alerts;
		if (defaultAlerts == null) defaultAlerts = box(HudLayout.ALERTS_ID);
		return defaultAlerts;
	}

	// null when it doesn't show as a title
	Box entryTitle() {
		EntryTitleSettings shown = settings.get().entryTitle();
		if (!shown.isShow() || !shown.showIn().title()) return null;
		if (hud.layout().entryTitle != null) return hud.layout().entryTitle;
		if (defaultEntryTitle == null) defaultEntryTitle = box(HudLayout.ENTRY_TITLE_ID);
		return defaultEntryTitle;
	}

	private static Box box(String id) {
		Box box = new Box();
		box.id = id;
		return box;
	}

	List<Box> titles() {
		Box entry = entryTitle();
		return entry == null ? List.of(alerts()) : List.of(entry, alerts());
	}

	Box byId(String id) {
		return switch (id) {
			case HudLayout.TOAST_ID -> toast();
			case HudLayout.ALERTS_ID -> alerts();
			case HudLayout.ENTRY_TITLE_ID -> entryTitle();
			case null, default -> null;
		};
	}

	// the player changes it, so from now on it's saved
	void adopt(Box box) {
		if (box == null) return;
		if (box == defaultToast) {
			hud.layout().toast = box;
			defaultToast = null;
			return;
		}
		if (box != defaultAlerts && box != defaultEntryTitle) return;
		HudPlace.free(box, bounds(box), screen.width, screen.height);
		box.scale = 1;
		if (box == defaultAlerts) {
			hud.layout().alerts = box;
			defaultAlerts = null;
		} else {
			hud.layout().entryTitle = box;
			defaultEntryTitle = null;
		}
	}

	HudRenderer.Bounds bounds(Box spot) {
		if (HudLayout.TOAST_ID.equals(spot.id)) {
			return ToastRenderer.bounds(font(), ToastText.example(), toastStyle(), spot, screen.width, screen.height);
		}
		return EntryTitleOverlay.bounds(font(), example(spot), moved(spot), screen.width, screen.height);
	}

	void draw(GuiGraphicsExtractor graphics, Box spot, HudRenderer.Bounds bounds) {
		if (HudLayout.TOAST_ID.equals(spot.id)) {
			ToastText example = ToastText.example();
			ToastRenderer.draw(graphics, font(), example, toastStyle(), ToastRenderer.size(font(), example, toastStyle()), spot, bounds, 1);
			return;
		}
		EntryTitle.Text example = example(spot);
		Box moved = moved(spot);
		if (moved == null) EntryTitleOverlay.draw(graphics, font(), example, screen.width / 2f, screen.height / 2f, screen.width - 20, 1);
		else EntryTitleOverlay.drawAt(graphics, font(), example, example, moved);
	}

	private SummarySettings.Style toastStyle() {
		return settings.get().summary().style();
	}

	private Box moved(Box title) {
		return title == hud.layout().alerts || title == hud.layout().entryTitle ? title : null;
	}

	private EntryTitle.Text example(Box title) {
		if (HudLayout.ALERTS_ID.equals(title.id)) {
			TitleSettings titles = settings.get().titles();
			if (titles != alertExampleFor) {
				alertExampleFor = titles;
				alertExample = AlertTitle.example(titles);
			}
			return alertExample;
		}
		EntryTitleSettings shown = settings.get().entryTitle();
		if (shown != entryExampleFor) {
			entryExampleFor = shown;
			entryExample = EntryTitleOverlay.example(shown, false);
		}
		return entryExample;
	}
}
