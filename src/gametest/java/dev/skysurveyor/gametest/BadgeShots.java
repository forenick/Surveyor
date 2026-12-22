package dev.skysurveyor.gametest;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.screen.SettingsScreen;
import dev.skysurveyor.settings.BadgeSettings;
import dev.skysurveyor.settings.BadgeSettings.Placement;

import static dev.skysurveyor.gametest.ShotKit.*;

final class BadgeShots {
	static void run(ClientGameTestContext context) {
		chatModCheck(context);
		for (int scale : SCALES) {
			setScale(context, scale);
			context.setScreen(() -> new SettingsScreen(null));
			context.waitTicks(10);
			clickLabel(context, "Badges");
			context.waitTicks(10);
			context.takeScreenshot("badges-settings-scale" + scale);
		}
		context.setScreen(() -> null);
		for (Placement placement : Placement.values()) {
			context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withBadges(s.badges().withPlacement(placement))));
			String name = switch (placement) {
				case FRONT -> "";
				case BEFORE_NAME -> "-before";
				case AFTER -> "-after";
			};
			int[] scales = placement == Placement.FRONT ? SCALES : new int[] {2};
			chatShots(context, name, scales);
			tabShots(context, name, scales);
			nametagShots(context, name);
			loreShots(context, name, scales);
		}
		context.runOnClient(mc -> Surveyor.SETTINGS.change(s -> s.withBadges(BadgeSettings.DEFAULTS)));
		setScale(context, 2);
	}

	private static void chatModCheck(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			OtherChatSeen.last = null;
			mc.gui.hud.getChat().addServerSystemMessage(prinsesAllChat());
		});
		context.waitTicks(2);
		context.runOnClient(mc -> {
			String seen = OtherChatSeen.last;
			if (seen == null || seen.equals(prinsesAllChat().getString()))
				throw new AssertionError("other chat mod got no badge: " + seen);
			System.out.println("[shots] other chat mod saw: " + seen);
			mc.gui.hud.getChat().clearMessages(false);
		});
	}

	private static void chatShots(ClientGameTestContext context, String name, int[] scales) {
		for (int scale : scales) {
			setScale(context, scale);
			context.setScreen(() -> null);
			context.runOnClient(mc -> {
				ChatComponent chat = mc.gui.hud.getChat();
				chat.clearMessages(false);
				chat.addClientSystemMessage(Component.literal("§8[§e91§8] §7IceCrawler_§7: anyone got an umber key"));
				chat.addClientSystemMessage(Surveyor.BADGES.decorate(Component.literal("§2Guild > §b[MVP§a+§b] Prinses §3[Officer]§f: 7 lapis in a jade shaft lol")));
				chat.addClientSystemMessage(Component.literal("§8[§3266§8] §a[VIP] TunnelRat42§f: gg"));
				chat.addClientSystemMessage(Surveyor.BADGES.decorate(Component.literal("§dFrom §b[MVP§a+§b] Prinses§7: the cold timer works now")));
				chat.addClientSystemMessage(Surveyor.BADGES.decorate(Component.literal("§9Party §8> §b[MVP§a+§b] Prinses§f: warping in 5")));
				chat.addClientSystemMessage(Surveyor.BADGES.decorate(prinsesAllChat()));
			});
			context.waitTicks(5);
			context.takeScreenshot("badges-chat" + name + "-scale" + scale);
			if (!name.isEmpty()) continue;
			context.setScreen(() -> new ChatScreen("", false));
			context.waitTicks(5);
			context.runOnClient(mc -> {
				double x = 4 + mc.font.width("[") + 4;
				double y = mc.getWindow().getGuiScaledHeight() - 44;
				int guiScale = mc.getWindow().getGuiScale();
				setMouse(mc, x * guiScale, y * guiScale);
			});
			context.waitTicks(2);
			context.runOnClient(mc -> setMouse(mc, mouse(mc, "xpos"), mouse(mc, "ypos")));
			shot(context, "badges-hover-scale" + scale);
			parkCursor(context);
			context.setScreen(() -> null);
		}
		context.runOnClient(mc -> mc.gui.hud.getChat().clearMessages(false));
	}

	private static void loreShots(ClientGameTestContext context, String name, int[] scales) {
		loreShots(context, "badges-lore" + name, scales, Items.ROTTEN_FLESH, "§6Digested Mosquito",
				List.of("§eRight-click to view recipes!", "", "§6§lLEGENDARY", "§8§m-----------------", "§7Seller: §b[MVP§a+§b] Prinses",
						"§7Buy it now: §623,999,900 coins", "", "§7Ends in: §e3d", "", "§eClick to inspect!"));
		loreShots(context, "badges-pf" + name, scales, Items.PLAYER_HEAD, "§bPrinses's Party",
				List.of("§7Dungeon: §bMaster Mode The Catacombs", "§7Floor: §bFloor I", "§7Note: §f41", "§7Dungeon Level Required: §b40", "",
						"§7Members: ", "§r §bPrinses§f: §eArcher§b (§e37§b)",
						"§r§8[§aT§8] §6Mole_22 §8[§e38 §7| §642§8] §8[§32.64K §7| §b4.6§8] §8[§a2:36§8]", "§8 Empty", "§8 Empty", "§8 Empty", "",
						"§eClick to join!"));
	}

	private static void loreShots(ClientGameTestContext context, String prefix, int[] scales, Item item, String name, List<String> lines) {
		context.runOnClient(mc -> {
			ItemStack stack = new ItemStack(item);
			stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
			List<Component> lore = new ArrayList<>();
			for (String line : lines) {
				lore.add(Component.literal(line));
			}
			stack.set(DataComponents.LORE, new ItemLore(lore));
			mc.player.getInventory().setItem(0, stack);
		});
		for (int scale : scales) {
			setScale(context, scale);
			context.setScreen(() -> new InventoryScreen(Minecraft.getInstance().player));
			context.waitTicks(5);
			context.runOnClient(mc -> {
				AbstractContainerScreen<?> screen = (AbstractContainerScreen<?>) mc.gui.screen();
				int guiScale = mc.getWindow().getGuiScale();
				setMouse(mc, (containerPos(screen, "leftPos") + 16) * guiScale, (containerPos(screen, "topPos") + 150) * guiScale);
			});
			context.waitTicks(2);
			context.runOnClient(mc -> setMouse(mc, mouse(mc, "xpos"), mouse(mc, "ypos")));
			shot(context, prefix + "-scale" + scale);
			parkCursor(context);
			context.setScreen(() -> null);
		}
		context.runOnClient(mc -> mc.player.getInventory().setItem(0, ItemStack.EMPTY));
	}

	private static int containerPos(AbstractContainerScreen<?> screen, String name) {
		try {
			Field field = AbstractContainerScreen.class.getDeclaredField(name);
			field.setAccessible(true);
			return field.getInt(screen);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void nametagShots(ClientGameTestContext context, String name) {
		List<RemotePlayer> fakes = new ArrayList<>();
		context.runOnClient(mc -> {
			mc.player.setYRot(0);
			mc.player.setXRot(0);
			Scoreboard board = mc.level.getScoreboard();
			PlayerTeam mvp = board.addPlayerTeam("sv_mvp");
			mvp.setPlayerPrefix(Component.literal("§b[MVP§a+§b] "));
			mvp.setColor(Optional.of(TeamColor.AQUA));
			PlayerTeam vip = board.addPlayerTeam("sv_vip");
			vip.setPlayerPrefix(Component.literal("§a[VIP] "));
			vip.setColor(Optional.of(TeamColor.GREEN));
			Object[][] players = {{"a50427ae-48e9-4dfa-b44e-f2814d58eda0", "Prinses", mvp, -0.9, 2.6}, {UUID.nameUUIDFromBytes("rat".getBytes()).toString(), "TunnelRat42", vip, 1.2, 4.0}};
			for (Object[] p : players) {
				RemotePlayer fake = new RemotePlayer(mc.level, new GameProfile(UUID.fromString((String) p[0]), (String) p[1]));
				fake.setId(900_000 + fakes.size());
				fake.snapTo(mc.player.getX() + (double) p[3], mc.player.getY(), mc.player.getZ() + (double) p[4], 180, 0);
				fake.setYHeadRot(180);
				fake.setYBodyRot(180);
				board.addPlayerToTeam((String) p[1], (PlayerTeam) p[2]);
				mc.level.addEntity(fake);
				fakes.add(fake);
			}
		});
		context.waitTicks(10);
		context.takeScreenshot("badges-nametag" + name);
		context.runOnClient(mc -> {
			for (RemotePlayer fake : fakes) mc.level.removeEntity(fake.getId(), Entity.RemovalReason.DISCARDED);
			Scoreboard board = mc.level.getScoreboard();
			board.removePlayerTeam(board.getPlayerTeam("sv_mvp"));
			board.removePlayerTeam(board.getPlayerTeam("sv_vip"));
		});
	}

	private static void tabShots(ClientGameTestContext context, String name, int[] scales) {
		List<String> lines = List.of("§r         §a§lPlayers §f(5)", "§8[§d338§8] §bPrinses §7α", "§8[§5393§8] §bTunnelRat42 §b§lᛝ§7♲",
				"§8[§6403§8] §bIceCrawler_", "§8[§2180§8] §aGreenGem §7§l⚝§7♲", "§8[§715§8] §7lapislad", "§r               §3§lInfo",
				"§b§lArea: §7Dwarven Mines", "§r Server: §8mini18BU");
		List<PlayerInfo> fakes = new ArrayList<>();
		context.runOnClient(mc -> {
			for (int i = 0; i < lines.size(); i++) {
				PlayerInfo info = new PlayerInfo(new GameProfile(UUID.nameUUIDFromBytes(("tab" + i).getBytes()), "!tab" + i), false);
				info.setTabListDisplayName(Component.literal(lines.get(i)));
				info.setTabListOrder(100 - i);
				fakes.add(info);
				tabEntries(mc, "playerInfoMap", Map.class).put(info.getProfile().id(), info);
				tabEntries(mc, "listedPlayers", Set.class).add(info);
			}
			mc.options.keyPlayerList.setDown(true);
		});
		for (int scale : scales) {
			setScale(context, scale);
			context.waitTicks(5);
			context.takeScreenshot("badges-tab" + name + "-scale" + scale);
		}
		context.runOnClient(mc -> {
			mc.options.keyPlayerList.setDown(false);
			for (PlayerInfo info : fakes) {
				tabEntries(mc, "playerInfoMap", Map.class).remove(info.getProfile().id());
				tabEntries(mc, "listedPlayers", Set.class).remove(info);
			}
		});
	}

	@SuppressWarnings("unchecked")
	private static <T> T tabEntries(Minecraft mc, String name, Class<T> type) {
		try {
			Field field = ClientPacketListener.class.getDeclaredField(name);
			field.setAccessible(true);
			return (T) field.get(mc.getConnection());
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static void setMouse(Minecraft mc, double x, double y) {
		GametestCompat.moveCursor(mc, x, y);
		try {
			for (String name : new String[]{"xpos", "ypos"}) {
				Field field = MouseHandler.class.getDeclaredField(name);
				field.setAccessible(true);
				field.setDouble(mc.mouseHandler, name.equals("xpos") ? x : y);
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static double mouse(Minecraft mc, String name) {
		try {
			Field field = MouseHandler.class.getDeclaredField(name);
			field.setAccessible(true);
			return field.getDouble(mc.mouseHandler);
		} catch (ReflectiveOperationException e) {
			throw new AssertionError(e);
		}
	}

	private static Component prinsesAllChat() {
		Style card = Style.EMPTY.withHoverEvent(new HoverEvent.ShowText(Component.literal("§b[MVP§a+§b] Prinses§f\n\n§7SkyBlock Level: §8[§d338§8]")));
		return Component.empty()
				.append(Component.literal("[").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal("338").withStyle(ChatFormatting.LIGHT_PURPLE))
				.append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal("α ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal("[MVP").setStyle(card.withColor(ChatFormatting.AQUA)))
				.append(Component.literal("+").setStyle(card.withColor(ChatFormatting.GREEN)))
				.append(Component.literal("] Prinses").setStyle(card.withColor(ChatFormatting.AQUA)))
				.append(Component.literal(": fiesta flask").withStyle(ChatFormatting.WHITE));
	}
}
