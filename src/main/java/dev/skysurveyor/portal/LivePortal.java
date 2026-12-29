package dev.skysurveyor.portal;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.hud.FossilWaypoint;
import dev.skysurveyor.portal.PortalStands.Portal;
import dev.skysurveyor.settings.PortalSettings;
import dev.skysurveyor.util.TextUtil;

// found by reading the world, so it's drawn with depth: never setAlwaysOnTop here
public final class LivePortal {
	private static final int SCAN_TICKS = 10;
	private static final double BEAM_HALF = 0.15;
	private static final double LINE_AHEAD = 1;
	private static final double LINE_BELOW = 0.1;
	private static final double PREVIEW_AHEAD = 6;
	private static final double PREVIEW_LEFT = 4;
	private static final long PREVIEW_COOLDOWN = 12_000;
	private static final int BACK_PAD = 2;

	private final PortalStands stands = new PortalStands(TextPatterns.defaults());
	private final Supplier<PortalSettings> settings;
	private final Supplier<Long> cooldownLeft;
	private Portal preview;
	private Supplier<PortalSettings> previewLook;
	private int ticks;

	public LivePortal(Supplier<PortalSettings> settings, Supplier<Long> cooldownLeft) {
		this.settings = settings;
		this.cooldownLeft = cooldownLeft;
	}

	public void onTick(Minecraft client) {
		if (client.level == null || ticks++ % SCAN_TICKS != 0) return;
		List<PortalStands.Stand> seen = new ArrayList<>();
		for (Entity entity : client.level.entitiesForRendering()) {
			if (!(entity instanceof ArmorStand stand) || !stand.hasCustomName()) continue;
			Component name = stand.getCustomName();
			if (name == null) continue;
			seen.add(new PortalStands.Stand(stand.getId(), TextUtil.toLegacy(name), stand.getX(), stand.getY(), stand.getZ()));
		}
		stands.onScan(System.currentTimeMillis(), seen);
	}

	public void onEvent(ShaftEvent event) {
		if (event instanceof ShaftEvent.ShaftEntered) stands.onShaftEntered();
		if (event instanceof ShaftEvent.PortalSpawned spawned) stands.onPortalSpawned(System.currentTimeMillis(), spawned.foundByYou());
	}

	public void onWorldChange() {
		stands.onWorldChange();
	}

	public Long ownLeft() {
		return stands.ownLeft(ownName(), System.currentTimeMillis());
	}

	public boolean near(double x, double y, double z, double range) {
		for (Portal portal : stands.all()) {
			if (portal.distance(x, y, z) <= range) return true;
		}
		return false;
	}

	public void preview(Supplier<PortalSettings> look) {
		LocalPlayer player = Minecraft.getInstance().player;
		previewLook = look;
		if (look == null || player == null) {
			preview = null;
			return;
		}
		Vec3 view = player.getLookAngle();
		Vec3 flat = new Vec3(view.x, 0, view.z);
		flat = flat.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : flat.normalize();
		Vec3 left = new Vec3(flat.z, 0, -flat.x);
		Vec3 at = player.position().add(flat.scale(PREVIEW_AHEAD)).add(left.scale(PREVIEW_LEFT));
		preview = new Portal(ownName(), (int) Math.floor(at.x), (int) Math.floor(player.getY()), (int) Math.floor(at.z),
				System.currentTimeMillis(), "preview");
	}

	public void render() {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		long now = System.currentTimeMillis();
		Portal fake = preview;
		Supplier<PortalSettings> look = previewLook;
		if (fake != null && look != null) {
			draw(client, look.get(), fake, now);
			return;
		}
		PortalSettings shown = settings.get();
		if (!shown.isShow()) return;
		for (Portal portal : stands.shown(ownName(), shown.whose())) draw(client, shown, portal, now);
	}

