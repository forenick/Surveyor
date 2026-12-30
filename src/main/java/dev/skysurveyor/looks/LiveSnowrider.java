package dev.skysurveyor.looks;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Entity;

// Hypixel draws the Snowrider rune as an item display at the feet with a ring of dust around it
public final class LiveSnowrider {
	private static final String MODEL = "hypixel_skyblock:item/cosmetic/taylor/winter26/snowflake_";
	private static final int RING_FROM = 0x56A6E4;
	private static final int RING_TO = 0xE5F9FF;
	private static final double RANGE = 1.5;
	// a bit wider than the ring, its owner may have moved since
	private static final double RING = 1;

	private final BooleanSupplier on;
	private final Map<ItemDisplay, Boolean> mine = new WeakHashMap<>();

	public LiveSnowrider(BooleanSupplier on) {
		this.on = on;
	}

	public boolean hides(ItemDisplay display) {
		if (!on.getAsBoolean()) return false;
		Boolean own = mine.get(display);
		if (own == null) {
			if (!isSnowflake(display)) return false;
			// only where it first shows says whose it is: it stays behind for a moment when you walk off
			own = atMyFeet(display.getX(), display.getY(), display.getZ());
			mine.put(display, own);
		}
		return own && firstPerson();
	}

	public boolean hides(ParticleOptions particle, double x, double y, double z) {
		if (!on.getAsBoolean() || !firstPerson() || !(particle instanceof DustColorTransitionOptions dust)) return false;
		if (!dust.getFromColor().equals(ARGB.vector3fFromRGB24(RING_FROM)) || !dust.getToColor().equals(ARGB.vector3fFromRGB24(RING_TO))) return false;
		if (nearSomeone(x, y, z)) return false;
		return atMyFeet(x, y, z) || mine.entrySet().stream().anyMatch(entry -> entry.getValue() && !entry.getKey().isRemoved() && around(entry.getKey(), x, y, z));
	}

	private static boolean isSnowflake(ItemDisplay display) {
		var model = display.getItemStack().get(DataComponents.ITEM_MODEL);
		return model != null && model.toString().startsWith(MODEL);
	}

	private static boolean atMyFeet(double x, double y, double z) {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && around(player, x, y, z);
	}

	// someone standing on you has their own rune, whoever is nearest to it wears it
	private static boolean around(Entity center, double x, double y, double z) {
		double away = center.distanceToSqr(x, y, z);
		if (away > RANGE * RANGE) return false;
		LocalPlayer player = Minecraft.getInstance().player;
		return player.level().players().stream().noneMatch(other -> other != player && other.distanceToSqr(x, y, z) <= away);
	}

	// standing in someone's ring you're nearer to a part of it than they are
	private static boolean nearSomeone(double x, double y, double z) {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && player.level().players().stream().anyMatch(other -> other != player && other.distanceToSqr(x, y, z) <= RING * RING);
	}

	private static boolean firstPerson() {
		return Minecraft.getInstance().options.getCameraType().isFirstPerson();
	}
}
