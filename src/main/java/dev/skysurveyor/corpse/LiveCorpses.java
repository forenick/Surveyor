package dev.skysurveyor.corpse;

import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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

// client thread. a box where the pings proved a corpse (through walls ok then), or on a corpse
// u really see: on screen + nothing in between. no stand read through walls (nick 12-09)
public final class LiveCorpses {
	// display choices
	private static final int LOOK_TICKS = 5;
	private static final double SEE_RANGE = 64;
	private static final int FILL_ALPHA = 0x30000000;
	private static final float WIDTH = 2.5f;
	private static final double LABEL_ABOVE = 1;
	// organ donor ping, pitch = distance (log 12-09)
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
		if (client.level == null || client.player == null || now == null || now.id() == null || !settings.get().isCorpse()) {
			boxes = List.of();
			return;
		}
		List<Spot> fixed = spots(now);
		List<Spot> confirmed = pings.confirmed(now);
		if (ticks++ % LOOK_TICKS == 0) look(client, now, fixed);
		boxes = map.boxes(now, fixed, confirmed);
	}

	// stands u really see, nothing read before the see check
	private void look(Minecraft client, Shaft now, List<Spot> fixed) {
		LocalPlayer player = client.player;
		Vec3 eye = player.getEyePosition();
		Vec3 view = player.getViewVector(1);
		double cos = Math.cos(halfFov(client));
		for (ArmorStand stand : player.level().getEntitiesOfClass(ArmorStand.class, player.getBoundingBox().inflate(SEE_RANGE))) {
			if (map.seen(stand.getId())) continue;
			Vec3 to = stand.getBoundingBox().getCenter().subtract(eye);
			// on screen + nothing opaque in between, nothing read before
			if (to.normalize().dot(view) < cos || !sees(player.level(), eye, stand) || stand.isInvisible()) continue;
			CorpseType type = CorpseType.ofHelmet(skyblockId(stand.getItemBySlot(EquipmentSlot.HEAD)));
			if (type == null) continue;
			map.onSeen(now, fixed, stand.getId(), type, dye(stand.getItemBySlot(EquipmentSlot.CHEST)), stand.getX(), stand.getY(), stand.getZ());
		}
	}

	// corpses sit in ice, packed ice or snow (peridot 2 save), clear ice + glass dont block, opaque blocks do.
	// vanillas hasLineOfSight counts ice as a wall
	private static boolean sees(Level level, Vec3 eye, ArmorStand stand) {
		AABB box = stand.getBoundingBox();
		for (Vec3 to : List.of(stand.getEyePosition(), box.getCenter(), new Vec3(box.getCenter().x, box.maxY - 0.1, box.getCenter().z))) {
			Boolean blocked = BlockGetter.traverseBlocks(eye, to, level, (l, pos) -> l.getBlockState(pos).isSolidRender() ? Boolean.TRUE : null,
					l -> Boolean.FALSE);
			if (!blocked) return true;
		}
		return false;
	}

	// widest half angle of the screen, fov setting is vertical
	private static double halfFov(Minecraft client) {
		double v = Math.toRadians(client.options.fov().get()) / 2;
		double aspect = client.getWindow().getWidth() / (double) Math.max(1, client.getWindow().getHeight());
		return Math.atan(Math.tan(v) * aspect);
	}

	public void onEvent(ShaftEvent event) {
		LocalPlayer player = Minecraft.getInstance().player;
		Shaft now = shaft.get();
		if (!(event instanceof CorpseLooted) || player == null || now == null) return;
		map.onLoot(now, spots(now), player.getX(), player.getY(), player.getZ());
		pings.onLoot(now);
	}

	// packet mixin, after ensureRunningOnSameThread. x NaN = no pos in the packet, ur own then
	public void onSound(Holder<SoundEvent> sound, float pitch, double x, double y, double z) {
		LocalPlayer player = Minecraft.getInstance().player;
		Shaft now = shaft.get();
		if (player == null || now == null || !settings.get().isCorpse()) return;
		String id = sound.unwrapKey().map(key -> key.identifier().toString()).orElseGet(() -> sound.value().location().toString());
		if (!id.equals("minecraft:" + PING)) return;
		List<Spot> candidates = map.candidates(now, spots(now));
		if (candidates.isEmpty()) return;
		if (Double.isNaN(x)) pings.onPing(now, player.getX(), player.getY(), player.getZ(), pitch, candidates);
		else pings.onPing(now, x, y, z, pitch, candidates);
	}

	// BEFORE_GIZMOS, inside vanillas frame collector
	public void render() {
		List<CorpseMap.Box> shown = boxes;
		if (shown.isEmpty()) return;
		int plain = settings.get().corpseRgb();
		Vec3 eye = Minecraft.getInstance().gameRenderer.mainCamera().position();
		for (CorpseMap.Box box : shown) {
			Spot at = box.at();
			int rgb = box.rgb() < 0 ? plain : box.rgb();
			int stroke = 0xFF000000 | rgb;
			double distance = CorpseMap.distance(at, eye.x, eye.y, eye.z);
			// fill tints the screen from inside, same as the fossil
			GizmoStyle style = FossilWaypoint.filled(distance) ? GizmoStyle.strokeAndFill(stroke, WIDTH, FILL_ALPHA | rgb)
					: GizmoStyle.stroke(stroke, WIDTH);
			double h = CorpseMap.HALF_WIDTH;
			Gizmos.cuboid(new AABB(at.x() - h, at.y(), at.z() - h, at.x() + h, at.y() + CorpseMap.HEIGHT, at.z() + h), style).setAlwaysOnTop();
			Vec3 label = new Vec3(at.x(), at.y() + CorpseMap.HEIGHT + LABEL_ABOVE, at.z());
			Gizmos.billboardText(CorpseMap.label(box, distance), label,
					TextGizmo.Style.forColorAndCentered(stroke).withScale(FossilWaypoint.textScale(eye.distanceTo(label)))).setAlwaysOnTop();
		}
	}

	private static List<Spot> spots(Shaft now) {
		return CorpseSpots.defaults().get(now.id() == null ? null : now.id().id());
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
