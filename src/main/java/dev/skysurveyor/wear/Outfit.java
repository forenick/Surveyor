package dev.skysurveyor.wear;

public record Outfit(Wearable hat, Wearable back, Wearable pet, Wearable around, Wearable ground, Gem gem) {
	public static final Outfit NONE = new Outfit(null, null, null, null, null, Gem.AMETHYST);

	public static Outfit of(String hat, String back, String pet, String around, String ground, Gem gem) {
		return new Outfit(Wearable.of(Slot.HAT, hat), Wearable.of(Slot.BACK, back), Wearable.of(Slot.PET, pet), Wearable.of(Slot.AROUND, around),
				Wearable.of(Slot.GROUND, ground), gem);
	}

	boolean isEmpty() {
		return hat == null && back == null && pet == null && around == null && ground == null;
	}
}
