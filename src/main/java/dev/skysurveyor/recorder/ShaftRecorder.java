package dev.skysurveyor.recorder;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Scoreboard;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.skysurveyor.debug.ChatWatch;
import dev.skysurveyor.debug.ShaftChecks;
import dev.skysurveyor.detection.EventText;
import dev.skysurveyor.detection.LiveTracker;
import dev.skysurveyor.detection.Pet;
import dev.skysurveyor.detection.PlayerChat;
import dev.skysurveyor.detection.ShaftEvent;
import dev.skysurveyor.detection.ShaftEvent.ShaftLeft;
import dev.skysurveyor.detection.TextPatterns;
import dev.skysurveyor.journal.JournalEntry;
import dev.skysurveyor.leap.LeapPath;
import dev.skysurveyor.leap.LeapWatch;
import dev.skysurveyor.leap.LiveLeap;
import dev.skysurveyor.mixin.BossHealthOverlayAccessor;
import dev.skysurveyor.mixin.PlayerTabOverlayAccessor;
import dev.skysurveyor.screen.SellPanel;
import dev.skysurveyor.settings.LiveSettings;
import dev.skysurveyor.settings.Settings;
import dev.skysurveyor.util.GameText;
import dev.skysurveyor.util.Guard;
import dev.skysurveyor.util.TextUtil;

public final class ShaftRecorder {
	static final Logger LOGGER = LoggerFactory.getLogger("Surveyor Recorder");

	public static final String EXTENSION = ".jsonl.gz";
	private static final double ENTITY_SCAN_RADIUS = 48;
	private static final double PARTICLE_RANGE = 4;
	private static final int PARTICLES_PER_SECOND = 40;
	private static final double CRACK_RANGE = 8;
	private static final TextPatterns PATTERNS = TextPatterns.defaults();

	private static final long CLOSE_WAIT_MILLIS = 5_000;

	private final Supplier<Settings> settings;
	private final LiveTracker tracker;
	private final String version;
	private RecordingWriter writer;
	private Long autoSession;
	private Long failedAuto;
	private String lastName;
	private int sameName;
	private final Set<String> marked = new HashSet<>();
	private double tickNanos;
	private BiConsumer<Long, String> markListener = (at, note) -> {
	};
	private final NameMask names = NameMask.defaults();
	private final UuidMask uuids = new UuidMask();
	private boolean anonymize;
	private final SlimLog slimLog = new SlimLog(PATTERNS);
	private boolean slim;
	private boolean extra;
	private String lastBossBars = "[]";
	private Near particlesNear;
	private long particleSecond = -1;
	private int particlesThisSecond;
	private boolean skipProfiles;
	private long startMillis;
	private int tick;

	private ClientLevel lastLevel;
	private List<String> lastScoreboard = List.of();
	private List<String> lastTabList = List.of();
	private String lastTabHeaderFooter = "";
	private String lastHeldItem = "";
	private final Map<Integer, String> knownStands = new HashMap<>();
	private final NearFeet nearFeet = new NearFeet(this::describeItem);
	private AbstractContainerScreen<?> lastScreen;
	private String lastScreenSignature = "";
	private String lastInventory = "";

	public ShaftRecorder(Supplier<Settings> settings, LiveTracker tracker, String version) {
		this.settings = settings;
		this.tracker = tracker;
		this.version = version;
	}

	public boolean isRecording() {
		return writer != null;
	}

