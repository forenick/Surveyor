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
	static final long LIST_AFTER_SAVE = 6 * 60_000L;

	enum State {
		NOTHING, SAVING, SAVED, LATER, NO_LOGIN, DELETING, DELETED, NOT_DELETED
	}

	interface Store {
		CosmeticSettings get();

		void change(UnaryOperator<CosmeticSettings> change);
	}

	private final Store store;
	private final CosmeticsApi api;
	private final Supplier<UUID> self;
	private volatile LookList looks = LookList.EMPTY;
	private volatile State state = State.NOTHING;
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
			saveAt = now + PICKING;
		}
	}

	boolean due(long now) {
		CosmeticSettings settings = store.get();
		return settings.isOnline() && (now >= listAt || settings.needsSaving(now) && now >= saveAt);
	}

	void round(long now) throws InterruptedException {
		CosmeticSettings settings = store.get();
		if (settings.isOnline() && settings.needsSaving(now) && now >= saveAt) save(settings.title(), now);
		if (store.get().isOnline() && now >= listAt) load(now);
	}

	private void save(Title title, long now) throws InterruptedException {
		state = State.SAVING;
		// moved first: a pick during the request sets its own time and has to keep it
		saveAt = now + TRY_AGAIN;
		listAt = now + LIST_AFTER_SAVE;
		try {
			api.save(title);
			store.change(s -> s.title() == title ? s.saved(now) : s);
			state = State.SAVED;
		} catch (CosmeticsApi.NoLogin e) {
			state = State.NO_LOGIN;
			LOGGER.info("Title not saved: {}", e.getMessage());
		} catch (IOException e) {
			// the server doesn't take this title, asking again gives the same answer
			if (e instanceof Net.BadStatus bad && (bad.status() == 400 || bad.status() == 403)) saveAt = Long.MAX_VALUE;
			state = State.LATER;
			LOGGER.info("Title not saved: {}", e.toString());
		}
	}

	private void load(long now) throws InterruptedException {
		listAt = now + LIST_EVERY;
		try {
			LookList list = api.looks();
			if (!store.get().isOnline()) return;
			looks = list;
			Title own = list.title(self.get());
			store.change(s -> s.isUnsent() || s.title() == own ? s : s.fromServer(own, now));
		} catch (IOException e) {
			LOGGER.info("List of titles not fetched: {}", e.toString());
		}
	}

	void delete(long now) throws InterruptedException {
		if (!store.get().isOnline()) return;
		state = State.DELETING;
		listAt = now + LIST_AFTER_SAVE;
		try {
			api.delete();
			looks = looks.without(self.get());
			store.change(s -> s.fromServer(Title.NONE, now));
			state = State.DELETED;
		} catch (IOException e) {
			state = State.NOT_DELETED;
			LOGGER.info("Not deleted from the server: {}", e.toString());
		}
	}
}