	private void draw(Minecraft client, PortalSettings s, Portal portal, long now) {
		Camera camera = client.gameRenderer.mainCamera();
		Vec3 eye = camera.position();
		double distance = portal.distance(eye.x, eye.y, eye.z);
		int x = portal.x();
		int y = portal.y();
		int z = portal.z();
		if (s.beam()) {
			Gizmos.cuboid(new AABB(x + 0.5 - BEAM_HALF, y + PortalBox.HEIGHT, z + 0.5 - BEAM_HALF, x + 0.5 + BEAM_HALF,
					y + PortalBox.HEIGHT + s.beamHeight(), z + 0.5 + BEAM_HALF), GizmoStyle.fill(s.beamArgb()));
		}
		if (s.box()) {
			int stroke = 0xFF000000 | s.boxRgb();
			float width = PortalBox.lineWidth(s.boxWidth());
			boolean fill = (s.fillArgb() >>> 24) > 0 && FossilWaypoint.filled(distance);
			Gizmos.cuboid(new AABB(x, y, z, x + 1, y + PortalBox.HEIGHT, z + 1),
					fill ? GizmoStyle.strokeAndFill(stroke, width, s.fillArgb()) : GizmoStyle.stroke(stroke, width));
		}
		if (s.line()) line(camera, s, new Vec3(x + 0.5, y + PortalBox.HEIGHT / 2.0, z + 0.5));
		if (s.label()) label(client, camera, s, portal, distance, now);
	}

	private static void line(Camera camera, PortalSettings s, Vec3 to) {
		Vec3 from = camera.position().add(vec(camera.forwardVector()).scale(LINE_AHEAD)).subtract(vec(camera.upVector()).scale(LINE_BELOW));
		Vec3 along = to.subtract(from);
		double length = along.length();
		if (length < 1e-3) return;
		Vec3 dir = along.scale(1 / length);
		float width = PortalBox.lineWidth(s.lineWidth());
		for (double[] dash : PortalBox.dashes(s.lineStyle(), length)) {
			Gizmos.line(from.add(dir.scale(dash[0])), from.add(dir.scale(dash[1])), s.lineArgb(), width);
		}
	}

	private void label(Minecraft client, Camera camera, PortalSettings s, Portal portal, double distance, long now) {
		// valueOf keeps the ?: a Long. with a plain long Java unboxes the null of left() and throws
		Long despawn = portal == preview ? Long.valueOf(PortalStands.LIFE_MILLIS - (now - portal.since()) % PortalStands.LIFE_MILLIS)
				: stands.left(portal, ownName(), now);
		Long cooldown = portal == preview ? Long.valueOf(PREVIEW_COOLDOWN - (now - portal.since()) % PREVIEW_COOLDOWN) : cooldownLeft.get();
		String text = PortalLabel.text(s.labelText(), distance, portal.owner(), now - portal.since(), despawn, cooldown);
		if (text.isBlank()) return;
		Vec3 at = new Vec3(portal.x() + 0.5, portal.y() + PortalBox.HEIGHT + PortalBox.LABEL_ABOVE, portal.z() + 0.5);
		Vec3 eye = camera.position();
		float scale = FossilWaypoint.textScale(eye.distanceTo(at)) * s.labelSize().scale;
		int back = s.backingArgb();
		if ((back >>> 24) > 0) {
			double px = scale / 16.0;
			double half = (client.font.width(text) / 2.0 + BACK_PAD) * px;
			double top = BACK_PAD * px;
			double bottom = -(client.font.lineHeight + BACK_PAD - 1) * px;
			Vec3 left = vec(camera.leftVector());
			Vec3 up = vec(camera.upVector());
			Vec3 c = at.add(vec(camera.forwardVector()).scale(0.01 + 0.002 * eye.distanceTo(at)));
			Vec3 tl = c.add(left.scale(half)).add(up.scale(top));
			Vec3 tr = c.add(left.scale(-half)).add(up.scale(top));
			Vec3 br = c.add(left.scale(-half)).add(up.scale(bottom));
			Vec3 bl = c.add(left.scale(half)).add(up.scale(bottom));
			Gizmos.rect(tl, bl, br, tr, GizmoStyle.fill(back));
		}
		Gizmos.billboardText(text, at, TextGizmo.Style.forColorAndCentered(0xFFFFFFFF).withScale(scale));
	}

	private static Vec3 vec(Vector3fc v) {
		return new Vec3(v.x(), v.y(), v.z());
	}

	private static String ownName() {
		LocalPlayer player = Minecraft.getInstance().player;
		return player == null ? null : player.getGameProfile().name();
	}
}