	public Path start(Minecraft client, Long session, boolean extra) {
		stop();
		String name = LocalDateTime.now().format(RecordingFiles.NAME_TIME);
		sameName = name.equals(lastName) ? sameName + 1 : 1;
		lastName = name;
		if (sameName > 1) name += "_" + sameName;
		writer = new RecordingWriter(client.gameDirectory.toPath(), name, EXTENSION);
		failedAuto = null;
		startMillis = System.currentTimeMillis();
		autoSession = session;
		this.extra = extra;
		slim = session != null && !settings.get().dev().isFullLog();
		slimLog.reset();
		lastBossBars = "[]";
		marked.clear();
		names.reset();
		uuids.reset();
		anonymize = settings.get().dev().isAnonymize();
		skipProfiles = anonymize;
		lastScreen = null;
		lastScreenSignature = "";
		lastLevel = client.level;
		resetSnapshots();
		JsonObject event = event("start");
		event.addProperty("time", LocalDateTime.now().toString());
		event.addProperty("live", true);
		// a replay checks ZoneChanged lines only in a log that says it has them
		event.addProperty("zones", true);
		if (slim) event.addProperty("slim", true);
		event.addProperty("version", version);
		if (session != null) {
			event.addProperty("auto", true);
			event.addProperty("session", session);
		}
		event.add("settings", LiveSettings.toJson(settings.get()));
		if (anonymize) event.addProperty("anonymized", true);
		if (extra) event.addProperty("extra", true);
		Pet pet = tracker.pet();
		if (pet != null) {
			JsonObject petJson = new JsonObject();
			petJson.addProperty("name", pet.name());
			petJson.addProperty("level", pet.level());
			petJson.addProperty("rarity", String.valueOf(pet.rarity()));
			if (tracker.petLine() != null) petJson.addProperty("line", tracker.petLine());
			event.add("pet", petJson);
		}
		if (!TextPatterns.overrides().isEmpty()) {
			JsonArray overrides = new JsonArray();
			TextPatterns.overrides().forEach(overrides::add);
			event.add("patternOverrides", overrides);
		}
		write(event);
		return writer.file();
	}

	public Long takeFailedAuto() {
		Long failed = failedAuto;
		failedAuto = null;
		return failed;
	}

	public Long autoSession() {
		return writer == null ? null : autoSession;
	}

	public String logName() {
		return slim ? "Game log" : "Developer log";
	}

	public boolean isSlim() {
		return slim;
	}

	public long writtenBytes() {
		return writer == null ? 0 : writer.written();
	}

	public Path file() {
		return writer == null ? null : writer.file();
	}

	public void onSettings(Settings settings) {
		if (writer == null) return;
		JsonObject event = event("settings");
		event.add("settings", LiveSettings.toJson(settings));
		write(event);
	}

	public Path stop() {
		return stop(false);
	}

	public Path stop(boolean wait) {
		if (writer == null) {
			return null;
		}
		write(event("stop"));
		Path file = writer.file();
		writer.close();
		if (wait) writer.awaitClosed(CLOSE_WAIT_MILLIS);
		writer = null;
		return file;
	}

	public void onBlockHit(BlockPos pos) {
		if (writer == null) return;
		JsonObject event = event("block_hit");
		writePos(event, pos);
		write(event);
	}

	public void onBlockBreak(BlockPos pos, String block, int ticks, boolean clean, boolean boost, List<String> gone) {
		if (writer == null) return;
		JsonObject event = event("block_break");
		writePos(event, pos);
		event.addProperty("block", block);
		event.addProperty("ticks", ticks);
		event.addProperty("clean", clean);
		event.addProperty("boost", boost);
		if (!gone.isEmpty()) {
			JsonArray array = new JsonArray();
			gone.forEach(array::add);
			event.add("gone", array);
		}
		write(event);
	}

	public void onBlockCrack(LocalPlayer player, int id, BlockPos pos, int stage) {
		if (writer == null || slim || !player.blockPosition().closerThan(pos, CRACK_RANGE)) return;
		JsonObject event = event("block_crack");
		writePos(event, pos);
		event.addProperty("id", id);
		if (id == player.getId()) event.addProperty("own", true);
		event.addProperty("stage", stage);
		write(event);
	}

	private static void writePos(JsonObject event, BlockPos pos) {
		event.addProperty("x", pos.getX());
		event.addProperty("y", pos.getY());
		event.addProperty("z", pos.getZ());
	}

	public void mark(String note) {
		if (writer == null) return;
		JsonObject event = event("mark");
		event.addProperty("note", note);
		event.addProperty("fps", Minecraft.getInstance().getFps());
		write(event);
		markListener.accept(System.currentTimeMillis(), note);
	}

	public void onMark(BiConsumer<Long, String> listener) {
		markListener = listener;
	}

	public boolean quickMark(String category, String note, long at, int fps) {
		if (writer == null) return false;
		JsonObject event = new JsonObject();
		event.addProperty("t", Math.max(0, at - startMillis));
		event.addProperty("type", "mark");
		event.addProperty("note", note);
		event.addProperty("auto", "key");
		event.addProperty("category", category);
		event.addProperty("fps", fps);
		write(event);
		markListener.accept(at, category + (note == null || note.isBlank() ? "" : ": " + note));
		return true;
	}

