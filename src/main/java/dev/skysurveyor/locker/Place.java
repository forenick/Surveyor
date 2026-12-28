package dev.skysurveyor.locker;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import dev.skysurveyor.cosmetics.Plate;
import dev.skysurveyor.cosmetics.Title;
import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.settings.WearSettings;
import dev.skysurveyor.wear.Slot;
import dev.skysurveyor.wear.Wearable;

// where something of the Locker goes, you wear one thing in each
public enum Place {
	PLATE("Nameplate", null),
	TITLE("Title", null),
	HAT("Hat", Slot.HAT),
	BACK("Back", Slot.BACK),
	PET("Pet", Slot.PET),
	AROUND("Around you", Slot.AROUND),
	GROUND("Under you", Slot.GROUND);

	public static final List<Place> SHOWN = Arrays.stream(values()).filter(place -> CosmeticSettings.NAMES || !place.isShared()).toList();

	public final String text;
	private final Slot slot;
	private List<LockerItem> items;

	Place(String text, Slot slot) {
		this.text = text;
		this.slot = slot;
	}

	// easy to hard
	public List<LockerItem> items() {
		if (items == null) items = read();
		return items;
	}

	private List<LockerItem> read() {
		List<LockerItem> all = new ArrayList<>(switch (this) {
			case PLATE -> Arrays.stream(Plate.values()).filter(p -> p != Plate.NONE).map(LockerItem::of).toList();
			case TITLE -> Arrays.stream(Title.values()).filter(t -> t != Title.NONE).map(LockerItem::of).toList();
			default -> Wearable.in(slot).stream().map(w -> LockerItem.of(this, w)).toList();
		});
		all.sort(Comparator.comparing(LockerItem::rarity));
		return List.copyOf(all);
	}

	// nameplates and titles are seen by others, so the server keeps those
	public boolean isShared() {
		return slot == null;
	}

	// null with nothing on
	public LockerItem worn(Settings settings) {
		WearSettings wear = settings.wear();
		Object on = switch (this) {
			case PLATE -> settings.cosmetics().plate();
			case TITLE -> settings.cosmetics().title();
			case HAT -> wear.outfit().hat();
			case BACK -> wear.outfit().back();
			case PET -> wear.outfit().pet();
			case AROUND -> wear.outfit().around();
			case GROUND -> wear.outfit().ground();
		};
		return items().stream().filter(item -> item.what() == on).findFirst().orElse(null);
	}

	// null takes it off
	public Settings wear(Settings settings, LockerItem item) {
		CosmeticSettings cosmetics = settings.cosmetics();
		return switch (this) {
			case PLATE -> settings.withCosmetics(cosmetics.withPlate(item == null ? Plate.NONE : (Plate) item.what()));
			case TITLE -> settings.withCosmetics(cosmetics.withTitle(item == null ? Title.NONE : (Title) item.what()));
			default -> settings.withWear(settings.wear().wearing(slot, item == null ? Wearable.NONE : item.id()));
		};
	}
}
