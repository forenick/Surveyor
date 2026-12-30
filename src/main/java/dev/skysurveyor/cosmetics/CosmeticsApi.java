package dev.skysurveyor.cosmetics;

import java.io.IOException;
import java.util.UUID;

import com.google.gson.JsonObject;

import dev.skysurveyor.server.OwnServer;

final class CosmeticsApi {
	private static final int MAX_LIST = 4 * 1024 * 1024;

	private final OwnServer server;

	CosmeticsApi(OwnServer server) {
		this.server = server;
	}

	LookList looks() throws IOException, InterruptedException {
		String json = server.get("looks", MAX_LIST);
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
		server.asPlayer(player, "PUT", "me", body);
	}

	void delete(UUID player) throws IOException, InterruptedException {
		server.asPlayer(player, "DELETE", "me", null);
		server.forget();
	}

	void login(UUID player) throws IOException, InterruptedException {
		server.login(player);
	}
}
