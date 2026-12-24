package dev.skysurveyor.cosmetics;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;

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

	private final Net net;
	private final Keys keys;
	private String token;

	CosmeticsApi(Net net, Keys keys) {
		this.net = net;
		this.keys = keys;
	}

	LookList looks() throws IOException, InterruptedException {
		String json = new String(net.get(URI.create(SERVER + "looks"), MAX_LIST), StandardCharsets.UTF_8);
		try {
			return LookList.parse(json);
		} catch (RuntimeException e) {
			throw new IOException("broken list", e);
		}
	}

	void save(Title title) throws IOException, InterruptedException {
		JsonObject look = new JsonObject();
		if (title.id != null) look.addProperty("title", title.id);
		JsonObject body = new JsonObject();
		body.add("look", look);
		asPlayer("PUT", body);
	}

	void delete() throws IOException, InterruptedException {
		asPlayer("DELETE", null);
		token = null;
	}

	private void asPlayer(String method, JsonObject body) throws IOException, InterruptedException {
		boolean fresh = token == null;
		if (fresh) token = login();
		try {
			send(method, "me", body, token);
		} catch (Net.BadStatus e) {
			if (e.status() != 401) throw e;
			token = null;
			if (fresh) throw new NoLogin("token refused");
			token = login();
			send(method, "me", body, token);
		}
	}

	private String login() throws IOException, InterruptedException {
		LoginKey key = keys.get();
		if (key == null) throw new NoLogin("no key for this account");
		String code = text(send("POST", "login/start", new JsonObject(), null), "code");
		try {
			return text(send("POST", "login/finish", key.answer(code), null), "token");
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
		byte[] answer = net.toOwnServer(method, URI.create(SERVER + path), body == null ? null : body.toString(), token, MAX_ANSWER);
		try {
			return JsonParser.parseString(new String(answer, StandardCharsets.UTF_8)).getAsJsonObject();
		} catch (RuntimeException e) {
			throw new IOException("broken answer", e);
		}
	}
}
