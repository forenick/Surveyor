package dev.skysurveyor.coleweight;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

// the leaderboard as our server passes it on, highest first
public record WeightBoard(long at, Map<String, Double> costs, List<Row> rows) {
	public static final List<Integer> GOALS = List.of(2_500, 1_000, 500, 250, 100, 50, 25, 10, 5, 1);

	// since = when this weight was first on the list, what you mined after it isn't in it yet
	public record Row(int place, String name, double weight, long since) {
	}

	static WeightBoard parse(String json) {
		try {
			JsonObject root = JsonParser.parseString(json).getAsJsonObject();
			Map<String, Double> costs = new HashMap<>();
			for (Map.Entry<String, JsonElement> cost : root.getAsJsonObject("costs").entrySet()) {
				if (cost.getValue().getAsDouble() > 0) costs.put(cost.getKey(), cost.getValue().getAsDouble());
			}
			List<Row> rows = new ArrayList<>();
			for (JsonElement player : root.getAsJsonArray("players")) {
				JsonArray row = player.getAsJsonArray();
				rows.add(new Row(rows.size() + 1, row.get(0).getAsString(), row.get(1).getAsDouble(), row.get(2).getAsLong() * 1000));
			}
			if (rows.isEmpty()) throw new JsonParseException("no players");
			return new WeightBoard(root.get("at").getAsLong(), Map.copyOf(costs), List.copyOf(rows));
		} catch (IllegalStateException | NullPointerException | NumberFormatException | ClassCastException | IndexOutOfBoundsException | UnsupportedOperationException e) {
			throw new JsonParseException("not a leaderboard", e);
		}
	}

	// the list with you on the place you have now, everyone below you moves down
	public WeightBoard with(Standing you) {
		return you == null ? this : with(you.name(), you.weight());
	}

	// lower than the last place: nobody knows how many are in between
	public boolean fits(double weight) {
		return weight >= rows.getLast().weight();
	}

	// never longer than it was, and who is too low for it isn't on it
	WeightBoard with(String name, double weight) {
		boolean fits = fits(weight);
		if (!fits && find(name) == null) return this;
		int place = place(name, weight);
		List<Row> now = new ArrayList<>(rows);
		now.removeIf(row -> row.name().equalsIgnoreCase(name));
		if (fits) now.add(place - 1, new Row(place, name, weight, at));
		if (now.size() > rows.size()) now.removeLast();
		for (int i = 0; i < now.size(); i++) {
			Row row = now.get(i);
			if (row.place() != i + 1) now.set(i, new Row(i + 1, row.name(), row.weight(), row.since()));
		}
		return new WeightBoard(at, costs, List.copyOf(now));
	}

	public Row find(String name) {
		for (Row row : rows) if (row.name().equalsIgnoreCase(name)) return row;
		return null;
	}

	public Row at(int place) {
		return place < 1 || place > rows.size() ? null : rows.get(place - 1);
	}

	// where this player stands with a weight that's newer than the list
	public int place(String name, double weight) {
		int above = 0;
		for (Row row : rows) {
			if (row.weight() <= weight) break;
			if (!row.name().equalsIgnoreCase(name)) above++;
		}
		return above + 1;
	}

	// the first round place past the next one, null = none left. first place is no round one
	public Row goal(int place) {
		for (int goal : GOALS) if (goal > 1 && goal < place - 1) return at(goal);
		return null;
	}

	public Row next(String name, double weight) {
		Row next = null;
		for (Row row : rows) {
			if (row.weight() <= weight) break;
			if (!row.name().equalsIgnoreCase(name)) next = row;
		}
		return next;
	}
}
