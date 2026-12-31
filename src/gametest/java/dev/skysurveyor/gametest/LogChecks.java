package dev.skysurveyor.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.recorder.RecordingFiles;

final class LogChecks {
	private static final int CRACK_ID = 987_654;

	static void run(ClientGameTestContext context, TestSingleplayerContext world) {
		context.setScreen(() -> null);
		context.runOnClient(mc -> Surveyor.RECORDER.start(mc, null, false));
		crack(world, 0, 3);
		crack(world, 40, 4);
		context.waitTicks(20);
		Path file = context.computeOnClient(mc -> Surveyor.RECORDER.stop(true));
		List<String> cracks = lines(file).stream().filter(line -> line.contains("\"block_crack\"")).toList();
		if (cracks.size() != 1 || !cracks.getFirst().contains("\"id\":" + CRACK_ID) || !cracks.getFirst().contains("\"stage\":3")) {
			throw new AssertionError("The log should have only the crack close by: " + cracks);
		}
	}

	private static void crack(TestSingleplayerContext world, int away, int stage) {
		world.getServer().runOnServer(server -> {
			var player = server.getPlayerList().getPlayers().getFirst();
			BlockPos pos = player.blockPosition().offset(away, -1, 0);
			player.connection.send(new ClientboundBlockDestructionPacket(CRACK_ID, pos, stage));
		});
	}

	private static List<String> lines(Path file) {
		try {
			return RecordingFiles.lines(file);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}
}
