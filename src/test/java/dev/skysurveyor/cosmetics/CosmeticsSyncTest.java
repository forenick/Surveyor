package dev.skysurveyor.cosmetics;

import java.io.IOException;
import java.net.URI;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.server.LoginKey;
import dev.skysurveyor.server.OwnServer;
import dev.skysurveyor.settings.CosmeticSettings;
import dev.skysurveyor.util.LocalNet;
import dev.skysurveyor.util.LocalNet.Answer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosmeticsSyncTest {
	private static final UUID SELF = LookList.uuid("0123456789abcdef0123456789abcdef");
	private static final long NOW = 1_800_000_000_000L;
	private static final long DAY = 24 * 60 * 60 * 1000L;

	private final List<String> asked = new ArrayList<>();
	private CosmeticSettings settings = CosmeticSettings.DEFAULTS;
	private UUID self = SELF;
	private String title;
	private String plate;
	private int listStatus = 200;
	private int meStatus = 200;
	private int finishStatus = 200;
	private int refuseTokens;
	private boolean hasKey = true;
	private Runnable duringSave = () -> {
	};
	private Runnable duringKey = () -> {
	};
	private KeyPair pair;
	private LocalNet local;
	private CosmeticsSync sync;

	@BeforeEach
	void server() throws Exception {
		KeyPairGenerator keys = KeyPairGenerator.getInstance("RSA");
		keys.initialize(2048);
		pair = keys.generateKeyPair();
		local = new LocalNet(this::answer);
		CosmeticsApi api = new CosmeticsApi(new OwnServer(local.net, () -> {
			duringKey.run();
			return hasKey ? new LoginKey(self, pair.getPrivate(), pair.getPublic(), NOW, new byte[]{1, 2}) : null;
		}, () -> settings.isOnline()));
		sync = new CosmeticsSync(new CosmeticsSync.Store() {
			@Override
			public CosmeticSettings get() {
				return settings;
			}

			@Override
			public void change(UnaryOperator<CosmeticSettings> change) {
				set(change.apply(settings), NOW);
			}
		}, api, () -> self);
	}

	@AfterEach
	void stop() {
		local.close();
	}

	private synchronized Answer answer(URI uri) {
		asked.add(uri.getPath().substring("/v1/".length()));
		return switch (uri.getPath()) {
			case "/v1/looks" -> listStatus == 200 ? Answer.ok("{\"looks\":[" + own() + "]}") : Answer.status(listStatus);
			case "/v1/login/start" -> Answer.ok("{\"code\":\"abc\"}");
			case "/v1/login/finish" -> finishStatus == 200 ? Answer.ok("{\"token\":\"t" + asked.size() + "\"}") : Answer.status(finishStatus);
			default -> {
				duringSave.run();
				if (refuseTokens-- > 0) yield Answer.status(401);
				yield meStatus == 200 ? Answer.ok("{}") : Answer.status(meStatus);
			}
		};
	}

	private String own() {
		JsonObject look = new JsonObject();
		if (title != null) look.addProperty("title", title);
		if (plate != null) look.addProperty("plate", plate);
		return look.isEmpty() ? "" : "{\"uuid\":\"" + LoginKey.hex(SELF) + "\",\"look\":" + look + "}";
	}

	private void set(CosmeticSettings now, long at) {
		CosmeticSettings before = settings;
		settings = now;
		sync.onSettings(before, now, at);
	}

	private void pick(Title picked) {
		set(settings.withTitle(picked).pickedBy(SELF), NOW);
	}

	private void round(long at) throws InterruptedException {
		if (sync.due(at)) sync.round(at);
	}

	private void online() throws InterruptedException {
		set(settings.withOnline(true), NOW);
		round(NOW);
		asked.clear();
	}

	@Test
	void offAsksNothing() throws Exception {
		pick(Title.SURVEYOR);
		round(NOW + DAY);
		sync.delete(NOW + DAY);
		assertEquals(List.of(), asked);
	}

	@Test
	void onlyLookingNeverLogsIn() throws Exception {
		set(settings.withOnline(true), NOW);
		round(NOW);
		round(NOW + CosmeticsSync.LIST_EVERY - 1);
		assertEquals(List.of("looks"), asked);
		round(NOW + CosmeticsSync.LIST_EVERY);
		assertEquals(List.of("looks", "looks"), asked);
		assertEquals(List.of(), local.sent);
	}

	@Test
	void aPickIsSentOnceItStaysPut() throws Exception {
		online();
		pick(Title.SURVEYOR);
		round(NOW + CosmeticsSync.PICKING - 1);
		assertEquals(List.of(), asked);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals(List.of("login/start", "login/finish", "me"), asked);
		assertEquals("PUT Bearer t2 {\"look\":{\"title\":\"surveyor\"}}", local.sent.getLast());
		assertEquals(CosmeticsSync.State.SAVED, sync.state());
		assertFalse(settings.isUnsent());
		pick(Title.NONE);
		round(NOW + 2 * CosmeticsSync.PICKING);
		assertEquals("PUT Bearer t2 {\"look\":{}}", local.sent.getLast());
	}

	@Test
	void aPlateGoesWithTheTitle() throws Exception {
		title = "surveyor";
		online();
		set(settings.withPlate(Plate.GLACITE).pickedBy(SELF), NOW);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals("PUT Bearer t2 {\"look\":{\"title\":\"surveyor\",\"plate\":\"glacite\"}}", local.sent.getLast());
		assertEquals(new Look(Title.SURVEYOR, Plate.GLACITE), settings.look());
		assertFalse(settings.isUnsent());
	}

	@Test
	void signsTheCodeOfTheServer() throws Exception {
		online();
		pick(Title.SURVEYOR);
		round(NOW + CosmeticsSync.PICKING);
		JsonObject login = JsonParser.parseString(local.sent.get(1).substring("POST ".length())).getAsJsonObject();
		Signature check = Signature.getInstance("SHA256withRSA");
		check.initVerify(pair.getPublic());
		check.update("surveyor-login:abc".getBytes());
		assertTrue(check.verify(Base64.getDecoder().decode(login.get("signature").getAsString())));
		assertEquals(LoginKey.hex(SELF), login.get("uuid").getAsString());
	}

	@Test
	void anotherInstanceTakesTheTitleOver() throws Exception {
		title = "surveyor";
		online();
		assertEquals(Title.SURVEYOR, settings.title());
		assertFalse(settings.isUnsent());
		assertEquals(List.of(), local.sent);
	}

	@Test
	void anOldListDoesntUndoAPick() throws Exception {
		title = "surveyor";
		online();
		pick(Title.NONE);
		round(NOW + CosmeticsSync.PICKING);
		set(settings.withOnline(false), NOW);
		set(settings.withOnline(true), NOW);
		round(NOW + 5 * 60_000);
		assertEquals("looks", asked.getLast());
		assertEquals(Title.NONE, settings.title());
	}

	@Test
	void switchedOffWhileWaitingForTheKeySendsNothing() throws Exception {
		online();
		pick(Title.SURVEYOR);
		duringKey = () -> set(settings.withOnline(false), NOW);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals(List.of(), asked);
		assertTrue(settings.isUnsent());
	}

	@Test
	void aPickOfAnotherAccountIsNeverSent() throws Exception {
		set(settings.withTitle(Title.SURVEYOR).pickedBy(UUID.randomUUID()).withOnline(true), NOW);
		round(NOW + DAY);
		assertEquals(List.of("looks"), asked);
		assertEquals(Title.NONE, settings.title());
		assertFalse(settings.isUnsent());
	}

	@Test
	void anotherAccountLogsInForItself() throws Exception {
		online();
		pick(Title.SURVEYOR);
		round(NOW + CosmeticsSync.PICKING);
		self = UUID.randomUUID();
		set(settings.withTitle(Title.NONE).pickedBy(self), NOW);
		asked.clear();
		round(NOW + CosmeticsSync.PICKING);
		assertEquals(List.of("login/start", "login/finish", "me"), asked);
		assertTrue(local.sent.get(local.sent.size() - 2).contains(LoginKey.hex(self)));
		asked.clear();
		sync.delete(NOW);
		assertEquals(List.of("me"), asked);
		self = SELF;
		asked.clear();
		sync.delete(NOW);
		assertEquals(List.of("login/start", "login/finish", "me"), asked);
	}

	@Test
	void aPlateOfANewerVersionStays() throws Exception {
		plate = "later";
		pick(Title.SURVEYOR);
		set(settings.withOnline(true), NOW);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals("PUT Bearer t3 {\"look\":{\"plate\":\"later\",\"title\":\"surveyor\"}}", local.sent.getLast());
		set(settings.withPlate(Plate.GLACITE).pickedBy(SELF), NOW);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals("PUT Bearer t3 {\"look\":{\"plate\":\"glacite\",\"title\":\"surveyor\"}}", local.sent.getLast());
	}

	@Test
	void nothingIsSentBeforeTheFirstList() throws Exception {
		listStatus = 500;
		pick(Title.SURVEYOR);
		set(settings.withOnline(true), NOW);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals(List.of("looks"), asked);
		assertEquals(CosmeticsSync.State.LATER, sync.state());
		listStatus = 200;
		round(NOW + CosmeticsSync.PICKING + CosmeticsSync.LIST_EVERY);
		assertFalse(settings.isUnsent());
	}

	@Test
	void theListKeepsComingWhileSavingFails() throws Exception {
		online();
		hasKey = false;
		pick(Title.SURVEYOR);
		for (long at = NOW + CosmeticsSync.PICKING; at < NOW + 30 * 60_000; at += 60_000) round(at);
		assertEquals(List.of("looks", "looks"), asked);
	}

	@Test
	void aRefusedTitleDoesntHoldUpTheNextPick() throws Exception {
		online();
		meStatus = 403;
		pick(Title.SURVEYOR);
		duringSave = () -> pick(Title.NONE);
		round(NOW + CosmeticsSync.PICKING);
		duringSave = () -> {
		};
		assertEquals(CosmeticsSync.State.LOCKED, sync.state());
		meStatus = 200;
		round(NOW + CosmeticsSync.PICKING);
		assertFalse(settings.isUnsent());
		meStatus = 400;
		pick(Title.SURVEYOR);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals(CosmeticsSync.State.REFUSED, sync.state());
		asked.clear();
		assertFalse(sync.due(NOW + CosmeticsSync.LIST_EVERY - 1));
	}

	@Test
	void aFailedSaveIsTriedAgain() throws Exception {
		online();
		meStatus = 500;
		pick(Title.SURVEYOR);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals(CosmeticsSync.State.LATER, sync.state());
		assertTrue(settings.isUnsent());
		meStatus = 200;
		asked.clear();
		round(NOW + CosmeticsSync.TRY_AGAIN);
		assertEquals(List.of(), asked);
		round(NOW + CosmeticsSync.PICKING + CosmeticsSync.TRY_AGAIN);
		assertEquals("me", asked.getFirst());
		assertFalse(settings.isUnsent());
	}

	@Test
	void aPickDuringASaveIsSentToo() throws Exception {
		online();
		pick(Title.SURVEYOR);
		duringSave = () -> pick(Title.NONE);
		round(NOW + CosmeticsSync.PICKING);
		duringSave = () -> {
		};
		assertTrue(settings.isUnsent());
		round(NOW + CosmeticsSync.PICKING);
		assertEquals("PUT Bearer t2 {\"look\":{}}", local.sent.getLast());
		assertFalse(settings.isUnsent());
	}

	@Test
	void anOldTokenLogsInAgain() throws Exception {
		online();
		pick(Title.SURVEYOR);
		round(NOW + CosmeticsSync.PICKING);
		asked.clear();
		refuseTokens = 1;
		pick(Title.NONE);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals(List.of("me", "login/start", "login/finish", "me"), asked);
		assertEquals(CosmeticsSync.State.SAVED, sync.state());
	}

	@Test
	void noKeyOrARefusedLoginSaysSo() throws Exception {
		online();
		hasKey = false;
		pick(Title.SURVEYOR);
		round(NOW + CosmeticsSync.PICKING);
		assertEquals(CosmeticsSync.State.NO_LOGIN, sync.state());
		assertEquals(List.of(), asked);
		hasKey = true;
		finishStatus = 401;
		round(NOW + CosmeticsSync.PICKING + CosmeticsSync.TRY_AGAIN);
		assertEquals(CosmeticsSync.State.NO_LOGIN, sync.state());
		assertTrue(settings.isUnsent());
	}

	@Test
	void aTitleOf90DaysLogsInAgain() throws Exception {
		online();
		set(settings.onServer(new Look(Title.SURVEYOR, Plate.NONE), SELF, NOW), NOW);
		title = "surveyor";
		round(NOW + 89 * DAY);
		assertEquals(List.of("looks"), asked);
		round(NOW + 91 * DAY);
		assertEquals(List.of("looks", "looks", "login/start", "login/finish"), asked);
		round(NOW + 92 * DAY);
		assertEquals("looks", asked.getLast());
	}

	@Test
	void aTitleDeletedElsewhereNeverComesBack() throws Exception {
		online();
		set(settings.onServer(new Look(Title.SURVEYOR, Plate.NONE), SELF, NOW), NOW);
		round(NOW + 91 * DAY);
		assertEquals(List.of("looks"), asked);
		assertEquals(Title.NONE, settings.title());
	}

	@Test
	void aPickFromBeforeADeleteIsGoneToo() throws Exception {
		online();
		pick(Title.SURVEYOR);
		sync.delete(NOW);
		asked.clear();
		round(NOW + CosmeticsSync.PICKING);
		assertEquals(List.of(), asked);
		assertEquals(Title.NONE, settings.title());
	}

	@Test
	void deleteTakesTheTitleToo() throws Exception {
		title = "surveyor";
		online();
		sync.delete(NOW);
		assertEquals("DELETE Bearer t2 ", local.sent.getLast());
		assertEquals(Title.NONE, settings.title());
		assertEquals(Title.NONE, sync.looks().look(SELF).title());
		assertFalse(settings.isUnsent());
		assertEquals(CosmeticsSync.State.DELETED, sync.state());
	}

	@Test
	void turningItOffForgetsTheList() throws IOException, InterruptedException {
		title = "surveyor";
		online();
		set(settings.withOnline(false), NOW);
		assertEquals(Title.NONE, sync.looks().look(SELF).title());
		assertFalse(sync.due(NOW + DAY));
	}
}
