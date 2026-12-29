package dev.skysurveyor.screen;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import io.wispforest.owo.ui.component.UIComponents;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.UIComponent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ResolvableProfile;

import dev.skysurveyor.Surveyor;
import dev.skysurveyor.data.IconRules;
import dev.skysurveyor.data.SkyblockItems;

final class ItemIcons {
	private final Map<String, ItemStack> cache = new HashMap<>();
	private final IconRules standIns = IconRules.defaults();
	private final SkyblockItems items = SkyblockItems.defaults();

	ItemStack stack(String name) {
		return bound() ? cache.computeIfAbsent(name, this::create) : ItemStack.EMPTY;
	}

	UIComponent sized(String id, String name, int size) {
		return UIComponents.item(id == null ? stack(name) : byId(id, name)).sizing(Sizing.fixed(size), Sizing.fixed(size));
	}

	ItemStack byId(String id, String name) {
		return bound() ? cache.computeIfAbsent("#" + id, key -> createById(id, name)) : ItemStack.EMPTY;
	}

	static ItemStack of(Item item) {
		return bound() ? new ItemStack(item) : ItemStack.EMPTY;
	}

	// Mod Menu opens the screen before any world was, and an item made then throws
	private static boolean bound() {
		return Items.PAPER.builtInRegistryHolder().areComponentsBound();
	}

	// SkyBlock's own look comes with Hypixel's server pack, without it every gem is the same item
	boolean ownLook(String name) {
		SkyblockItems.Info info = items.get(name);
		Identifier model = info == null || info.model() == null ? null : Identifier.tryParse(info.model());
		return model != null && isLoaded(model);
	}

	static ItemStack head(String id, String value, String signature) {
		ItemStack stack = new ItemStack(Items.PLAYER_HEAD);
		CompoundTag data = new CompoundTag();
		data.putString("id", id);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
		PropertyMap properties = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value, signature)));
		GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(id.getBytes(StandardCharsets.UTF_8)), "Surveyor", properties);
		stack.set(DataComponents.PROFILE, ResolvableProfile.createResolved(profile));
		return stack;
	}

	private ItemStack createById(String id, String name) {
		List<String> skin = Surveyor.MONEY.skins().get(id);
		if (skin != null) return head(id, skin.get(0), skin.size() > 1 ? skin.get(1) : null);
		SkyblockItems.Info info = items.byId(id);
		ItemStack stack = new ItemStack(standIn(name == null ? id : name));
		CompoundTag data = new CompoundTag();
		data.putString("id", id);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
		String modelName = info != null && info.model() != null ? info.model() : Surveyor.MONEY.models().get(id);
		Identifier model = modelName == null ? null : Identifier.tryParse(modelName);
		if (model != null && isLoaded(model)) stack.set(DataComponents.ITEM_MODEL, model);
		if (info != null && info.glint() || id.equals("ENCHANTED_BOOK")) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}

	private ItemStack create(String name) {
		ItemStack stack = new ItemStack(standIn(name));
		SkyblockItems.Info info = items.get(name);
		if (info == null) {
			if (name.startsWith("Enchanted ")) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
			return stack;
		}

		CompoundTag data = new CompoundTag();
		data.putString("id", info.id());
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
		Identifier model = info.model() == null ? null : Identifier.tryParse(info.model());
		if (model != null && isLoaded(model)) stack.set(DataComponents.ITEM_MODEL, model);
		if (info.glint()) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
		return stack;
	}

	private static boolean isLoaded(Identifier model) {
		return !(Minecraft.getInstance().getModelManager().getItemModel(model) instanceof MissingItemModel);
	}

	private Item standIn(String name) {
		Item item = item(standIns.itemId(name));
		return item == Items.PAPER ? item(IconRules.vanillaId(name)) : item;
	}

	private static Item item(String name) {
		Identifier id = Identifier.tryParse(name);
		Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.getValue(id);
		return item == Items.AIR ? Items.PAPER : item;
	}
}
