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
	PLATE("Nameplate"),
	TITLE("Title"),
	HAT("Hat"),
	BACK("Back"),
	PET("Pet"),
	AROUND("Around you"),
	GROUND("Under you");

	public static final List<Place> SHOWN = Arrays.stream(values()).filter(place -> CosmeticSettings.NAMES || !place.isShared()).toList();

	public final String text;
	private List<LockerItem> items;

	Place(String text) {
		this.text = text;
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
			default -> Wearable.in(slot()).stream().map(w -> LockerItem.of(this, w)).toList();
		});
		all.sort(Comparator.comparing(LockerItem::rarity));
		return List.copyOf(all);
	}

	private Slot slot() {
		return switch (this) {
			case HAT -> Slot.HAT;
			case BACK -> Slot.BACK;
			case PET -> Slot.PET;
			case AROUND -> Slot.AROUND;
			case GROUND -> Slot.GROUND;
			case PLATE, TITLE -> null;
		};
	}

	// nameplates and titles are seen by others, so the server keeps those
	public boolean isShared() {
		return slot() == null;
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
		WearSettings wear = settings.wear();
		String id = item == null ? Wearable.NONE : item.id();
		return switch (this) {
			case PLATE -> settings.withCosmetics(cosmetics.withPlate(item == null ? Plate.NONE : (Plate) item.what()));
			case TITLE -> settings.withCosmetics(cosmetics.withTitle(item == null ? Title.NONE : (Title) item.what()));
			case HAT -> settings.withWear(wear.withHat(id));
			case BACK -> settings.withWear(wear.withBack(id));
			case PET -> settings.withWear(wear.withPet(id));
			case AROUND -> settings.withWear(wear.withAround(id));
			case GROUND -> settings.withWear(wear.withGround(id));
		};
	}
}
