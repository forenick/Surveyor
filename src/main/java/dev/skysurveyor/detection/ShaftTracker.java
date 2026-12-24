package dev.skysurveyor.detection;

import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;

import dev.skysurveyor.detection.ShaftEvent.ColdChanged;
import dev.skysurveyor.detection.ShaftEvent.CorpsesChanged;
import dev.skysurveyor.detection.ShaftEvent.FossilEssence;
import dev.skysurveyor.detection.ShaftEvent.PetOut;
import dev.skysurveyor.detection.ShaftEvent.ShaftEntered;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.detection.ShaftEvent.ZoneChanged;

// every world change starts a candidate shaft, so what comes in before it is confirmed still counts
public final class ShaftTracker {
	public static final Set<String> FOSSIL_BLOCKS = Set.of("quartz_block", "quartz_stairs", "quartz_slab");

	private final ChatParser chat;
	private final ScoreboardParser scoreboard;
	private final TabListParser tabList;
	private final PetParser pets;
	private final Consumer<ShaftEvent> listener;

	private Shaft shaft;
	private Integer cold;
	private List<Corpse> corpses = List.of();
	private boolean inMiningArea;
	private String area;
	private String zone;
	private ZoneChanged told;
	private String lastBar;
	private final TextPatterns patterns;
	private boolean hitsKnown;
	private Pet pet;
	// the tab widget lags behind Autopet's message, so only a changed line counts
	private String petLine;

	public ShaftTracker(TextPatterns patterns, Consumer<ShaftEvent> listener) {
		this.chat = new ChatParser(patterns);
		this.scoreboard = new ScoreboardParser(patterns);
		this.tabList = new TabListParser(patterns);
		this.pets = new PetParser(patterns);
		this.listener = listener;
		this.patterns = patterns;
	}

	public boolean inMiningArea() {
		return inMiningArea;
	}

	public String area() {
		return area;
	}

	public String zone() {
		return zone;
	}

	public Shaft current() {
		return shaft != null && shaft.confirmed ? shaft : null;
	}

	public void onWorldChange(long now) {
		if (shaft != null && shaft.confirmed) {
			shaft.leave(now);
			listener.accept(new ShaftLeft(shaft));
		}
		// the next Sacks message can still cover a stash transfer or mining from before the world change
		shaft = shaft == null ? new Shaft(now, hitsKnown, -1, -1) : new Shaft(now, hitsKnown, shaft.transferAt(), shaft.minedAt());
		chat.reset();
		cold = null;
		corpses = List.of();
		inMiningArea = false;
		area = null;
		zone = null;
		told = null;
		lastBar = null;
	}

	public void onChat(long now, String legacy, List<String> hovers) {
		Pet chatPet = pets.chat(legacy);
		if (chatPet != null) setPet(chatPet);
		ShaftEvent event = chat.parse(legacy, hovers);
		if (event == null) return;
		if (shaft != null) shaft.apply(event, now);
		listener.accept(event);
	}

	public void onActionBar(String legacy) {
		boolean same = legacy.equals(lastBar);
		// the first bar can come before the block break, so a repeated one still fills a pending sample
		if (same && (shaft == null || !shaft.essencePending())) return;
		lastBar = legacy;
		Matcher m = patterns.match("fossil.essence", TextPatterns.clean(legacy));
		if (m == null) return;
		int amount = Integer.parseInt(m.group("amount"));
		if (shaft != null) shaft.sampleEssence(amount);
		if (!same) listener.accept(new FossilEssence(amount));
	}

	public void onBlockHit(long now) {
		hitsKnown = true;
		if (shaft != null) shaft.mined(now, pet);
	}

	public void onBlockBreak(String block, List<String> gone) {
		int fossil = FOSSIL_BLOCKS.contains(block) ? 1 : 0;
		for (String other : gone) {
			if (FOSSIL_BLOCKS.contains(other)) fossil++;
		}
		if (fossil > 0 && shaft != null) shaft.addFossilBlocks(fossil);
	}

	public void onScoreboard(long now, List<String> lines) {
		ShaftId id = scoreboard.shaftId(lines);
		if (id != null) {
			Shaft candidate = candidate(now);
			candidate.confirmed = true;
			if (candidate.id() == null) {
				candidate.setId(id);
				listener.accept(new ShaftEntered(candidate));
			}
		}
		Integer newCold = scoreboard.cold(lines);
		if (newCold != null && !newCold.equals(cold)) {
			cold = newCold;
			if (shaft != null) shaft.setCold(now, newCold);
			listener.accept(new ColdChanged(newCold));
		}
		String newZone = scoreboard.zone(lines);
		if (newZone != null) zone = newZone;
		tellZone();
	}

	public void onTabList(long now, List<String> lines) {
		// an empty tab list is still loading and says nothing. first, because the events sent below read it
		if (!lines.isEmpty()) {
			inMiningArea = tabList.inMiningArea(lines);
			area = tabList.area(lines);
		}
		tellZone();
		if (tabList.inMineshaft(lines)) candidate(now).confirmed = true;
		String line = pets.tabLine(lines);
		if (line != null && !line.equals(petLine)) {
			petLine = line;
			Pet shown = pets.tab(line);
			if (shown != null) setPet(shown);
		}
		// the widget is missing for the first seconds, so empty never means no corpses
		List<Corpse> newCorpses = tabList.corpses(lines);
		if (!newCorpses.isEmpty() && !newCorpses.equals(corpses)) {
			corpses = newCorpses;
			if (shaft != null) shaft.setCorpses(newCorpses);
			listener.accept(new CorpsesChanged(newCorpses));
		}
	}

	public Pet pet() {
		return pet;
	}

	public String petLine() {
		return petLine;
	}

	public void knowPet(Pet known, String line) {
		pet = known;
		petLine = line;
	}

	private void setPet(Pet next) {
		if (next.equals(pet)) return;
		pet = next;
		listener.accept(new PetOut(next));
	}

	// after a world change the zone shows before the tab list has the area, and alone it says nothing
	private void tellZone() {
		if (area == null) return;
		ZoneChanged now = new ZoneChanged(area, zone);
		if (now.equals(told)) return;
		told = now;
		listener.accept(now);
	}

	private Shaft candidate(long now) {
		if (shaft == null) shaft = new Shaft(now, hitsKnown, -1, -1);
		return shaft;
	}
}
