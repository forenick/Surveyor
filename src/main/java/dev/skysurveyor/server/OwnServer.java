package dev.skysurveyor.server;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.skysurveyor.util.Net;

// Surveyor's own server. the token is only kept in memory, and one object is for one thread
public final class OwnServer {
	private static final int MAX_ANSWER = 16 * 1024;

	public interface Keys {
		// null when this account has no key, like offline ones
		LoginKey get() throws IOException, InterruptedException;
	}

	public static final class NoLogin extends IOException {
		NoLogin(String why) {
			super(why);
		}
	}

	public static final class TurnedOff extends IOException {
		TurnedOff() {
			super("turned off");
		}
	}

	private final Net net;
	private final Keys keys;
	private final BooleanSupplier online;
	private String token;
	private UUID tokenOf;

	public OwnServer(Net net, Keys keys, BooleanSupplier online) {
		this.net = net;
		this.keys = keys;
		this.online = online;
	}

	// before every request: the key can take 20 seconds, long enough to switch the setting off
	private void stillOn() throws TurnedOff {
		if (!online.getAsBoolean()) throw new TurnedOff();
	}

	public String get(String path, int maxBytes) throws IOException, InterruptedException {
		stillOn();
		return new String(net.get(Net.own(path), maxBytes), StandardCharsets.UTF_8);
	}

	public void forget() {
		token = null;
	}

	// the server goes by the token alone, so one of the account from before would act for that player
	public JsonObject asPlayer(UUID player, String method, String path, JsonObject body) throws IOException, InterruptedException {
		boolean fresh = token == null || !player.equals(tokenOf);
		if (fresh) login(player);
		try {
			return send(method, path, body, token);
		} catch (Net.BadStatus e) {
			if (e.status() != 401) throw e;
			token = null;
			if (fresh) throw new NoLogin("token refused");
			login(player);
			return send(method, path, body, token);
		}
	}

	public void login(UUID player) throws IOException, InterruptedException {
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
		byte[] answer = net.toOwnServer(method, Net.own(path), body == null ? null : body.toString(), token, MAX_ANSWER);
		try {
			return JsonParser.parseString(new String(answer, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (RuntimeException e) {
			throw new IOException("broken answer", e);
		}
	}
}