	private void autoMark(String kind, String key, String note) {
		if (writer == null || !marked.add(kind + "|" + key)) return;
		JsonObject event = event("mark");
		event.addProperty("note", note);
		event.addProperty("auto", kind);
		event.addProperty("fps", Minecraft.getInstance().getFps());
		write(event);
	}

	public void onError(Guard.Failure failure) {
		if (writer == null) return;
		JsonObject event = event("error");
		event.addProperty("what", failure.what());
		event.addProperty("count", failure.count());
		event.addProperty("error", failure.error());
		event.addProperty("frame", failure.frame());
		write(event);
		autoMark("error", failure.what() + "|" + failure.frame(), failure.what() + ": " + failure.error());
	}

	public void onUnmatched(String text) {
		autoMark("unmatched", ChatWatch.key(text), text);
	}

	public void onLiveEvent(ShaftEvent event) {
		if (writer == null) return;
		JsonObject json = event("live");
		json.addProperty("event", EventText.of(event));
		write(json);
		if (event instanceof ShaftLeft left) {
			for (String failed : ShaftChecks.failed(left.shaft())) autoMark("check", failed, failed);
		}
	}

	public void onAbilityWidget(String line) {
		if (writer == null) return;
		JsonObject json = event("ability_widget");
		json.addProperty("line", line);
		write(json);
	}

	public void onGearSeen(String key, JsonElement value) {
		if (writer == null) return;
		JsonObject json = event("gear_seen");
		json.addProperty("key", key);
		json.add("value", value);
		write(json);
	}

	public void onEnterClick(Long since, boolean blocked) {
		if (writer == null) return;
		JsonObject json = event("enter_click");
		if (since != null) json.addProperty("since", since);
		if (blocked) json.addProperty("blocked", true);
		write(json);
	}

	public void onLeap(LeapWatch.Leap leap) {
		if (writer == null) return;
		JsonObject json = event("leap");
		json.addProperty("sword", leap.use().sword());
		json.addProperty("yaw", leap.use().yaw());
		json.addProperty("pitch", leap.use().pitch());
		json.addProperty("ground", leap.use().onGround());
		json.addProperty("vx", leap.vx());
		json.addProperty("vy", leap.vy());
		json.addProperty("vz", leap.vz());
		json.addProperty("delay", leap.delay());
		json.addProperty("clean", leap.clean());
		json.addProperty("sneak", leap.use().sneaking());
		json.addProperty("clicks", leap.clicks());
		write(json);
	}

	public void onLeapLanding(LiveLeap.Landing landing) {
		if (writer == null) return;
		JsonObject json = event("leap_landing");
		addPosition(json, landing.touched());
		if (landing.aim() != null) {
			json.addProperty("aim_off", off(landing.aim().touch(), landing.touched()));
			json.addProperty("aim_delay_ticks", landing.aim().delay());
		}
		json.addProperty("ring_off", off(landing.ring(), landing.touched()));
		json.addProperty("delay_ticks", landing.delay());
		json.addProperty("keys", landing.keys());
		json.addProperty("steady", landing.steady());
		write(json);
	}

	private static double off(LeapPath.Point ring, Vec3 touched) {
		return Math.round(touched.distanceTo(new Vec3(ring.x(), ring.y(), ring.z())) * 100) / 100.0;
	}

	public void onEntryFailed(long since) {
		if (writer == null) return;
		JsonObject json = event("entry_failed");
		json.addProperty("since", since);
		write(json);
	}

	public void onPatterns(List<String> overrides) {
		if (writer == null) return;
		JsonObject json = event("patterns");
		JsonArray lines = new JsonArray();
		overrides.forEach(lines::add);
		json.add("patternOverrides", lines);
		write(json);
	}

	public void onLiveEntry(JournalEntry entry) {
		if (writer == null) return;
		JsonObject json = event("live_entry");
		json.addProperty("shaft", entry.shaftId());
		json.addProperty("entered", entry.enteredAt() - startMillis);
		if (entry.searchMillis() != null) json.addProperty("search", entry.searchMillis());
		if (entry.perfection() != null) json.addProperty("perfection", entry.perfection());
		write(json);
	}

	public void onTitle(Component text, boolean subtitle) {
		if (writer == null) return;
		JsonObject event = event(subtitle ? "subtitle" : "title");
		event.addProperty("text", text.getString());
		event.addProperty("legacy", TextUtil.toLegacy(text));
		write(event);
	}

