package dev.skysurveyor.corpse;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import dev.skysurveyor.data.CorpseSpots;
import dev.skysurveyor.data.CorpseSpots.Spot;
import dev.skysurveyor.data.CorpseType;
import dev.skysurveyor.detection.Shaft;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.CorpseLooted;
import dev.skysurveyor.hud.FossilWaypoint;
import dev.skysurveyor.settings.WaypointSettings;

// client thread. through walls ok, corpses + pings too (nick 12-08). reads, sends nothing
public final class LiveCorpses {
	// display choices
	private static final int SCAN_TICKS = 10;
	private static final int FILL_ALPHA = 0x30000000;
	private static final float WIDTH = 2.5f;
	private static final float TARGET_WIDTH = 6f;
	private static final double LABEL_ABOVE = 1;
	// organ donor ping, from PR 3, unconfirmed
	private static final String PING = "block.note_block.harp";

	private final Supplier<Shaft> shaft;
	private final Supplier<WaypointSettings> settings;
	private final CorpseMap map = new CorpseMap();
	private final PingFinder pings = new PingFinder();
	private List<CorpseMap.Box> boxes = List.of();
	private int ticks;

	public LiveCorpses(Supplier<Shaft> shaft, Supplier<WaypointSettings> settings) {
		this.shaft = shaft;
		this.settings = settings;
	}

	public void onTick(Minecraft client) {
		Shaft now = shaft.get();
		if (client.level == null || now == null || now.id() == null || !settings.get().isCorpse()) {
			boxes = List.of();
			return;
		}
		if (ticks++ % SCAN_TICKS == 0) scan(client.level, now);
		boxes = map.boxes(now, CorpseSpots.defaults().get(now.id().id()));
	}

	// every stand the client has, any distance
	private void scan(ClientLevel level, Shaft now) {
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof ArmorStand stand) || stand.isInvisible()) continue;
			CorpseType type = CorpseType.ofHelmet(skyblockId(stand.getItemBySlot(EquipmentSlot.HEAD)));
			if (type == null) continue;
			map.onStand(now, stand.getId(), type, dye(stand.getItemBySlot(EquipmentSlot.CHEST)), stand.getX(), stand.getY(), stand.getZ());
		}
	}

	public void onEvent(ShaftEvent event) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (!(event instanceof CorpseLooted looted) || player == null) return;
		map.onLoot(shaft.get(), looted.loot().type(), player.getX(), player.getY(), player.getZ());
	}

	// packet mixin, after ensureRunningOnSameThread
	public void onSound(Holder<SoundEvent> sound, float pitch) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player == null || boxes.isEmpty()) return;
		String id = sound.unwrapKey().map(key -> key.identifier().toString()).orElseGet(() -> sound.value().location().toString());
		if (!id.equals("minecraft:" + PING)) return;
		pings.onPing(shaft.get(), System.currentTimeMillis(), player.getX(), player.getY(), player.getZ(), pitch,
				boxes.stream().map(CorpseMap.Box::at).toList());
	}

	// BEFORE_GIZMOS, inside vanillas frame collector
	public void render() {
		List<CorpseMap.Box> shown = boxes;
		if (shown.isEmpty()) return;
		int unknown = settings.get().corpseRgb();
		Spot target = pings.target(shaft.get(), System.currentTimeMillis());
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		for (CorpseMap.Box box : shown) {
			Spot at = box.at();
			int rgb = box.rgb() < 0 ? unknown : box.rgb();
			int stroke = 0xFF000000 | rgb;
			boolean pinged = at.equals(target);
			float width = pinged ? TARGET_WIDTH : WIDTH;
			double distance = CorpseMap.distance(at, eye.x, eye.y, eye.z);
			// fill tints the screen from inside, same as the fossil
			GizmoStyle style = FossilWaypoint.filled(distance) ? GizmoStyle.strokeAndFill(stroke, width, FILL_ALPHA | rgb)
					: GizmoStyle.stroke(stroke, width);
			double h = CorpseMap.HALF_WIDTH;
			Gizmos.cuboid(new AABB(at.x() - h, at.y(), at.z() - h, at.x() + h, at.y() + CorpseMap.HEIGHT, at.z() + h), style).setAlwaysOnTop();
			Vec3 label = new Vec3(at.x(), at.y() + CorpseMap.HEIGHT + LABEL_ABOVE, at.z());
			String text = (pinged ? "Ping: " : "") + CorpseMap.label(box, distance);
			Gizmos.billboardText(text, label, TextGizmo.Style.forColorAndCentered(stroke).withScale(FossilWaypoint.textScale(eye.distanceTo(label))))
					.setAlwaysOnTop();
		}
	}

	// null = no skyblock id
	private static String skyblockId(ItemStack stack) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		return data == null ? null : data.copyTag().getString("id").orElse(null);
	}

	// -1 = not dyed
	private static int dye(ItemStack stack) {
		DyedItemColor color = stack.get(DataComponents.DYED_COLOR);
		return color == null ? -1 : color.rgb() & 0xFFFFFF;
	}
}
