package dev.skysurveyor;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Supplier;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import dev.skysurveyor.hud.EditHudScreen;
import dev.skysurveyor.journal.JournalRun;
import dev.skysurveyor.screen.EventLogScreen;
import dev.skysurveyor.screen.QuickCalcScreen;
import dev.skysurveyor.screen.ReportScreen;
import dev.skysurveyor.screen.SettingsScreen;
import dev.skysurveyor.screen.SurveyorScreen;
import dev.skysurveyor.util.Guard;

final class Commands {
	// no /st, that's Hypixel's /storage
	static final List<String> NAMES = List.of("surveyor", "shaftjournal", "sj", "sv");

	private Commands() {
	}

	static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		for (String name : NAMES) dispatcher.register(tree(name));
	}

	static LiteralArgumentBuilder<FabricClientCommandSource> tree(String name) {
		return ClientCommands.literal(name)
				.executes(context -> open(Keys::journal))
				.then(ClientCommands.literal("journal").executes(context -> open(Keys::journal)))
				.then(ClientCommands.literal("settings").executes(context -> open(() -> new SettingsScreen(Keys.journal()))))
				.then(ClientCommands.literal("hud").executes(context -> open(() -> new EditHudScreen(null, Surveyor.HUD))))
				.then(ClientCommands.literal("new").executes(context -> open(SurveyorScreen::new)))
				.then(gameLog("log"))
				.then(gameLog("record"))
				.then(ClientCommands.literal("debug")
						.then(ClientCommands.literal("log").executes(context -> open(() -> new EventLogScreen(Surveyor.EVENT_LOG))))
						.then(ClientCommands.literal("reload").executes(Commands::reloadPatterns))
						.then(ClientCommands.literal("gear").executes(Commands::listGear)))
				.then(ClientCommands.literal("report").executes(context -> open(() -> new ReportScreen(null))))
				.then(ClientCommands.literal("bug").executes(context -> open(() -> new ReportScreen(null))))
				.then(ClientCommands.literal("calc").executes(context -> open(QuickCalcScreen::new)))
				.then(ClientCommands.literal("session")
						.then(ClientCommands.literal("new").executes(Commands::newSession))
						.then(ClientCommands.literal("end").executes(Commands::endSession))
						.then(ClientCommands.literal("pause").executes(Commands::togglePause)))
				.then(ClientCommands.literal("mark")
						.then(ClientCommands.argument("note", StringArgumentType.greedyString())
								.executes(Commands::mark)));
	}

	private static LiteralArgumentBuilder<FabricClientCommandSource> gameLog(String name) {
		return ClientCommands.literal(name)
				.then(ClientCommands.literal("start").executes(context -> startRecording(context, false))
						.then(ClientCommands.literal("extra").executes(context -> startRecording(context, true))))
				.then(ClientCommands.literal("stop").executes(Commands::stopRecording));
	}

	private static int open(Supplier<Screen> screen) {
		Surveyor.KEYS.openNextTick(screen);
		return 1;
	}

	private static int startRecording(CommandContext<FabricClientCommandSource> context, boolean extra) {
		Path file = Surveyor.RECORDER.start(context.getSource().getClient(), null, extra);
		context.getSource().sendFeedback(Component.literal("§a[Surveyor] " + Surveyor.RECORDER.logName() + " started: " + file.getFileName()));
		return 1;
	}

	private static int stopRecording(CommandContext<FabricClientCommandSource> context) {
		if (Surveyor.RECORDER.autoSession() != null) Surveyor.AUTO_RECORD.stoppedByHand();
		Path file = Surveyor.RECORDER.stop();
		context.getSource().sendFeedback(Component.literal(file == null
				? "§e[Surveyor] No game log running."
				: "§a[Surveyor] " + Surveyor.RECORDER.logName() + " saved: " + file.toAbsolutePath()));
		return 1;
	}

	private static int reloadPatterns(CommandContext<FabricClientCommandSource> context) {
		Surveyor.PATTERNS.reload(context.getSource().getClient());
		return 1;
	}

	private static int listGear(CommandContext<FabricClientCommandSource> context) {
		Guard.run("gear listing", () -> Surveyor.PROGRESSION.listing().forEach(line -> context.getSource().sendFeedback(Component.literal(line))));
		return 1;
	}

	private static int newSession(CommandContext<FabricClientCommandSource> context) {
		Surveyor.LIVE_JOURNAL.newSession();
		context.getSource().sendFeedback(Component.literal("§a[Surveyor] Started a new session."));
		return 1;
	}

	private static int endSession(CommandContext<FabricClientCommandSource> context) {
		JournalRun.End end = Guard.get("session end command", Surveyor.LIVE_JOURNAL::endSession, () -> JournalRun.End.NONE);
		if (end == JournalRun.End.NONE) {
			context.getSource().sendError(Component.literal("[Surveyor] No session running."));
			return 0;
		}
		if (end == JournalRun.End.AFTER_SHAFT) context.getSource().sendFeedback(Component.literal("§a[Surveyor] Session ends when you leave this shaft."));
		if (end == JournalRun.End.SUMMARY_LATER) context.getSource().sendFeedback(Component.literal("§a[Surveyor] Session ended. Summary after your last Sacks message."));
		return 1;
	}

	private static int togglePause(CommandContext<FabricClientCommandSource> context) {
		Boolean manual = Surveyor.LIVE_JOURNAL.togglePause();
		if (manual == null) {
			context.getSource().sendError(Component.literal("[Surveyor] No session running, nothing to pause."));
			return 0;
		}
		String text;
		if (manual) text = "§e[Surveyor] Session paused. /sv session pause again to go on.";
		else if (Surveyor.JOURNAL.paused(System.currentTimeMillis())) text = "§e[Surveyor] Your pause is off. Still paused while you stand on the Base Camp spawn.";
		else text = "§a[Surveyor] Session goes on.";
		context.getSource().sendFeedback(Component.literal(text));
		return 1;
	}

	private static int mark(CommandContext<FabricClientCommandSource> context) {
		if (!Surveyor.RECORDER.isRecording()) {
			context.getSource().sendError(Component.literal("[Surveyor] No game log running."));
			return 0;
		}
		Surveyor.RECORDER.mark(StringArgumentType.getString(context, "note"));
		context.getSource().sendFeedback(Component.literal("§7[Surveyor] Marked."));
		return 1;
	}
}