	public void onGameMessage(Component message, boolean overlay) {
		if (writer == null) return;
		String plain = message.getString();
		if (!overlay && PlayerChat.tagged(PATTERNS, TextPatterns.clean(plain))) return;
		JsonObject event = event(overlay ? "actionbar" : "chat");
		event.addProperty("text", plain);
		event.addProperty("legacy", TextUtil.toLegacy(message));
		List<String> hovers = TextUtil.hoverTexts(message);
		if (!hovers.isEmpty()) {
			JsonArray array = new JsonArray();
			hovers.forEach(array::add);
			event.add("hover", array);
		}
		write(event);
	}

	public void onTick(Minecraft client) {
		long started = System.nanoTime();
		tickBody(client);
		if (writer != null) tickNanos = tickNanos == 0 ? System.nanoTime() - started : tickNanos * 0.99 + (System.nanoTime() - started) * 0.01;
	}

	public double tickMillis() {
		return tickNanos / 1_000_000;
	}

	private void tickBody(Minecraft client) {
		// counts while off too, so it reads the scoreboard and tab list on the same ticks as LiveTracker
		tick++;
		if (writer != null && writer.failure() != null) {
			String why = writer.failure();
			failedAuto = autoSession;
			writer.close();
			writer = null;
			client.gui.hud.getChat().addClientSystemMessage(Component.literal("§c[Surveyor] Could not write the " + logName() + ": " + why));
		}
		if (writer == null) return;
		if (client.level != lastLevel) {
			lastLevel = client.level;
			resetSnapshots();
			write(event("world_change"));
		}
		if (client.level == null || client.player == null) return;

		if (slim) {
			if (tick % 10 == 0) {
				recordScoreboard(client.level.getScoreboard());
				recordTabList(client);
			}
			return;
		}
		if (tick % 5 == 0) recordScreen(client.gui.screen());
		if (extra && tick % 10 == 0) {
			recordBossBars(client);
			recordNearFeet(client.player);
		}
		if (tick % 10 == 0) {
			recordScoreboard(client.level.getScoreboard());
			recordTabList(client);
			recordHeldItem(client.player);
		}
		if (tick % 20 == 0) {
			recordArmorStands(client.level, client.player);
		}
		if (tick % 100 == 0) {
			JsonObject event = event("position");
			addPosition(event, client.player.position());
			write(event);
		}
	}

	private void recordScreen(Screen screen) {
		AbstractContainerScreen<?> shown = settings.get().dev().isRecordScreens() ? GameText.container(screen) : null;
		if (shown != lastScreen) {
			if (lastScreen != null) write(event("screen_close"));
			lastScreen = shown;
			lastScreenSignature = "";
			lastInventory = "";
		}
		if (shown == null) return;
		recordInventory(shown);
		JsonArray slots = new JsonArray();
		for (Slot slot : shown.getMenu().slots) {
			if (slot.container instanceof Inventory) continue;
			JsonObject item = describeItem(slot.getItem());
			if (item == null) continue;
			item.addProperty("slot", slot.index);
			slots.add(item);
		}
		String title = TextUtil.toLegacy(shown.getTitle());
		String signature = title + slots;
		if (signature.equals(lastScreenSignature)) return;
		boolean update = !lastScreenSignature.isEmpty();
		lastScreenSignature = signature;
		JsonObject event = event("screen");
		event.addProperty("title", title);
		if (update) event.addProperty("update", true);
		event.add("slots", slots);
		write(event);
	}

	private void recordInventory(AbstractContainerScreen<?> screen) {
		JsonArray slots = new JsonArray();
		for (Slot slot : screen.getMenu().slots) {
			if (!(slot.container instanceof Inventory) || slot.getItem().isEmpty()) continue;
			JsonObject item = new JsonObject();
			item.addProperty("slot", slot.index);
			item.addProperty("name", TextUtil.toLegacy(slot.getItem().getHoverName()));
			item.addProperty("count", slot.getItem().getCount());
			Boolean mark = SellPanel.mark(slot);
			if (mark != null) item.addProperty("edge", mark ? "green" : "red");
			slots.add(item);
		}
		String signature = slots.toString();
		if (signature.equals(lastInventory)) return;
		lastInventory = signature;
		JsonObject event = event("inventory");
		event.add("slots", slots);
		write(event);
	}

