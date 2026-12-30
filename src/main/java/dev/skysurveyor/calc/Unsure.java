package dev.skysurveyor.calc;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;

import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalStats.SessionSummary;
import dev.skysurveyor.util.Format;

public record Unsure(Map<Cell, Why> cells) {
	public static final Unsure NONE = new Unsure(Map.of());

	// display choices, picked so marked cells change colour far more often than the others
	public static final int DRAWS = 80;
	static final double SHARE = 0.25;
	static final int MIN_SESSIONS = 4;
	static final int MOST_SHAFTS = 30;

	public record Cell(String code, int lapis) {
	}

	public record Why(boolean skip, int draws, int of, JournalEntry shaft) {
		public String text(long now, MetalCorpses metal) {
			String other = (skip ? Verdict.State.SKIP : Verdict.State.MINE).label(metal).toLowerCase(Locale.ROOT);
			if (shaft == null) return "Unsure: " + other + " in " + draws + " of " + of + " mixes of your sessions";
			return "Unsure: " + other + " without your " + GameData.defaults().gem(shaft.shaftType()).name() + " shaft, " + Format.ago(now - shaft.enteredAt());
		}
	}

	public Why of(String code, int lapis) {
		return cells.get(new Cell(code, lapis));
	}

	public static List<List<SessionSummary>> draws(List<SessionSummary> sessions, int count) {
		List<List<SessionSummary>> out = new ArrayList<>();
		if (sessions.size() < MIN_SESSIONS) return out;
		// same sessions, same draws, or the marks would flicker
		long seed = sessions.size();
		for (SessionSummary session : sessions) seed = seed * 31 + session.id();
		Random random = new Random(seed);
		for (int i = 0; i < count; i++) {
			List<SessionSummary> draw = new ArrayList<>();
			for (int j = 0; j < sessions.size(); j++) draw.add(sessions.get(random.nextInt(sessions.size())));
			out.add(draw);
		}
		return out;
	}

	static Unsure find(Redraw redraw, Redraw.Table real, BooleanSupplier stop) {
		if (!real.coloured()) return NONE;
		Map<Cell, Double> gains = gains(real.guide());
		Map<Cell, Integer> flips = new LinkedHashMap<>();
		int made = 0;
		for (List<SessionSummary> draw : draws(redraw.sessions(), DRAWS)) {
			if (stop.getAsBoolean()) return null;
			Redraw.Table table = redraw.of(draw, Set.of());
			if (table == null || !table.coloured()) continue;
			made++;
			flipped(gains, table).forEach((cell, gain) -> flips.merge(cell, 1, Integer::sum));
		}
		Map<Cell, JournalEntry> shafts = new LinkedHashMap<>();
		Map<Cell, Double> furthest = new LinkedHashMap<>();
		for (JournalEntry shaft : redraw.mined().stream().limit(MOST_SHAFTS).toList()) {
			if (stop.getAsBoolean()) return null;
			Redraw.Table table = redraw.without(shaft);
			if (table == null || !table.coloured()) continue;
			flipped(gains, table).forEach((cell, gain) -> {
				if (furthest.containsKey(cell) && furthest.get(cell) >= Math.abs(gain)) return;
				furthest.put(cell, Math.abs(gain));
				shafts.put(cell, shaft);
			});
		}
		Map<Cell, Why> out = new LinkedHashMap<>();
		for (Map.Entry<Cell, Double> cell : gains.entrySet()) {
			int count = flips.getOrDefault(cell.getKey(), 0);
			JournalEntry shaft = shafts.get(cell.getKey());
			if (shaft != null || count > 0 && count >= SHARE * made) out.put(cell.getKey(), new Why(cell.getValue() >= 0, count, made, shaft));
		}
		return new Unsure(Map.copyOf(out));
	}

	private static Map<Cell, Double> flipped(Map<Cell, Double> real, Redraw.Table table) {
		Map<Cell, Double> out = gains(table.guide());
		out.entrySet().removeIf(cell -> real.get(cell.getKey()) == null || cell.getValue() >= 0 == real.get(cell.getKey()) >= 0);
		return out;
	}

	private static Map<Cell, Double> gains(ShaftModel.Guide guide) {
		Map<Cell, Double> out = new LinkedHashMap<>();
		for (ShaftModel.Row row : guide.rows()) {
			if (row.perFine() == null) continue;
			for (int k = guide.metal().least(); k < row.lapis().size(); k++) out.put(new Cell(row.gem().code(), k), row.lapis().get(k).gain());
		}
		return out;
	}
}
