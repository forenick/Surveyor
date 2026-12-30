package dev.skysurveyor.coleweight;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

import com.google.gson.JsonParseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.server.OwnServer;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.Net;
import dev.skysurveyor.util.SmallFile;

// the players someone clicked Look up on. never asked without a click: asking logs you in on our server
public final class Lookups {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	static final String OWN_FILE = "coleweight-you.json";
	// the server gives the same answer for this long
	static final long LIFE = 6 * 60 * 60_000L;

	public enum State {
		ASKING, FOUND, NO_PROFILE, NO_LOGIN, TOO_MANY, FAILED
	}

	interface Source {
		String ask(String name) throws IOException, InterruptedException;
	}

	private final Source source;
	private final Path ownFile;
	private final Executor thread;
	private final Map<String, PlayerNumbers> found = new ConcurrentHashMap<>();
	// the last answers with a Coleweight in them, a later one can have it hidden
	private final Map<String, PlayerNumbers> weighed = new ConcurrentHashMap<>();
	private final Map<String, State> states = new ConcurrentHashMap<>();
	private final AtomicInteger changes = new AtomicInteger();
	private boolean canSave = true;

	Lookups(Source source, Path ownFile, Executor thread) {
		this.source = source;
		this.ownFile = ownFile;
		this.thread = thread;
	}

	// your own is kept, or your total would fall back to the list's after every start
	void start() {
		thread.execute(() -> Guard.run("own coleweight", () -> {
			Optional<PlayerNumbers> own = SmallFile.read(ownFile, text -> Optional.of(PlayerNumbers.parse(text)), Optional.empty(), "your Coleweight");
			canSave = own != null;
			if (canSave) own.ifPresent(this::keep);
		}));
	}

	// yours comes along when it's missing or old, to put next to theirs
	void clicked(String name, String you, long now) {
		boolean own = name.equalsIgnoreCase(you);
		ask(name, own);
		if (!own && canAsk(you, now)) ask(you, true);
	}

	void ask(String name, boolean own) {
		if (states.put(key(name), State.ASKING) == State.ASKING) return;
		changes.incrementAndGet();
		thread.execute(() -> {
			State[] state = {State.FAILED};
			Guard.run("player lookup", () -> state[0] = load(name, own));
			states.put(key(name), state[0]);
			changes.incrementAndGet();
		});
	}

	private State load(String name, boolean own) {
		try {
			String json = source.ask(name);
			PlayerNumbers player = PlayerNumbers.parse(json);
			if (!player.name().equalsIgnoreCase(name)) throw new JsonParseException("another player");
			put(player);
			if (own && canSave && player.weight() != null) SmallFile.write(ownFile, json);
			return State.FOUND;
		} catch (Net.BadStatus e) {
			LOGGER.info("Player lookup: {}", e.toString());
			return e.status() == 404 ? State.NO_PROFILE : e.status() == 429 ? State.TOO_MANY : State.FAILED;
		} catch (OwnServer.NoLogin e) {
			LOGGER.info("Player lookup: {}", e.toString());
			return State.NO_LOGIN;
		} catch (IOException | JsonParseException e) {
			LOGGER.info("Player lookup: {}", e.toString());
			return State.FAILED;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return State.FAILED;
		}
	}

	private void put(PlayerNumbers player) {
		found.put(key(player.name()), player);
		if (player.weight() != null) weighed.put(key(player.name()), player);
	}

	void keep(PlayerNumbers player) {
		put(player);
		changes.incrementAndGet();
	}

	PlayerNumbers find(String name) {
		return found.get(key(name));
	}

	// what you mined only goes up, so a lower number is an older one, whenever it got on the list
	static boolean newer(PlayerNumbers player, WeightBoard.Row listed) {
		return listed == null || player.at() >= listed.since() || player.weight() > listed.weight();
	}

	// where your total starts, null = on neither. ninjune.dev's own list: a looked up player can push you off it
	WeightBoard.Row own(WeightBoard board, String you) {
		WeightBoard.Row listed = board.find(you);
		PlayerNumbers looked = weighed.get(key(you));
		return looked == null || !newer(looked, listed) ? listed : new WeightBoard.Row(0, looked.name(), looked.weight(), looked.at());
	}

	// the list with their new numbers in it, unless ninjune.dev has newer ones. yours count in Standing
	WeightBoard on(WeightBoard board, String you) {
		WeightBoard now = board;
		for (PlayerNumbers player : weighed.values()) {
			if (!player.name().equalsIgnoreCase(you) && newer(player, board.find(player.name()))) now = now.with(player.name(), player.weight());
		}
		return now;
	}

	// null = never asked since the game started
	State state(String name) {
		return states.get(key(name));
	}

	boolean canAsk(String name, long now) {
		PlayerNumbers player = find(name);
		return state(name) != State.ASKING && (player == null || now - player.at() >= LIFE);
	}

	int changes() {
		return changes.get();
	}

	private static String key(String name) {
		return name.toLowerCase(Locale.ROOT);
	}
}
