package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.calc.Fiesta;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.journal.MiningEntry;
import dev.skysurveyor.money.LiveMoney;
import dev.skysurveyor.settings.CalculatorSettings;

import static dev.skysurveyor.gametest.ShotKit.*;

// swaps what the journal and the prices say while a page is open
final class TestJournal {
	private TestJournal() {}

	// a made-up lucky session on top of the journal, so one session decides a lot of cells
	static void withLuckySession(ClientGameTestContext context, Consumer<List<JournalEntry>> shots) {
		List<JournalEntry> before = context.computeOnClient(mc -> Surveyor.JOURNAL.entries());
		List<MiningEntry> tunnels = context.computeOnClient(mc -> List.copyOf(shownMining()));
		CalculatorSettings settings = context.computeOnClient(mc -> Surveyor.SETTINGS.get().calculator());
		long session = before.getLast().enteredAt() + 86_400_000L;
		List<JournalEntry> shafts = new ArrayList<>(before);
		List<MiningEntry> mining = new ArrayList<>(tunnels);
		for (int i = 1; i <= 6; i++) {
			long at = session + i * 140_000L;
			shafts.add(moved(before.getLast(), session, at));
			mining.add(new MiningEntry(1, session, at - 1_000, Map.of("Flawed Peridot Gemstone", i == 6 ? 65_000L : 4_000L), false, Map.of()));
		}
		context.runOnClient(mc -> {
			shownMining().clear();
			shownMining().addAll(mining);
			journalList("entries").addAll(shafts.subList(before.size(), shafts.size()));
			showShafts(shafts);
		});
		context.waitTicks(40);
		shots.accept(before);
		context.runOnClient(mc -> {
			Surveyor.SETTINGS.change(s -> s.withCalculator(settings));
			shownMining().clear();
			shownMining().addAll(tunnels);
			journalList("entries").removeAll(shafts.subList(before.size(), shafts.size()));
			showShafts(before);
		});
		context.waitTicks(40);
	}

	static JournalEntry moved(JournalEntry entry, long session, long at) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry).getAsJsonObject();
		json.addProperty("sessionId", session);
		json.addProperty("enteredAt", at);
		return gson.fromJson(json, JournalEntry.class);
	}

	static JournalEntry ofGem(JournalEntry entry, String gem, long session, long at) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(moved(entry, session, at)).getAsJsonObject();
		json.getAsJsonObject("gems").addProperty("gem", gem);
		return gson.fromJson(json, JournalEntry.class);
	}

	static List<MiningEntry> shownMining() {
		return journalList("shownMining");
	}

	@SuppressWarnings("unchecked")
	static <T> List<T> journalList(String name) {
		try {
			Field list = JournalRun.class.getDeclaredField(name);
			list.setAccessible(true);
			return (List<T>) list.get(Surveyor.JOURNAL);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	@SuppressWarnings("unchecked")
	static void showShafts(List<JournalEntry> entries) {
		try {
			Field shown = JournalRun.class.getDeclaredField("shown");
			shown.setAccessible(true);
			List<JournalEntry> list = (List<JournalEntry>) shown.get(Surveyor.JOURNAL);
			list.clear();
			list.addAll(entries);
			Field views = JournalRun.class.getDeclaredField("views");
			views.setAccessible(true);
			views.setInt(Surveyor.JOURNAL, views.getInt(Surveyor.JOURNAL) + 1);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	static Object setBook(Object book) {
		try {
			Field feed = LiveMoney.class.getDeclaredField("feed");
			feed.setAccessible(true);
			Object live = feed.get(Surveyor.MONEY);
			Field field = live.getClass().getDeclaredField("book");
			field.setAccessible(true);
			Object was = field.get(live);
			field.set(live, book);
			return was;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	static Object[] setElection(Boolean on, long at) {
		try {
			Field fiesta = JournalRun.class.getDeclaredField("fiesta");
			Field election = Fiesta.class.getDeclaredField("election");
			Field electionAt = Fiesta.class.getDeclaredField("electionAt");
			for (Field field : List.of(fiesta, election, electionAt)) field.setAccessible(true);
			Object live = fiesta.get(Surveyor.JOURNAL);
			Object[] was = {election.get(live), electionAt.get(live)};
			election.set(live, on);
			electionAt.set(live, at);
			return was;
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	static JournalEntry duringFiesta(JournalEntry entry, boolean fiesta) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry).getAsJsonObject();
		json.addProperty("fiesta", fiesta);
		return gson.fromJson(json, JournalEntry.class);
	}

	static JournalEntry glossyShaft(JournalEntry entry, long at, boolean flask, int glossy) {
		Gson gson = new Gson();
		JsonObject json = gson.toJsonTree(entry.withFiesta(true, flask ? entry.durationMillis() : 0)).getAsJsonObject();
		JsonObject drops = new JsonObject();
		drops.addProperty("Glossy Gemstone", glossy);
		json.add("otherDrops", drops);
		json.addProperty("enteredAt", at);
		return gson.fromJson(json, JournalEntry.class);
	}
}
