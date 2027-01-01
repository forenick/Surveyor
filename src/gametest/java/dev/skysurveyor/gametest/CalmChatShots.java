package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.detection.TextPatterns;

import static dev.skysurveyor.gametest.ShotKit.*;

final class CalmChatShots {
	private static final String JADE = "§d§lPRISTINE! §fYou found §a\ue053 Flawed Jade Gemstone §8x29§f!";
	private static final String TOPAZ = "§d§lPRISTINE! §fYou found §a\ue01c Flawed Topaz Gemstone §8x24§f!";
	private static final String COMPACT = "§b§lCOMPACT! §fYou found an §aEnchanted Hard Stone§f!";
	private static final String PARTY = "§9Party §8> §b[MVP] IceCrawler_§f: warping in 5";
	private static final String TYPED = "§8[§e91§8] §7IceCrawler_§7: PRISTINE! You found Flawed Jade Gemstone x29!";
	private static final int LINES = 1_000;

	static void run(ClientGameTestContext context, TestSingleplayerContext world) {
		setScale(context, 2);
		context.setScreen(() -> null);
		context.runOnClient(mc -> {
			PlayerInfo area = new PlayerInfo(new GameProfile(UUID.nameUUIDFromBytes("area".getBytes()), "!area"), false);
			area.setTabListDisplayName(Component.literal("§b§lArea: §7Dwarven Mines"));
			BadgeShots.tabEntries(mc, "playerInfoMap", Map.class).put(area.getProfile().id(), area);
			BadgeShots.tabEntries(mc, "listedPlayers", Set.class).add(area);
		});
		context.waitFor(mc -> Surveyor.TRACKER.inMiningArea(), 100);
		List<String> events = new ArrayList<>();
		context.runOnClient(mc -> Surveyor.TRACKER.addListener(event -> events.add(event.toString())));

		mine(context, world.getServer(), false);
		context.takeScreenshot("calm-chat-off-scale2");
		List<String> off = List.copyOf(events);
		events.clear();
		mine(context, world.getServer(), true);
		context.takeScreenshot("calm-chat-on-scale2");
		if (off.isEmpty() || !off.equals(events)) throw new AssertionError("Calm chat changed what the journal gets: " + off + " and " + events);
		folded(context);
		scrolled(context);
		copied(context);
		turnedOff(context);
		cost(context);

		SettingsPageShots.open(context, "Calm chat");
		shot(context, "ui-settings-calm-chat-scale2");
		set(context, false);
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
		context.setScreen(() -> null);
	}

	private static void mine(ClientGameTestContext context, TestServerContext server, boolean calm) {
		set(context, calm);
		context.runOnClient(mc -> {
			mc.gui.hud.getChat().clearMessages(false);
			Surveyor.CALM_CHAT.onWorldChange();
		});
		List<Component> lines = new ArrayList<>();
		for (int i = 0; i < 3; i++) lines.add(Component.literal(JADE));
		lines.addAll(stash("6,729,496"));
		lines.add(Component.literal(COMPACT));
		lines.add(Component.literal(PARTY));
		lines.add(Component.literal(TYPED));
		for (int i = 0; i < 2; i++) lines.add(Component.literal(TOPAZ));
		lines.addAll(stash("6,731,002"));
		lines.add(Component.literal(JADE));
		server.runOnServer(game -> game.getPlayerList().getPlayers()
				.forEach(player -> lines.forEach(line -> player.connection.send(new ClientboundSystemChatPacket(line, false)))));
		context.waitTicks(10);
	}

	private static List<Component> stash(String count) {
		return List.of(Component.literal(" "), pickUp("§r§f             §7You have §3" + count + " §7materials stashed away!"),
				pickUp("§r§f             §8(This totals 14 types of materials stashed!)"),
				pickUp("§r§f                §3§l>>> §3§lCLICK HERE§b to pick them up! §3§l<<<"), Component.literal("  "));
	}

