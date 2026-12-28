package dev.skysurveyor.wear;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.function.Supplier;

import com.google.common.collect.MapMaker;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityRenderLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState.ShadowPiece;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.McCompat;
import dev.skysurveyor.util.Threads;

// what a player wears and what goes along with him. none of it is an entity, so nothing to hit or click
public final class LiveWear {
	private static final RenderStateDataKey<Outfit> WORN = RenderStateDataKey.create(() -> "surveyor outfit");
	private static final RenderStateDataKey<Near> NEAR = RenderStateDataKey.create(() -> "surveyor company");
	private static final float PIXEL = 1f / 16;
	// a player is drawn this much smaller than his model
	private static final float PLAYER = 0.9375f;
	private static final float FROM_ABOVE = -0.16f;
	private static final float NECK = 24;
	private static final float HEAD_TOP = 33;
	// a pet this close to the camera would fill the screen
	private static final double TOO_CLOSE = 1.2;

	private record Near(Beside pet, float grown) {
	}

	// a pet as it is this frame, from the player's feet
	private record Beside(Shape shape, Matrix4f[] parts, double x, double y, double z, float yaw, float size, int light, float shadow, List<ShadowPiece> under) {
	}

	private final Supplier<Outfit> own;
	private final Shapes shapes = new Shapes();
	private final WearPictures pictures = new WearPictures();
	// by the object itself: entities are equal when their id is, and the server gives an id out again
	private final Map<Entity, Company> company = new MapMaker().weakKeys().makeMap();
	private ClientLevel level;
	private final PetPreview preview = new PetPreview();
	private Map<UUID, Outfit> others = Map.of();

	public LiveWear(Supplier<Outfit> own) {
		this.own = own;
	}

	public void register() {
		Threads.daemon("Surveyor shapes").newThread(shapes::load).start();
		LivingEntityRenderLayerRegistrationCallback.EVENT.register((type, renderer, helper, context) -> {
			Guard.run("cosmetic layer", () -> {
				if (renderer instanceof AvatarRenderer<?> avatar) helper.register(new WornLayer(avatar, this));
			});
		});
	}

	public void others(Map<UUID, Outfit> outfits) {
		others = Map.copyOf(outfits);
	}

	Shape shape(Wearable wearable) {
		return shapes.get(wearable);
	}

	static Outfit worn(AvatarRenderState state) {
		return state.getData(WORN);
	}

	public void mark(AvatarRenderState state, UUID player) {
		Outfit outfit = player.equals(Minecraft.getInstance().getUser().getProfileId()) ? own.get() : others.getOrDefault(player, Outfit.NONE);
		state.setData(WORN, outfit.isEmpty() || state.isInvisible || state.isSpectator ? null : outfit);
		state.setData(NEAR, null);
	}

	// only for players in the world: the inventory shows a hat and a back item, nothing beside you
	public void near(Entity entity, AvatarRenderState state) {
		Outfit outfit = worn(state);
		if (outfit == null) return;
		Minecraft minecraft = Minecraft.getInstance();
		// some mods draw your own body in first person, there a hat would hang in front of the camera
		if (entity == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson()) {
			state.setData(WORN, null);
			return;
		}
		if (!state.hasPose(Pose.STANDING) && !state.hasPose(Pose.CROUCHING)) return;
		LiveFloor floor = new LiveFloor(entity.level());
		Company with = company.computeIfAbsent(entity, e -> new Company(floor, new Random()));
		with.move(state.ageInTicks / 20.0, state.x, state.y, state.z, state.bodyRot + state.yRot, entity.onGround(), shapes.get(outfit.pet()));
		state.setData(NEAR, new Near(beside(with.pet(), state, floor), with.grown()));
	}

	private static Beside beside(Pet pet, AvatarRenderState state, LiveFloor floor) {
		if (pet == null) return null;
		Minecraft minecraft = Minecraft.getInstance();
		PetBody body = pet.body;
		double y = body.seenY();
		double close = minecraft.gameRenderer.mainCamera().position().distanceTo(new Vec3(body.x, y + 0.3, body.z));
		float size = pet.size() * (float) Math.clamp((close - TOO_CLOSE) / 0.6, 0, 1);
		if (size <= 0) return null;
		List<ShadowPiece> under = minecraft.options.entityShadows().get() ? floor.shadow(body.x, y, body.z, pet.shadow * size) : List.of();
		return new Beside(pet.shape, pet.pose(state.ageInTicks / 20.0), body.x - state.x, y - state.y, body.z - state.z, (float) body.yaw, size,
				floor.light(body.x, y, body.z), pet.shadow * size, under);
	}

