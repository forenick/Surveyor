package dev.skysurveyor.detection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.ShaftEvent.CampfirePlaced;
import dev.skysurveyor.detection.ShaftEvent.CampfireUsed;
import dev.skysurveyor.detection.ShaftEvent.CaveIn;
import dev.skysurveyor.detection.ShaftEvent.CorpseLooted;
import dev.skysurveyor.detection.ShaftEvent.CrystalFound;
import dev.skysurveyor.detection.ShaftEvent.CrystalOwned;
import dev.skysurveyor.detection.ShaftEvent.ExitBonus;
import dev.skysurveyor.detection.ShaftEvent.ExtraCorpses;
import dev.skysurveyor.detection.ShaftEvent.FossilEssence;
import dev.skysurveyor.detection.ShaftEvent.FrozeToDeath;
import dev.skysurveyor.detection.ShaftEvent.KeySaved;
import dev.skysurveyor.detection.ShaftEvent.MayhemBuff;
import dev.skysurveyor.detection.ShaftEvent.PickaxeAbility;
import dev.skysurveyor.detection.ShaftEvent.Pristine;
import dev.skysurveyor.detection.ShaftEvent.RareDrop;
import dev.skysurveyor.detection.ShaftEvent.SacksChanged;
import dev.skysurveyor.detection.ShaftEvent.ScrapFound;
import dev.skysurveyor.detection.ShaftEvent.StashTransfer;
import dev.skysurveyor.detection.ShaftEvent.Supercraft;
import dev.skysurveyor.detection.ShaftEvent.WarpFailed;
import dev.skysurveyor.detection.ShaftEvent.Warping;

public final class Shaft {
	public enum ExitReason {
		BYE,
		WARP,
		DEATH,
		UNKNOWN
	}

	private final long enteredAt;
	private long leftAt = -1;
	private ExitReason exitReason;
	boolean confirmed;
	private ShaftId id;
	private ExitReason pendingExit;
	private long exitPowder;
	private Integer cold;
	private final List<ColdStep> coldSteps = new ArrayList<>();
	private List<Corpse> corpses = List.of();
	private int extraCorpses;
	private final List<CorpseLoot> loots = new ArrayList<>();
	private final List<Integer> keysSaved = new ArrayList<>();
	private long keySavedAt = -1;
	private long lastKeyLootAt = -1;
	private int lastKeyLoot = -1;
	private final List<String> mayhemBuffs = new ArrayList<>();
	private final List<Long> campfiresPlaced = new ArrayList<>();
	private final List<Integer> campfireColds = new ArrayList<>();
	private long caveInAt = -1;
	private int scrapFound;
	private final List<String> crystals = new ArrayList<>();
	private int pristineProcs;
	private final Map<String, Long> pristineItems = new LinkedHashMap<>();
	private final Map<String, Long> sacksAdded = new LinkedHashMap<>();
	private final Map<String, Long> sacksRemoved = new LinkedHashMap<>();
	private final Map<String, Long> sacksCombined = new LinkedHashMap<>();
	private final Map<String, Long> countedAdded = new LinkedHashMap<>();
	private final Map<String, Long> sacksCompacted = new LinkedHashMap<>();
	private final Map<String, Long> uncounted = new LinkedHashMap<>();
	private final Map<String, Long> craftedSinceSacks = new LinkedHashMap<>();
	private long lastSacksAt = -1;
	private final Map<String, Long> pristineSinceSacks = new LinkedHashMap<>();
	private final Map<String, Long> pristineHidden = new LinkedHashMap<>();
	private final Map<String, Long> rareDrops = new LinkedHashMap<>();
	private final Map<String, Long> notMinedPending = new LinkedHashMap<>();
	private final Map<String, Long> notMinedInSacks = new LinkedHashMap<>();
	static final long SLACK_MILLIS = 2_000L;
	// false = no block hit seen yet. logs from before hits were saved stay like that and count every message
	private boolean hitsKnown;
	private long minedAt = -1;
	private long transferAt;
	// unconfirmed, assumes the message comes with the loot it belongs to
	static final long KEY_SAVED_WINDOW = 3_000;
	// the action bar only shows the last block's essence, so the total is blocks times the average sample
	private int fossilBlocks;
	private int essenceSamples;
	private long essenceShown;
	private boolean essencePending;
	private double perfectionSum;
	private int perfectionHits;
	private int petHits;
	// goes up on every change that can move coins, callers cache on it. hits and cold leave it alone
	private int version;

	Shaft(long enteredAt) {
		this(enteredAt, false, -1, -1);
	}

	Shaft(long enteredAt, boolean hitsKnown, long transferAt, long minedAt) {
		this.enteredAt = enteredAt;
		this.hitsKnown = hitsKnown;
		this.transferAt = transferAt;
		this.minedAt = minedAt;
	}

