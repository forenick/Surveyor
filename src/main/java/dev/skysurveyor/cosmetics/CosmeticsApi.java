package dev.skysurveyor.cosmetics;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.util.Net;

// Surveyor's own server. the token is only kept in memory, and everything here runs on one thread
final class CosmeticsApi {
	private static final String SERVER = "https://" + Net.OWN_SERVER + "/v1/";
	private static final int MAX_LIST = 4 * 1024 * 1024;
	private static final int MAX_ANSWER = 16 * 1024;

	interface Keys {
		// null when this account has no key, like offline ones
		LoginKey get() throws IOException, InterruptedException;
	}

	static final class NoLogin extends IOException {
		NoLogin(String why) {
			super(why);
		}
	}

	static final class TurnedOff extends IOException {
		TurnedOff() {
			super("turned off");
		}
	}

	private final Net net;
	private final Keys keys;
	private final BooleanSupplier online;
	private String token;
	private UUID tokenOf;

	CosmeticsApi(Net net, Keys keys, BooleanSupplier online) {
		this.net = net;
		this.keys = keys;
		this.online = online;
	}

	// before every request: the key can take 20 seconds, long enough to switch cosmetics off
	private void stillOn() throws TurnedOff {
		if (!online.getAsBoolean()) throw new TurnedOff();
	}

	LookList looks() throws IOException, InterruptedException {
		stillOn();
		String json = new String(net.get(URI.create(SERVER + "looks"), MAX_LIST), StandardCharsets.UTF_8);
		try {
			return LookList.parse(json);
		} catch (RuntimeException e) {
			throw new IOException("broken list", e);
		}
	}

	void save(UUID player, Look look, JsonObject unknown) throws IOException, InterruptedException {
		JsonObject all = unknown.deepCopy();
		look.json().entrySet().forEach(e -> all.add(e.getKey(), e.getValue()));
		JsonObject body = new JsonObject();
		body.add("look", all);
		asPlayer(player, "PUT", body);
	}

	void delete(UUID player) throws IOException, InterruptedException {
		asPlayer(player, "DELETE", null);
		token = null;
	}

	// the server goes by the token alone, so one of the account from before would change that player's look
	private void asPlayer(UUID player, String method, JsonObject body) throws IOException, InterruptedException {
		boolean fresh = token == null || !player.equals(tokenOf);
		if (fresh) login(player);
		try {
			send(method, "me", body, token);
		} catch (Net.BadStatus e) {
			if (e.status() != 401) throw e;
			token = null;
			if (fresh) throw new NoLogin("token refused");
			login(player);
			send(method, "me", body, token);
		}
	}

	void login(UUID player) throws IOException, InterruptedException {
		LoginKey key = keys.get();
		if (key == null) throw new NoLogin("no key for this account");
		if (!player.equals(key.player())) throw new NoLogin("another account now");
		String code = text(send("POST", "login/start", new JsonObject(), null), "code");
		try {
			token = text(send("POST", "login/finish", key.answer(code), null), "token");
			tokenOf = player;
		} catch (GeneralSecurityException e) {
			throw new NoLogin("could not sign: " + e.getMessage());
		} catch (Net.BadStatus e) {
			if (e.status() == 401) throw new NoLogin("login refused");
			throw e;
		}
	}

	private static String text(JsonObject answer, String name) throws IOException {
		try {
			return answer.get(name).getAsString();
		} catch (RuntimeException e) {
			throw new IOException("no " + name + " in the answer", e);
		}
	}

	private JsonObject send(String method, String path, JsonObject body, String token) throws IOException, InterruptedException {
		stillOn();
		byte[] answer = net.toOwnServer(method, URI.create(SERVER + path), body == null ? null : body.toString(), token, MAX_ANSWER);
		try {
			return JsonParser.parseString(new String(answer, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (RuntimeException e) {
			throw new IOException("broken answer", e);
		}
	}
}