	private static Component pickUp(String text) {
		return Component.literal(text).withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand("/viewstash material")));
	}

	private static void folded(ClientGameTestContext context) {
		List<GuiMessage> messages = context.computeOnClient(mc -> List.copyOf(field(mc, "allMessages")));
		List<String> shown = messages.stream().map(m -> TextPatterns.strip(m.content().getString())).toList();
		System.out.println("[shots] calm chat: " + String.join(" | ", shown.reversed()));
		if (shown.size() != 8) throw new AssertionError("Pristine, two from players and five of the stash, not " + shown);
		if (!shown.getFirst().startsWith("PRISTINE! Flawed Gemstones x164 in 6 drops")) throw new AssertionError("Pristine isn't the newest line: " + shown);
		if (!shown.contains(TextPatterns.strip(PARTY)) || !shown.contains(TextPatterns.strip(TYPED))) throw new AssertionError("A player's line is gone: " + shown);
		if (shown.stream().noneMatch(line -> line.contains("6,731,002"))) throw new AssertionError("The newest stash line is gone: " + shown);
		if (messages.stream().filter(m -> m.content().getStyle().getClickEvent() != null).count() != 3) throw new AssertionError("Stash lines can't be clicked");
	}

	private static void scrolled(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			for (int i = 0; i < 60; i++) mc.gui.hud.getChat().addServerSystemMessage(Component.literal("§9Party §8> §b[MVP] IceCrawler_§f: line " + i));
			mc.gui.hud.getChat().addServerSystemMessage(Component.literal(JADE));
			stash("6,731,500").forEach(mc.gui.hud.getChat()::addServerSystemMessage);
		});
		context.setScreen(() -> new ChatScreen("", false));
		context.waitTicks(2);
		context.runOnClient(mc -> {
			ChatComponent chat = mc.gui.hud.getChat();
			chat.scrollChat(3);
			List<Object> before = view(mc);
			for (int i = 0; i < 5; i++) chat.addServerSystemMessage(Component.literal(COMPACT));
			stash("6,732,000").forEach(chat::addServerSystemMessage);
			if (!before.equals(view(mc))) throw new AssertionError("Chat moved while scrolled up");
			chat.scrollChat(7);
			before = view(mc);
			for (int i = 0; i < 20; i++) chat.addServerSystemMessage(Component.literal(TOPAZ));
			if (!before.equals(view(mc))) throw new AssertionError("Chat moved while scrolled up, on a Pristine line");
			chat.resetChatScroll();
			stash("6,733,000").forEach(chat::addServerSystemMessage);
			long sets = field(mc, "allMessages").stream().filter(m -> ((GuiMessage) m).content().getString().contains("CLICK HERE")).count();
			if (sets != 1) throw new AssertionError("Old stash lines stayed after scrolling back: " + sets);
		});
		context.setScreen(() -> null);
	}

	private static void copied(ClientGameTestContext context) {
		context.setScreen(() -> new ChatScreen("", false));
		context.waitTicks(2);
		context.runOnClient(mc -> {
			ChatComponent chat = mc.gui.hud.getChat();
			chat.addServerSystemMessage(Component.literal(JADE));
			for (int i = 0; i < 20; i++) chat.addServerSystemMessage(Component.literal(PARTY));
			List<GuiMessage.Line> drawn = field(mc, "trimmedMessages");
			drawn.replaceAll(line -> new GuiMessage.Line(copy(line.parent()), line.content(), line.endOfEntry()));
			chat.scrollChat(3);
			int from = scroll(mc);
			chat.addServerSystemMessage(Component.literal(JADE));
			if (scroll(mc) != from) throw new AssertionError("The rebuild moved chat from " + from + " to " + scroll(mc));
			String newest = newest(mc);
			if (field(mc, "trimmedMessages").stream().noneMatch(line -> ((GuiMessage.Line) line).parent().content().getString().equals(newest))) {
				throw new AssertionError("The drawn Pristine line kept its old count");
			}
			chat.resetChatScroll();
		});
		context.setScreen(() -> null);
	}

	private static GuiMessage copy(GuiMessage message) {
		return new GuiMessage(message.addedTime(), message.content(), message.signature(), message.source(), message.tag());
	}

	private static void turnedOff(ClientGameTestContext context) {
		set(context, false);
		context.runOnClient(mc -> mc.gui.hud.getChat().addServerSystemMessage(Component.literal(JADE)));
		set(context, true);
		context.runOnClient(mc -> {
			mc.gui.hud.getChat().addServerSystemMessage(Component.literal(JADE));
			if (!newest(mc).contains("in 1 drop")) throw new AssertionError("Counts on without the drops it missed: " + newest(mc));
		});
	}

	private static String newest(Minecraft mc) {
		return field(mc, "allMessages").stream().map(m -> ((GuiMessage) m).content().getString())
				.filter(text -> text.contains("PRISTINE!") && text.contains(" drop")).findFirst().orElseThrow();
	}

	private static List<Object> view(Minecraft mc) {
		int from = scroll(mc);
		List<Object> lines = new ArrayList<>();
		for (Object line : field(mc, "trimmedMessages").subList(from, from + mc.gui.hud.getChat().getLinesPerPage())) {
			lines.add(((GuiMessage.Line) line).content());
		}
		return lines;
	}

	private static int scroll(Minecraft mc) {
		try {
			Field at = ChatComponent.class.getDeclaredField("chatScrollbarPos");
			at.setAccessible(true);
			return at.getInt(mc.gui.hud.getChat());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void cost(ClientGameTestContext context) {
		for (boolean calm : new boolean[] {false, true}) {
			set(context, calm);
			double micros = context.computeOnClient(mc -> {
				long from = System.nanoTime();
				for (int i = 0; i < LINES; i++) mc.gui.hud.getChat().addServerSystemMessage(Component.literal(JADE));
				return (System.nanoTime() - from) / 1_000.0 / LINES;
			});
			System.out.printf("[shots] a Pristine line with calm chat %s: %.0f microseconds%n", calm ? "on" : "off", micros);
			if (calm && micros > 1_000) throw new AssertionError("A Pristine line takes " + micros + " microseconds");
		}
	}

	private static void set(ClientGameTestContext context, boolean calm) {
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withMining(s.mining().withCalmChat(calm))));
	}

	@SuppressWarnings("unchecked")
	private static <T> List<T> field(Minecraft mc, String name) {
		try {
			Field field = ChatComponent.class.getDeclaredField(name);
			field.setAccessible(true);
			return (List<T>) field.get(mc.gui.hud.getChat());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}
}