	// full light, the state still has the light of the world here
	private Beside tried(Shape shape, AvatarRenderState state) {
		double seconds = state.ageInTicks / 20.0;
		Pet pet = preview.at(seconds, shape);
		if (pet == null) return null;
		PetBody body = pet.body;
		return new Beside(shape, pet.pose(seconds), body.x, body.seenY(), body.z, (float) body.yaw, pet.size(), LightCoordsUtil.FULL_BRIGHT, 0, List.of());
	}

	// you in an outfit, yaw 0 looks at your face. pixel = size of a pixel of the skin, feet = how far down you are,
	// false outside a world: no player to draw there
	public boolean preview(GuiGraphicsExtractor graphics, Outfit outfit, int x, int y, int width, int height, float yaw, float pixel, float feet) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null) return false;
		float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
		if (!(minecraft.getEntityRenderDispatcher().extractEntity(minecraft.player, partialTick) instanceof AvatarRenderState state)) return false;
		state.setData(WORN, outfit.isEmpty() ? null : outfit);
		state.setData(NEAR, new Near(tried(shapes.get(outfit.pet()), state), 1));
		state.shadowPieces.clear();
		state.outlineColor = 0;
		state.pose = Pose.STANDING;
		state.isCrouching = false;
		state.nameTag = null;
		state.bodyRot = 0;
		state.yRot = 0;
		state.xRot = 0;
		float block = pixel / PIXEL / PLAYER;
		Quaternionf rotation = new Quaternionf().rotateZ(Mth.PI).rotateX(FROM_ABOVE).rotateY((yaw + 180) * Mth.DEG_TO_RAD);
		graphics.entity(state, block, new Vector3f(0, (feet - height / 2f) / block, 0), rotation, null, x, y, x + width, y + height);
		return true;
	}

	// the top of your head or of your hat, in pixels of the skin from the floor
	public float top(Outfit outfit) {
		Shape hat = shapes.get(outfit.hat());
		return hat == null ? HEAD_TOP : Math.max(HEAD_TOP, NECK + hat.top * hat.scale);
	}

	// a still of it, on its place as soon as it's painted
	public void picture(GuiGraphicsExtractor graphics, Wearable wearable, Gem gem, int x, int y, int width, int height) {
		int scale = Minecraft.getInstance().getWindow().getGuiScale();
		Identifier texture = pictures.get(wearable, gem, width * scale, height * scale, Util.getMillis());
		if (texture != null) graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0, 0, width, height, width, height);
	}

	public void onTick() {
		// a pet knows the world it walks in, and that one would stay in memory after you left
		ClientLevel now = Minecraft.getInstance().level;
		if (now != level) {
			level = now;
			company.clear();
		}
		pictures.clean(Util.getMillis());
	}

	public void close() {
		pictures.close();
	}

	public void draw(AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector) {
		Near near = state.getData(NEAR);
		Outfit outfit = worn(state);
		if (near == null || outfit == null) return;
		// the game draws someone who sneaks a bit lower, the floor stays where it is
		double floor = state.isCrouching ? state.scale * 2 / 16.0 : 0;
		if (near.pet() != null) pet(near.pet(), outfit.pet().picture(outfit.gem()), floor, pose, collector);
		draw(outfit.around(), outfit.gem(), PLAYER, floor, state, pose, collector);
		if (near.grown() > 0) draw(outfit.ground(), outfit.gem(), PLAYER * near.grown(), floor, state, pose, collector);
	}

	private static void pet(Beside pet, String picture, double floor, PoseStack pose, SubmitNodeCollector collector) {
		pose.pushPose();
		try {
			pose.translate(pet.x(), pet.y() + floor, pet.z());
			if (!pet.under().isEmpty()) collector.submitShadow(pose, pet.shadow(), pet.under());
			McCompat.rotate(pose, new Quaternionf().rotationY(-pet.yaw() * Mth.DEG_TO_RAD));
			float pixel = pet.size() * pet.shape().scale * PIXEL;
			pose.scale(pixel, pixel, pixel);
			ShapeDraw.draw(pet.shape(), picture, pet.parts(), pose, collector, pet.light());
		} finally {
			pose.popPose();
		}
	}

	private void draw(Wearable wearable, Gem gem, float size, double floor, AvatarRenderState state, PoseStack pose, SubmitNodeCollector collector) {
		Shape shape = shapes.get(wearable);
		if (shape == null) return;
		pose.pushPose();
		try {
			pose.translate(0, floor, 0);
			float pixel = size * shape.scale * PIXEL;
			pose.scale(pixel, pixel, pixel);
			ShapeDraw.draw(shape, wearable.picture(gem), shape.pose(state.ageInTicks / 20.0), pose, collector, state.lightCoords);
		} finally {
			pose.popPose();
		}
	}
}
