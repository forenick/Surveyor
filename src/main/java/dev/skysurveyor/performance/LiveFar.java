package dev.skysurveyor.performance;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import dev.skysurveyor.detection.LiveTracker;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.portal.LivePortal;
import dev.skysurveyor.settings.PerformanceSettings;

// leaves far decoration, players and armor out of the picture in the Dwarven Mines, never in a shaft
// only the drawing: the entity stays, moves and can be clicked, and no block is ever left out
public final class LiveFar {
	private static final String CAMP = "Dwarven Base Camp";
	private static final int SCAN_TICKS = 10;
	private static final double AT_PORTAL = 6;
	// not the head: most props are a stand with an item or a head on it
	private static final EquipmentSlot[] ARMOR = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	private final Supplier<PerformanceSettings> settings;
	private final LiveTracker tracker;
	private final LivePortal portal;
	private final Party party = new Party(TextPatterns.defaults());
	private final FarStands stands = new FarStands();
	// asked for every entity in every frame, so they are worked out once a tick. 0 is off
	private double decoration;
	private double players;
	private double armor;
	private int ticks;

	public LiveFar(Supplier<PerformanceSettings> settings, LiveTracker tracker, LivePortal portal) {
		this.settings = settings;
		this.tracker = tracker;
		this.portal = portal;
	}

	public void onChat(String legacy) {
		party.onChat(legacy);
	}

	public void onPoll(LiveTracker.Poll poll) {
		party.onTab(poll.tab());
	}

	public void onWorldChange() {
		stands.clear();
		off();
	}

	private void off() {
		decoration = 0;
		players = 0;
		armor = 0;
	}

	public void onTick(Minecraft client) {
		off();
		Screen screen = client.gui.screen();
		if (screen instanceof TitleScreen || screen instanceof JoinMultiplayerScreen || screen instanceof DisconnectedScreen) party.onOffline();
		if (client.level == null || client.player == null || !tracker.inMiningArea() || tracker.currentShaft() != null) return;
		PerformanceSettings now = settings.get();
		if (now.farPlayers() && party.isKnown()) players = square(now.playersFrom());
		if (now.farArmor()) armor = square(now.armorFrom());
		if (!now.farDecoration() || !CAMP.equals(tracker.zone())) return;
		if (ticks++ % SCAN_TICKS == 0) stands.onScan(seen(client));
		decoration = square(now.decorationFrom());
	}

	private static double square(double blocks) {
		return blocks * blocks;
	}

	private static List<FarStands.Stand> seen(Minecraft client) {
		List<FarStands.Stand> out = new ArrayList<>();
		for (Entity entity : client.level.entitiesForRendering()) {
			if (entity instanceof ArmorStand stand) out.add(seen(stand));
		}
		return out;
	}

	private static FarStands.Stand seen(ArmorStand stand) {
		boolean armored = false;
		for (EquipmentSlot slot : ARMOR) armored |= !stand.getItemBySlot(slot).isEmpty();
		return new FarStands.Stand(stand.getId(), stand.getX(), stand.getY(), stand.getZ(), stand.isInvisible(), stand.hasCustomName(), armored);
	}

	public boolean isPartyKnown() {
		return party.isKnown();
	}

	public boolean isOn() {
		return decoration > 0 || players > 0;
	}

	public boolean hides(Entity entity) {
		if (entity instanceof ArmorStand stand) {
			return decoration > 0 && isPast(stand, decoration) && stands.isProp(seen(stand)) && !isAtPortal(stand);
		}
		return players > 0 && entity instanceof Player player && isPast(player, players) && isOther(player) && !party.has(player.getGameProfile().name())
				&& !isAtPortal(player);
	}

	private boolean isAtPortal(Entity entity) {
		return portal.near(entity.getX(), entity.getY(), entity.getZ(), AT_PORTAL);
	}

	public void undress(Player player, AvatarRenderState state) {
		if (armor <= 0 || !isPast(player, armor) || !isOther(player)) return;
		state.headEquipment = ItemStack.EMPTY;
		state.chestEquipment = ItemStack.EMPTY;
		state.legsEquipment = ItemStack.EMPTY;
		state.feetEquipment = ItemStack.EMPTY;
		// a head worn as a helmet isn't in the armor
		state.headItem.clear();
		state.wornHeadType = null;
	}

	private static boolean isPast(Entity entity, double square) {
		LocalPlayer you = Minecraft.getInstance().player;
		return you != null && you.distanceToSqr(entity) > square;
	}

	// Hypixel's NPCs are players too, only a real account has a version 4 id
	private static boolean isOther(Player player) {
		return player != Minecraft.getInstance().player && player.getUUID().version() == 4;
	}
}