	void mined(long now) {
		hitsKnown = true;
		minedAt = now;
	}

	void mined(long now, Pet pet) {
		mined(now);
		petHits++;
		if (pet == null) return;
		perfectionSum += pet.perfection();
		perfectionHits++;
	}

	// without mining in its window a message is stash items or mob drops, and those would count as mined
	private boolean counts(SacksChanged sacks, long now) {
		long from = now - sacks.windowSeconds() * 1000L - SLACK_MILLIS;
		if (transferAt >= 0 && transferAt >= from) return false;
		return !hitsKnown || minedAt >= 0 && minedAt >= from;
	}

	void apply(ShaftEvent event, long now) {
		version++;
		switch (event) {
			case ExitBonus bye -> {
				pendingExit = ExitReason.BYE;
				exitPowder = bye.powder();
			}
			case Warping warping -> pendingExit = ExitReason.WARP;
			case WarpFailed failed -> {
				if (pendingExit == ExitReason.WARP) pendingExit = null;
			}
			case FrozeToDeath death -> pendingExit = ExitReason.DEATH;
			case MayhemBuff mayhem -> mayhemBuffs.add(mayhem.buff());
			case ExtraCorpses extra -> extraCorpses += extra.count();
			case CaveIn caveIn -> caveInAt = now;
			case CorpseLooted looted -> {
				loots.add(looted.loot());
				looted.loot().items().forEach(item -> add(notMinedPending, item));
				if (CorpseType.key(looted.loot().type()) != null) {
					lastKeyLootAt = now;
					lastKeyLoot = loots.size() - 1;
					if (keySavedAt >= 0 && now - keySavedAt <= KEY_SAVED_WINDOW) keySaved();
				}
			}
			case KeySaved saved -> {
				// unconfirmed whether this comes before or after the loot block, so both work
				if (lastKeyLootAt >= 0 && now - lastKeyLootAt <= KEY_SAVED_WINDOW && !keysSaved.contains(lastKeyLoot)) {
					keySaved();
				} else {
					keySavedAt = now;
				}
			}
			case Supercraft craft -> {
				add(notMinedPending, craft.result());
				add(craftedSinceSacks, craft.result());
			}
			case RareDrop drop -> {
				add(rareDrops, drop.item());
				add(notMinedPending, drop.item());
			}
			case StashTransfer transfer -> transferAt = now;
			case PickaxeAbility ability -> minedAt = now;
			case CampfirePlaced placed -> campfiresPlaced.add(now);
			case CampfireUsed used -> campfireColds.add(cold);
			case ScrapFound scrap -> scrapFound++;
			case FossilEssence essence -> {
			}
			case CrystalFound crystal -> crystals.add(crystal.item());
			// also sent after every new crystal, so it says nothing by itself
			case CrystalOwned owned -> {
			}
			case Pristine pristine -> {
				pristineProcs++;
				add(pristineItems, pristine.gems());
				add(pristineSinceSacks, pristine.gems());
			}
			case SacksChanged sacks -> {
				sacks.added().forEach(item -> add(sacksAdded, item));
				sacks.removed().forEach(item -> add(sacksRemoved, item));
				Map<String, Long> compacted = Compaction.of(sacks, craftedSinceSacks);
				Compaction.combined(sacks, craftedSinceSacks, compacted).forEach((item, count) -> sacksCombined.merge(item, count, Long::sum));
				if (counts(sacks, now)) {
					sacks.added().forEach(item -> add(countedAdded, item));
					compacted.forEach((item, count) -> sacksCompacted.merge(item, count, Long::sum));
					reported(sacks);
				} else {
					Compaction.own(sacks, compacted).forEach((item, count) -> uncounted.merge(item, count, Long::sum));
					notMinedPending.clear();
					pristineSinceSacks.forEach((item, count) -> pristineHidden.merge(item, count, Long::sum));
				}
				craftedSinceSacks.clear();
				lastSacksAt = now;
				pristineSinceSacks.clear();
			}
			default -> {
			}
		}
	}

	void addFossilBlocks(int count) {
		version++;
		fossilBlocks += count;
		essencePending = true;
	}

	boolean essencePending() {
		return essencePending;
	}

	// only the first bar after a break, the next ones still show the same block
	void sampleEssence(int amount) {
		if (!essencePending) return;
		version++;
		essenceSamples++;
		essenceShown += amount;
		essencePending = false;
	}

	void setId(ShaftId id) {
		version++;
		this.id = id;
	}

	void setCold(long now, Integer cold) {
		// the scoreboard can go back to 0 between the freeze and the warp out
		if (pendingExit == ExitReason.DEATH) return;
		this.cold = cold;
		if (cold != null) coldSteps.add(new ColdStep(now - enteredAt, cold));
	}

