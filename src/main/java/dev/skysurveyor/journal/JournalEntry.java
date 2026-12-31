package dev.skysurveyor.journal;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Corpse;
import dev.skysurveyor.detection.CorpseLoot;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.mining.MiningStats;
import dev.skysurveyor.money.ItemPrice;

// saved in journal.jsonl: old lines use these field names, add new ones at the end
public record JournalEntry(
		int version,
		long sessionId,
		String shaftId,
		long enteredAt,
		long durationMillis,
		String exit,
		long exitPowder,
		Long searchMillis, // null = not timed or not your portal
		List<Corpse> corpses,
		int extraCorpses,
		List<CorpseLoot> loots,
		List<String> mayhemBuffs,
		List<Long> campfiresAt,
		Integer coldAtExit,
		int scrapFound,
		int pristineProcs,
		Map<String, Long> pristineItems,
		Map<String, Long> sacksAdded,
		Map<String, Long> sacksRemoved,
		GemYield gems,
		List<String> crystals,
		Map<String, Long> otherDrops,
		Map<String, ItemPrice> prices,
		List<Integer> campfireColds, // a null inside = no cold line at that moment
		MetalYield metal,
		List<Integer> keysSaved, // indexes into loots
		MiningStats mining,
		FossilYield fossil,
		Boolean fiesta, // null = unknown, or an older shaft
		Long flaskMillis,
		String spawnBlock,
		Double perfection,
		Map<String, Long> sacksCompacted) { // null = nothing left the sacks, or an older shaft
	public static final int VERSION = 1;

	public static JournalEntry of(Shaft shaft, long sessionId, Long searchMillis, TextPatterns patterns) {
		return new JournalEntry(VERSION, sessionId, shaft.id() == null ? null : shaft.id().id(),
				shaft.enteredAt(), shaft.durationMillis(),
				shaft.exitReason() == null ? null : shaft.exitReason().name(), shaft.exitPowder(), searchMillis,
				List.copyOf(shaft.corpses()), shaft.extraCorpses(), List.copyOf(shaft.loots()),
				List.copyOf(shaft.mayhemBuffs()),
				shaft.campfiresPlaced().stream().map(at -> at - shaft.enteredAt()).toList(),
				shaft.cold(), shaft.scrapFound(), shaft.pristineProcs(),
				new LinkedHashMap<>(shaft.pristineItems()), new LinkedHashMap<>(shaft.sacksAdded()), new LinkedHashMap<>(shaft.sacksRemoved()),
				GemYield.of(shaft, patterns), List.copyOf(shaft.crystals()), otherDrops(shaft, patterns), null,
				// not List.copyOf, it throws on the nulls in here
				Collections.unmodifiableList(new ArrayList<>(shaft.campfireColds())), MetalYield.of(shaft),
				shaft.keysSaved().isEmpty() ? null : List.copyOf(shaft.keysSaved()), null, FossilYield.of(shaft), null, null, null, shaft.perfection(),
				shaft.sacksRemoved().isEmpty() ? null : new LinkedHashMap<>(shaft.compactedInSacks()));
	}

	public JournalEntry withPrices(Map<String, ItemPrice> prices) {
		return with(prices, mining, fiesta, flaskMillis, spawnBlock);
	}

	public JournalEntry withMining(MiningStats mining) {
		return with(prices, mining, fiesta, flaskMillis, spawnBlock);
	}

	public JournalEntry withFiesta(Boolean fiesta, Long flaskMillis) {
		return with(prices, mining, fiesta, flaskMillis, spawnBlock);
	}

	public JournalEntry withSpawnBlock(String spawnBlock) {
		return with(prices, mining, fiesta, flaskMillis, spawnBlock);
	}

	private JournalEntry with(Map<String, ItemPrice> prices, MiningStats mining, Boolean fiesta, Long flaskMillis, String spawnBlock) {
		return new JournalEntry(version, sessionId, shaftId, enteredAt, durationMillis, exit, exitPowder, searchMillis,
				corpses, extraCorpses, loots, mayhemBuffs, campfiresAt, coldAtExit, scrapFound, pristineProcs,
				pristineItems, sacksAdded, sacksRemoved, gems, crystals, otherDrops, prices, campfireColds, metal, keysSaved, mining,
				fossil, fiesta, flaskMillis, spawnBlock, perfection, sacksCompacted);
	}

	public boolean keySaved(int loot) {
		return keysSaved != null && keysSaved.contains(loot);
	}

	public Map<String, Integer> savedKeys() {
		Map<String, Integer> saved = new LinkedHashMap<>();
		for (int i = 0; i < loots.size(); i++) {
			String key = CorpseType.key(loots.get(i).type());
			if (key != null && keySaved(i)) saved.merge(key, 1, Integer::sum);
		}
		return saved;
	}

	static Map<String, Long> otherDrops(Shaft shaft, TextPatterns patterns) {
		Map<String, Long> drops = new LinkedHashMap<>(shaft.sacksNet());
		shaft.notMinedInSacks().forEach((item, count) -> drops.merge(item, -count, Long::sum));
		String type = shaft.id() == null ? null : shaft.id().type();
		drops.replaceAll((item, count) -> GemYield.isShaftGem(item, type, patterns) || MetalYield.isShaftMetal(item, type) ? 0
				: Math.max(0, count));
		shaft.rareDrops().forEach((item, count) -> drops.merge(item, count, Long::sum));
		drops.values().removeIf(count -> count <= 0);
		return drops;
	}

	public long endedAt() {
		return enteredAt + durationMillis;
	}

	public double flawedShare() {
		if (gems == null) return 0;
		Double compacted = gems.compactedShare(sacksAdded, sacksRemoved, sacksCompacted);
		return compacted != null ? compacted : gems.flawedShare();
	}

	// with a full sack gems go to the stash, so fewer arrive than the pristine messages said
	public boolean sackFull() {
		Double kept = gems == null ? null : gems.flawedKept(pristineItems, sacksAdded, sacksRemoved, sacksCompacted);
		return kept != null && kept < 0.97;
	}

	public String shaftType() {
		return idPart("type");
	}

	public String variant() {
		return idPart("variant");
	}

	private String idPart(String group) {
		if (shaftId == null) return null;
		Matcher m = TextPatterns.defaults().match("shaft.id", shaftId);
		return m == null ? null : m.group(group);
	}

	public Shaft.ExitReason exitReason() {
		if (exit == null) return null;
		for (Shaft.ExitReason reason : Shaft.ExitReason.values()) {
			if (reason.name().equals(exit)) return reason;
		}
		return Shaft.ExitReason.UNKNOWN;
	}

	public long fossilEssence() {
		return fossil == null ? 0 : fossil.essence();
	}

	public long corpsePowder() {
		return loots.stream().mapToLong(CorpseLoot::powder).sum();
	}
}
