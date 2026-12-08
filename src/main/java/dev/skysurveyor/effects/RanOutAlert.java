package dev.skysurveyor.effects;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.skysurveyor.hud.AlertText;
import dev.skysurveyor.hud.EntryTitle;
import dev.skysurveyor.settings.TitleSettings;

// game says nothing when an effect ends, so our timer does (0.28.4 design). memory only, a restart drops it
public final class RanOutAlert {

	// sound = a fresh title, not one added to the one on screen
	public record Alert(List<Consumable> ended, boolean sound) {
	}

	private final long showMillis;
	private final Set<Consumable> waiting = new LinkedHashSet<>();
	private List<Consumable> shown = List.of();
	private long shownAt = Long.MIN_VALUE;

	public RanOutAlert(long showMillis) {
		this.showMillis = showMillis;
	}

	public void onRanOut(List<Consumable> ended) {
		waiting.addAll(ended);
	}

	// every tick. inMines = dwarven mines, tunnels or a shaft. running = timers going now. null = nothing new
	public Alert tick(long now, boolean inMines, boolean on, Set<Consumable> running) {
		if (!on) {
			waiting.clear();
			return null;
		}
		// eaten again before u got back, didnt run out after all
		waiting.removeAll(running);
		if (!inMines || waiting.isEmpty()) return null;
		// potato + filet end seconds apart, one title
		boolean showing = shownAt != Long.MIN_VALUE && now - shownAt < showMillis;
		Set<Consumable> all = new LinkedHashSet<>(showing ? shown : List.of());
		all.addAll(waiting);
		waiting.clear();
		shown = new ArrayList<>(all);
		shownAt = now;
		return new Alert(List.copyOf(shown), !showing);
	}

	// lobby swap hides the title
	public void onWorldChange() {
		onHidden();
	}

	// another alert took the title, next one starts fresh w/ a sound
	public void onHidden() {
		shownAt = Long.MIN_VALUE;
		shown = List.of();
	}

	// display choices: one = its name in the title, more = a line each
	// several w/ own text: names joined in {effect}
	public static EntryTitle.Text text(List<Consumable> ended, TitleSettings titles) {
		if (ended.size() > 1 && titles.isDefault(AlertText.EFFECT)) return text(ended);
		return titles.text(AlertText.EFFECT, String.join(", ", ended.stream().map(Consumable::label).toList()));
	}

	public static EntryTitle.Text text(List<Consumable> ended) {
		if (ended.size() == 1) return new EntryTitle.Text("§c" + ended.getFirst().label() + " ran out", List.of(), 1);
		List<String> lines = new ArrayList<>();
		for (Consumable c : ended) lines.add("§7" + c.label());
		return new EntryTitle.Text("§cEffects ran out", lines, 1);
	}
}
