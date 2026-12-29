package dev.skysurveyor.debug;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.util.DataFolder;
import dev.skysurveyor.util.Guard;

public final class LivePatterns {
	private final Executor io;
	private final Consumer<List<String>> changed;
	private volatile String pendingChat;

	public LivePatterns(Executor io, Consumer<List<String>> changed) {
		this.io = io;
		this.changed = changed;
	}

	public void start(Path folder) {
		io.execute(() -> pendingChat = PatternOverrides.load(folder));
	}

	public void reload(Minecraft client) {
		Path folder = DataFolder.in(client.gameDirectory.toPath());
		io.execute(() -> {
			PatternOverrides.Read read = PatternOverrides.read(folder);
			// swapped between two chat lines and noted in the log, so a replay switches at the same spot
			client.execute(() -> Guard.run("pattern reload", () -> {
				List<String> before = TextPatterns.overrides();
				String text = PatternOverrides.apply(read);
				if (!TextPatterns.overrides().equals(before)) changed.accept(TextPatterns.overrides());
				pendingChat = text != null ? text : "§7[Surveyor] No skysurveyor/" + PatternOverrides.FILE + ", using the built-in patterns.";
			}));
		});
	}

	public void onTick(Minecraft client) {
		String text = pendingChat;
		if (text == null || client.player == null) return;
		pendingChat = null;
		client.gui.hud.getChat().addClientSystemMessage(Component.literal(text));
	}
}
