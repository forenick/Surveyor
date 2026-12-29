package dev.skysurveyor.server;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.util.Base64;
import java.util.UUID;

import com.google.gson.JsonObject;

// the key the game has for signed chat. Mojang signed it for this account, so no password is needed
public record LoginKey(UUID player, PrivateKey secret, PublicKey key, long expiresAt, byte[] keySignature) {
	// without this the server could hand out a code that is really a chat message to sign
	private static final String PREFIX = "surveyor-login:";

	JsonObject answer(String code) throws GeneralSecurityException {
		Signature signature = Signature.getInstance("SHA256withRSA");
		signature.initSign(secret);
		signature.update((PREFIX + code).getBytes(StandardCharsets.UTF_8));
		JsonObject answer = new JsonObject();
		answer.addProperty("uuid", hex(player));
		answer.addProperty("code", code);
		answer.addProperty("expiresAt", expiresAt);
		answer.addProperty("publicKey", base64(key.getEncoded()));
		answer.addProperty("keySignature", base64(keySignature));
		answer.addProperty("signature", base64(signature.sign()));
		return answer;
	}

	public static String hex(UUID uuid) {
		return uuid.toString().replace("-", "");
	}

	private static String base64(byte[] bytes) {
		return Base64.getEncoder().encodeToString(bytes);
	}
}