	private void recordBossBars(Minecraft client) {
		JsonArray bars = new JsonArray();
		for (LerpingBossEvent bar : ((BossHealthOverlayAccessor) client.gui.hud.getBossOverlay()).skysurveyor$getEvents().values()) {
			JsonObject json = new JsonObject();
			json.addProperty("name", TextUtil.toLegacy(bar.getName()));
			json.addProperty("progress", Math.round(bar.getProgress() * 100) / 100.0);
			json.addProperty("color", bar.getColor().name());
			bars.add(json);
		}
		String signature = bars.toString();
		if (signature.equals(lastBossBars)) return;
		lastBossBars = signature;
		JsonObject event = event("bossbar");
		event.add("bars", bars);
		write(event);
	}

	public void onSound(Holder<SoundEvent> sound, SoundSource source, double x, double y, double z, float volume, float pitch, Integer entity) {
		if (writer == null || !extra) return;
		String id = sound.unwrapKey().map(key -> key.identifier().toString()).orElseGet(() -> sound.value().location().toString());
		String path = id.startsWith("minecraft:") ? id.substring("minecraft:".length()) : id;
		if (!SoundFilter.keep(path)) return;
		JsonObject event = event("sound");
		event.addProperty("sound", id);
		event.addProperty("source", source.getName());
		if (entity != null) event.addProperty("entity", entity);
		else addPosition(event, new Vec3(x, y, z));
		event.addProperty("volume", Math.round(volume * 100) / 100.0);
		event.addProperty("pitch", Math.round(pitch * 100) / 100.0);
		write(event);
	}

	public interface Near {
		boolean near(double x, double y, double z, double range);
	}

	public void particlesNear(Near near) {
		particlesNear = near;
	}

	public void onParticle(ParticleOptions particle, double x, double y, double z, int count, float dx, float dy, float dz, float speed) {
		if (writer == null || !extra || particlesNear == null || !NearFeet.near(x, y, z) && !particlesNear.near(x, y, z, PARTICLE_RANGE)) return;
		long second = (System.currentTimeMillis() - startMillis) / 1000;
		if (second != particleSecond) {
			particleSecond = second;
			particlesThisSecond = 0;
		}
		if (++particlesThisSecond > PARTICLES_PER_SECOND) return;
		JsonObject event = event("particle");
		Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(particle.getType());
		event.addProperty("particle", id == null ? "?" : id.toString());
		ParticleTypes.CODEC.encodeStart(JsonOps.INSTANCE, particle).result().map(JsonElement::getAsJsonObject)
				.filter(options -> options.size() > 1).ifPresent(options -> event.add("options", options));
		addPosition(event, new Vec3(x, y, z));
		event.addProperty("count", count);
		event.addProperty("spread", Math.round(Math.max(dx, Math.max(dy, dz)) * 100) / 100.0);
		event.addProperty("speed", Math.round(speed * 100) / 100.0);
		write(event);
	}

	private void updateNames(Minecraft client) {
		List<String> online = new ArrayList<>();
		if (client.getConnection() != null) {
			for (PlayerInfo info : client.getConnection().getOnlinePlayers()) online.add(info.getProfile().name());
		}
		names.update(client.getUser().getName(), online);
	}

	private void resetSnapshots() {
		lastScoreboard = List.of();
		lastTabList = List.of();
		lastTabHeaderFooter = "";
		lastHeldItem = "";
		knownStands.clear();
		nearFeet.reset();
	}

	private void recordScoreboard(Scoreboard scoreboard) {
		List<String> lines = GameText.scoreboardLines(scoreboard);
		if (!lines.equals(lastScoreboard)) {
			lastScoreboard = lines;
			write(linesEvent("scoreboard", lines));
		}
	}

	private void recordTabList(Minecraft client) {
		if (client.getConnection() == null) return;
		List<String> lines = GameText.tabListLines(client);
		if (!lines.equals(lastTabList)) {
			lastTabList = lines;
			write(linesEvent("tablist", lines));
		}

		PlayerTabOverlayAccessor accessor = (PlayerTabOverlayAccessor) client.gui.hud.getTabList();
		String header = legacyOrEmpty(accessor.skysurveyor$getHeader());
		String footer = legacyOrEmpty(accessor.skysurveyor$getFooter());
		if (!(header + "\n" + footer).equals(lastTabHeaderFooter)) {
			lastTabHeaderFooter = header + "\n" + footer;
			JsonObject event = event("tab_header_footer");
			event.addProperty("header", header);
			event.addProperty("footer", footer);
			write(event);
		}
	}

