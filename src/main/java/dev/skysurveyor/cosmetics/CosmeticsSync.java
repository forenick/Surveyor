package dev.skysurveyor.cosmetics;

import java.io.IOException;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.util.Net;

// the server has the real title and the config a copy. only a pick that wasn't sent yet wins from the server,
// else two instances of the game would keep changing each other's title back
final class CosmeticsSync {
	private static final Logger LOGGER = LoggerFactory.getLogger("Surveyor");
	static final long LIST_EVERY = 10 * 60_000L;
	static final long TRY_AGAIN = 5 * 60_000L;
	static final long PICKING = 1500;
	// the list can be 5.5 minutes old, and an old one would bring back the title from before
	static final long OLD_LIST = 6 * 60_000L;
	// the server forgets a player after a year without a login
	static final long LOGIN_AGAIN = 90L * 24 * 60 * 60_000;

	enum State {
		NOTHING, SAVING, SAVED, LATER, REFUSED, NO_LOGIN, DELETING, DELETED, NOT_DELETED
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
	private volatile Title refused;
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
		if (after.isUnsent() && (!before.isUnsent() || after.title() != before.title())) {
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
		return settings.isUnsent() && self.get().equals(settings.player()) && settings.title() != refused && now >= saveAt;
	}

	void round(long now) throws InterruptedException {
		if (store.get().isOnline() && saveDue(now)) save(store.get().title(), now);
		if (store.get().isOnline() && now >= listAt) load(now);
	}

	private void save(Title title, long now) throws InterruptedException {
		state = State.SAVING;
		// moved first: a pick during the request sets its own time and has to keep it
		saveAt = now + TRY_AGAIN;
		try {
			api.save(title);
			store.change(s -> s.title() == title ? s.onServer(title, self.get(), now) : s);
			state = State.SAVED;
		} catch (CosmeticsApi.NoLogin e) {
			failed(State.NO_LOGIN, e);
		} catch (CosmeticsApi.TurnedOff e) {
			state = State.NOTHING;
		} catch (Net.BadStatus e) {
			// asking again gives the same answer
			boolean never = e.status() == 400 || e.status() == 403;
			if (never) refused = title;
			failed(never ? State.REFUSED : State.LATER, e);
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
			Title own = list.title(player);
			CosmeticSettings before = store.get();
			store.change(s -> fromList(s, own, player, now));
			// only a login: sending the title again could bring back one that was deleted in another instance
			if (own != Title.NONE && own == before.title() && !before.isUnsent() && player.equals(before.player())
					&& !before.sentWithin(LOGIN_AGAIN, now)) {
				api.login();
				store.change(s -> s.isUnsent() ? s : s.onServer(own, player, now));
			}
		} catch (IOException e) {
			LOGGER.info("List of titles not fetched: {}", e.toString());
		}
	}

	private static CosmeticSettings fromList(CosmeticSettings s, Title own, UUID player, long now) {
		boolean mine = player.equals(s.player());
		if (mine && (s.isUnsent() || s.sentWithin(OLD_LIST, now))) return s;
		boolean same = s.title() == own && !s.isUnsent();
		return same && (mine || own == Title.NONE) ? s : s.onServer(own, player, now);
	}

	void delete(long now) throws InterruptedException {
		CosmeticSettings before = store.get();
		state = State.DELETING;
		try {
			api.delete();
			looks = looks.without(self.get());
			// a title picked while it was being deleted is a new one, and stays
			store.change(s -> s.title() == before.title() ? s.onServer(Title.NONE, self.get(), now) : s);
			state = State.DELETED;
		} catch (IOException e) {
			failed(State.NOT_DELETED, e);
		}
	}
}
