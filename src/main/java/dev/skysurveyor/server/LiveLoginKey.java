package dev.skysurveyor.server;

import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.ProfilePublicKey;

public final class LiveLoginKey {
	private static final int KEY_SECONDS = 20;

	private LiveLoginKey() {
	}

	public static UUID self() {
		return Minecraft.getInstance().getUser().getProfileId();
	}

	// the game's own copy of the key belongs to the client thread
	public static LoginKey get() throws IOException, InterruptedException {
		Minecraft minecraft = Minecraft.getInstance();
		try {
			return minecraft.submit(() -> minecraft.getProfileKeyPairManager().prepareKeyPair()).thenCompose(pair -> pair)
					.get(KEY_SECONDS, TimeUnit.SECONDS).map(pair -> {
						ProfilePublicKey.Data key = pair.publicKey().data();
						return new LoginKey(self(), pair.privateKey(), key.key(), key.expiresAt().toEpochMilli(), key.keySignature());
					}).orElse(null);
		} catch (ExecutionException | TimeoutException e) {
			throw new IOException("no key from the game", e);
		}
	}
}
