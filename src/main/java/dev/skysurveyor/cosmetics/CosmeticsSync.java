package dev.skysurveyor.cosmetics;

import java.io.IOException;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.server.OwnServer;
import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.util.Net;

// the server has the real look and the config a copy. only a pick that wasn't sent yet wins from the server,
// else two instances of the game would keep changing each other's look back
final class CosmeticsSync {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	static final long LIST_EVERY = 10 * 60_000L;
	static final long TRY_AGAIN = 5 * 60_000L;
	static final long PICKING = 1500;
	// the list can be 5.5 minutes old, and an old one would bring back the look from before
	static final long OLD_LIST = 6 * 60_000L;
	// the server forgets a player after a year without a login
	static final long LOGIN_AGAIN = 90L * 24 * 60 * 60_000;

	enum State {
		NOTHING, SAVING, SAVED, LATER, REFUSED, LOCKED, NO_LOGIN, DELETING, DELETED, NOT_DELETED
	}

	interface Store {
		CosmeticSettings get();

		// waits until it's done, or the next round would still see a pick that was just sent or deleted
		void change(UnaryOperator<CosmeticSettings> change) throws InterruptedException;
	}

	private final Store store;
	private final CosmeticsApi api;
	private final Supplier<UUID> self;
	private volatile LookList looks = LookList.EMPTY;
	private volatile State state = State.NOTHING;
	private volatile Look refused;
	private volatile long listAt;
	private volatile long saveAt;

	CosmeticsSync(Store store, CosmeticsApi api, Supplier<UUID> self) {
		this.store = store;
		this.api = api;
		this.self = self;
	}

	LookList looks() {
		return looks;
	}

	void looks(LookList list) {
		looks = list;
	}

	State state() {
		return state;
	}

	void onSettings(CosmeticSettings before, CosmeticSettings after, long now) {
		if (!after.isOnline()) {
			looks = LookList.EMPTY;
			state = State.NOTHING;
			return;
		}
		if (!before.isOnline()) listAt = 0;
		if (after.isUnsent() && (!before.isUnsent() || !after.look().equals(before.look()))) {
			state = State.SAVING;
			refused = null;
			saveAt = now + PICKING;
		}
	}

	boolean due(long now) {
		return store.get().isOnline() && (now >= listAt || saveDue(now));
	}

	private boolean saveDue(long now) {
		CosmeticSettings settings = store.get();
		return settings.isUnsent() && self.get().equals(settings.player()) && !settings.look().equals(refused) && now >= saveAt;
	}

	void round(long now) throws InterruptedException {
		// the list first, a save needs what it has of you that this version doesn't know
		if (store.get().isOnline() && now >= listAt) load(now);
		if (store.get().isOnline() && saveDue(now)) save(store.get(), now);
	}

	private void save(CosmeticSettings pick, long now) throws InterruptedException {
		Look look = pick.look();
		// moved first: a pick during the request sets its own time and has to keep it
		saveAt = now + TRY_AGAIN;
		if (looks == LookList.EMPTY) {
			state = State.LATER;
			return;
		}
		state = State.SAVING;
		try {
			api.save(pick.player(), look, looks.unknown(pick.player()));
			store.change(s -> s.look().equals(look) ? s.onServer(look, pick.player(), now) : s);
			state = State.SAVED;
		} catch (OwnServer.NoLogin e) {
			failed(State.NO_LOGIN, e);
		} catch (OwnServer.TurnedOff e) {
			state = State.NOTHING;
		} catch (Net.BadStatus e) {
			State answer = e.status() == 403 ? State.LOCKED : e.status() == 400 ? State.REFUSED : State.LATER;
			// asking again gives the same answer
			if (answer != State.LATER) refused = look;
			failed(answer, e);
		} catch (IOException e) {
			failed(State.LATER, e);
		}
	}

	private void failed(State now, IOException why) {
		state = now;
		LOGGER.info("Cosmetics: {} ({})", now, why.toString());
	}

	private void load(long now) throws InterruptedException {
		listAt = now + LIST_EVERY;
		try {
			LookList list = api.looks();
			looks = list;
			UUID player = self.get();
			Look own = list.look(player);
			CosmeticSettings before = store.get();
			store.change(s -> fromList(s, own, player, now));
			// only a login: sending the look again could bring back one that was deleted in another instance
			if (!own.equals(Look.NONE) && own.equals(before.look()) && !before.isUnsent() && player.equals(before.player())
					&& !before.sentWithin(LOGIN_AGAIN, now)) {
				api.login(player);
				store.change(s -> s.isUnsent() ? s : s.onServer(own, player, now));
			}
		} catch (IOException e) {
			LOGGER.info("List of looks not fetched: {}", e.toString());
		}
	}

	private static CosmeticSettings fromList(CosmeticSettings s, Look own, UUID player, long now) {
		boolean mine = player.equals(s.player());
		if (mine && (s.isUnsent() || s.sentWithin(OLD_LIST, now))) return s;
		boolean same = s.look().equals(own) && !s.isUnsent();
		return same && (mine || own.equals(Look.NONE)) ? s : s.onServer(own, player, now);
	}

	void delete(long now) throws InterruptedException {
		CosmeticSettings before = store.get();
		UUID player = self.get();
		state = State.DELETING;
		try {
			api.delete(player);
			looks = looks.without(player);
			// one picked while it was being deleted is a new one, and stays
			store.change(s -> s.look().equals(before.look()) ? s.onServer(Look.NONE, player, now) : s);
			state = State.DELETED;
		} catch (IOException e) {
			failed(State.NOT_DELETED, e);
		}
	}
}
