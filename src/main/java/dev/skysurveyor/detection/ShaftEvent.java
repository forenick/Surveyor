package dev.skysurveyor.detection;

import java.util.List;

public sealed interface ShaftEvent {
	record PortalSpawned(boolean foundByYou) implements ShaftEvent {
	}

	record ShaftEntered(Shaft shaft) implements ShaftEvent {
	}

	record ShaftLeft(Shaft shaft) implements ShaftEvent {
	}

	record ExitBonus(long powder) implements ShaftEvent {
	}

	record Warping() implements ShaftEvent {
	}

	record WarpFailed() implements ShaftEvent {
	}

	record FrozeToDeath() implements ShaftEvent {
	}

	record MayhemBuff(String buff) implements ShaftEvent {
	}

	record ExtraCorpses(int count) implements ShaftEvent {
	}

	record CaveIn() implements ShaftEvent {
	}

	record CorpsesChanged(List<Corpse> corpses) implements ShaftEvent {
	}

	record CorpseLooted(CorpseLoot loot) implements ShaftEvent {
	}

	// text unconfirmed
	record KeySaved() implements ShaftEvent {
	}

	record ColdChanged(int cold) implements ShaftEvent {
	}

	record CampfirePlaced() implements ShaftEvent {
	}

	record CampfireUsed(int amount) implements ShaftEvent {
	}

	record Pristine(ItemCount gems) implements ShaftEvent {
	}

	record SacksChanged(int windowSeconds, List<ItemCount> added, List<ItemCount> removed,
			long otherAdded, long otherRemoved) implements ShaftEvent {
	}

	record PickaxeAbility(String ability) implements ShaftEvent {
	}

	record AbilityExpired(String ability) implements ShaftEvent {
	}

	record ScrapFound() implements ShaftEvent {
	}

	record FossilEssence(int amount) implements ShaftEvent {
	}

	record CrystalFound(String item) implements ShaftEvent {
	}

	record CrystalOwned() implements ShaftEvent {
	}

	record Supercraft(ItemCount result) implements ShaftEvent {
	}

	record RareDrop(ItemCount item) implements ShaftEvent {
	}

	record StashTransfer() implements ShaftEvent {
	}

	record PetOut(Pet pet) implements ShaftEvent {
	}
}