	private void recordHeldItem(LocalPlayer player) {
		JsonObject item = describeItem(player.getInventory().getSelectedItem());
		String signature = item == null ? "" : item.toString();
		if (!signature.equals(lastHeldItem)) {
			lastHeldItem = signature;
			JsonObject event = event("held_item");
			event.add("item", item);
			write(event);
		}
	}

	private void recordNearFeet(LocalPlayer player) {
		JsonArray entities = nearFeet.changed(player);
		if (entities == null) return;
		JsonObject event = event("near_feet");
		event.add("entities", entities);
		write(event);
	}

	private void recordArmorStands(ClientLevel level, LocalPlayer player) {
		AABB area = player.getBoundingBox().inflate(ENTITY_SCAN_RADIUS);
		Set<Integer> seen = new HashSet<>();
		for (ArmorStand stand : level.getEntitiesOfClass(ArmorStand.class, area)) {
			JsonObject description = describeArmorStand(stand);
			if (!description.has("name") && !description.has("equipment")) continue;
			seen.add(stand.getId());
			String signature = description.toString();
			if (!signature.equals(knownStands.put(stand.getId(), signature))) {
				JsonObject event = event("armor_stand");
				event.add("stand", description);
				write(event);
			}
		}
		knownStands.keySet().removeIf(id -> {
			if (seen.contains(id)) return false;
			JsonObject event = event("armor_stand_gone");
			event.addProperty("id", id);
			write(event);
			return true;
		});
	}

	private JsonObject describeArmorStand(ArmorStand stand) {
		JsonObject description = new JsonObject();
		description.addProperty("id", stand.getId());
		if (stand.hasCustomName()) {
			description.addProperty("name", TextUtil.toLegacy(Objects.requireNonNull(stand.getCustomName())));
		}
		addPosition(description, stand.position());
		description.addProperty("invisible", stand.isInvisible());
		description.addProperty("small", stand.isSmall());
		description.addProperty("marker", stand.isMarker());
		JsonObject equipment = new JsonObject();
		for (EquipmentSlot slot : EquipmentSlot.VALUES) {
			JsonObject item = describeItem(stand.getItemBySlot(slot));
			if (item != null) equipment.add(slot.getName(), item);
		}
		if (!equipment.isEmpty()) description.add("equipment", equipment);
		return description;
	}

	private JsonObject describeItem(ItemStack stack) {
		if (stack.isEmpty()) return null;
		JsonObject item = new JsonObject();
		item.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
		item.addProperty("count", stack.getCount());
		item.addProperty("name", TextUtil.toLegacy(stack.getHoverName()));
		CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
		if (customData != null && !customData.isEmpty()) {
			item.addProperty("custom_data", customData.toString());
		}
		var lore = stack.get(DataComponents.LORE);
		if (lore != null && !lore.lines().isEmpty()) {
			JsonArray lines = new JsonArray();
			lore.lines().forEach(line -> lines.add(TextUtil.toLegacy(line)));
			item.add("lore", lines);
		}
		var profile = stack.get(DataComponents.PROFILE);
		if (profile != null && !skipProfiles) {
			item.addProperty("profile", profile.toString());
		}
		return item;
	}

	private void write(JsonObject event) {
		if (slim && slimLog.keep(event) == null) return;
		if (anonymize) {
			updateNames(Minecraft.getInstance());
			// uuids first: a player name can match one part of a uuid, and then the rest is no longer seen as one
			uuids.apply(event);
			names.apply(event);
		}
		writer.write(event);
	}

	private JsonObject event(String type) {
		JsonObject event = new JsonObject();
		event.addProperty("t", System.currentTimeMillis() - startMillis);
		event.addProperty("type", type);
		return event;
	}

	private JsonObject linesEvent(String type, List<String> lines) {
		JsonObject event = event(type);
		JsonArray array = new JsonArray();
		lines.forEach(array::add);
		event.add("lines", array);
		return event;
	}

	private static void addPosition(JsonObject target, Vec3 position) {
		target.addProperty("x", Math.round(position.x * 10) / 10.0);
		target.addProperty("y", Math.round(position.y * 10) / 10.0);
		target.addProperty("z", Math.round(position.z * 10) / 10.0);
	}

	private static String legacyOrEmpty(Component component) {
		return component == null ? "" : TextUtil.toLegacy(component);
	}
}