	void setCorpses(List<Corpse> corpses) {
		version++;
		this.corpses = corpses;
	}

	void leave(long now) {
		version++;
		leftAt = now;
		exitReason = pendingExit == null ? ExitReason.UNKNOWN : pendingExit;
	}

	private void reported(SacksChanged sacks) {
		if (sacks.otherAdded() > 0) {
			Map<String, Long> listed = new LinkedHashMap<>();
			sacks.added().forEach(item -> add(listed, item));
			notMinedPending.replaceAll((item, count) -> Math.min(count, listed.getOrDefault(item, 0L)));
		}
		notMinedPending.forEach((item, count) -> {
			if (count > 0) notMinedInSacks.merge(item, count, Long::sum);
		});
		notMinedPending.clear();
	}

	private void keySaved() {
		keysSaved.add(lastKeyLoot);
		keySavedAt = -1;
		lastKeyLootAt = -1;
	}

	private static void add(Map<String, Long> totals, ItemCount item) {
		totals.merge(item.item(), item.count(), Long::sum);
	}

	public int version() {
		return version;
	}

	public long enteredAt() {
		return enteredAt;
	}

	public long durationMillis() {
		return leftAt < 0 ? -1 : leftAt - enteredAt;
	}

	public ExitReason exitReason() {
		return exitReason;
	}

	public ShaftId id() {
		return id;
	}

	public long exitPowder() {
		return pendingExit == ExitReason.BYE ? exitPowder : 0;
	}

	public Integer cold() {
		return cold;
	}

	public record ColdStep(long millis, int cold) {
	}

	public List<ColdStep> coldSteps() {
		return Collections.unmodifiableList(coldSteps);
	}

	public List<Corpse> corpses() {
		return corpses;
	}

	public int extraCorpses() {
		return extraCorpses;
	}

	public List<CorpseLoot> loots() {
		return Collections.unmodifiableList(loots);
	}

	public List<Integer> keysSaved() {
		return Collections.unmodifiableList(keysSaved);
	}

	public List<String> mayhemBuffs() {
		return Collections.unmodifiableList(mayhemBuffs);
	}

	public List<Long> campfiresPlaced() {
		return Collections.unmodifiableList(campfiresPlaced);
	}

	public List<Integer> campfireColds() {
		return Collections.unmodifiableList(campfireColds);
	}

	public long caveInAt() {
		return caveInAt;
	}

	public int scrapFound() {
		return scrapFound;
	}

	public List<String> crystals() {
		return Collections.unmodifiableList(crystals);
	}

	public int fossilBlocks() {
		return fossilBlocks;
	}

	public int essenceSamples() {
		return essenceSamples;
	}

	public long essenceShown() {
		return essenceShown;
	}

	public int pristineProcs() {
		return pristineProcs;
	}

	public Map<String, Long> pristineItems() {
		return Collections.unmodifiableMap(pristineItems);
	}

	public Map<String, Long> sacksAdded() {
		return Collections.unmodifiableMap(sacksAdded);
	}

	public Map<String, Long> sacksRemoved() {
		return Collections.unmodifiableMap(sacksRemoved);
	}

	// what the compactor and your Supercrafts used up, the rest of what left the sacks was sold or taken out
	public Map<String, Long> sacksCombined() {
		return Collections.unmodifiableMap(sacksCombined);
	}

	public Map<String, Long> sacksNet() {
		return compaction().net(countedAdded, sacksCompacted);
	}

	public Map<String, Long> compactionOwed() {
		Compaction compaction = compaction();
		compaction.net(countedAdded, sacksCompacted);
		return compaction.owed();
	}

	private Compaction compaction() {
		Compaction compaction = new Compaction();
		compaction.free(uncounted);
		return compaction;
	}

	public Map<String, Long> sacksBeforeCompacting() {
		return Compaction.beforeCompacting(countedAdded, sacksCompacted);
	}

	public Map<String, Long> pristineSinceSacks() {
		Map<String, Long> unreported = new LinkedHashMap<>(pristineHidden);
		pristineSinceSacks.forEach((item, count) -> unreported.merge(item, count, Long::sum));
		return Collections.unmodifiableMap(unreported);
	}

	long transferAt() {
		return transferAt;
	}

	long minedAt() {
		return minedAt;
	}

	public Map<String, Long> rareDrops() {
		return Collections.unmodifiableMap(rareDrops);
	}

	public Map<String, Long> notMinedInSacks() {
		return Collections.unmodifiableMap(notMinedInSacks);
	}

	// null when the pet was known for under half the hits (our pick)
	public Double perfection() {
		return perfectionHits == 0 || perfectionHits * 2 < petHits ? null : perfectionSum / perfectionHits;
	}

	public long lastSacksAt() {
		return lastSacksAt;
	}
}
