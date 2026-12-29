package dev.skysurveyor.recorder;

import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Display.BlockDisplay;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.Display.TextDisplay;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import dev.skysurveyor.util.TextUtil;

// armor stands alone miss a rune, Hypixel can also draw one with display entities
final class NearFeet {
	private static final double RANGE = 3;

	private final Function<ItemStack, JsonObject> describeItem;
	private String last = "";

	NearFeet(Function<ItemStack, JsonObject> describeItem) {
		this.describeItem = describeItem;
	}

	static boolean near(double x, double y, double z) {
		LocalPlayer player = Minecraft.getInstance().player;
		return player != null && player.position().distanceToSqr(x, y, z) <= RANGE * RANGE;
	}

	void reset() {
		last = "";
	}

	JsonArray changed(LocalPlayer player) {
		JsonArray entities = new JsonArray();
		for (Entity entity : player.level().getEntities(player, player.getBoundingBox().inflate(RANGE))) {
			if (!(entity instanceof Player)) entities.add(describe(entity, player));
		}
		String signature = entities.toString();
		if (signature.equals(last)) return null;
		last = signature;
		return entities;
	}

	private JsonObject describe(Entity entity, LocalPlayer player) {
		JsonObject json = new JsonObject();
		json.addProperty("id", entity.getId());
		json.addProperty("entity", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
		json.addProperty("dx", tenths(entity.getX() - player.getX()));
		json.addProperty("dy", tenths(entity.getY() - player.getY()));
		json.addProperty("dz", tenths(entity.getZ() - player.getZ()));
		json.addProperty("invisible", entity.isInvisible());
		if (entity.getVehicle() != null) json.addProperty("rides", entity.getVehicle() == player ? "player" : "entity");
		if (entity.hasCustomName()) json.addProperty("name", TextUtil.toLegacy(entity.getCustomName()));
		switch (entity) {
			case ItemDisplay display -> json.add("item", describe(display.getItemStack()));
			case BlockDisplay display -> json.addProperty("block", display.getBlockState().toString());
			case TextDisplay display -> json.addProperty("text", TextUtil.toLegacy(display.getText()));
			case LivingEntity living -> {
				for (EquipmentSlot slot : EquipmentSlot.VALUES) {
					ItemStack stack = living.getItemBySlot(slot);
					if (!stack.isEmpty()) json.add(slot.getName(), describe(stack));
				}
			}
			default -> {
			}
		}
		return json;
	}

	private JsonObject describe(ItemStack stack) {
		JsonObject item = describeItem.apply(stack);
		if (item == null) return null;
		var model = stack.get(DataComponents.ITEM_MODEL);
		if (model != null) item.addProperty("model", model.toString());
		var profile = stack.get(DataComponents.PROFILE);
		// only a hash: an anonymized log leaves the profile out, and this still tells two heads apart
		if (profile != null) item.addProperty("texture", profile.partialProfile().properties().get("textures").hashCode());
		return item;
	}

	private static double tenths(double value) {
		return Math.round(value * 10) / 10.0;
	}
}
