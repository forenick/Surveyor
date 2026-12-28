package dev.skysurveyor.badges;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import net.minecraft.ChatFormatting;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.ObjectContents;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

import dev.skysurveyor.settings.BadgeSettings.Placement;
import dev.skysurveyor.util.TextUtil;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class LiveBadgesTest {
	private final LiveBadges badges = new LiveBadges(() -> Placement.AFTER);
	private final LiveBadges front = new LiveBadges();
	private final LiveBadges beforeName = new LiveBadges(() -> Placement.BEFORE_NAME);

	private static MutableComponent prinsesLine(String name) {
		Style card = Style.EMPTY.withHoverEvent(new HoverEvent.ShowText(Component.literal("SkyBlock Level"))).withClickEvent(new ClickEvent.RunCommand("/socialoptions " + name));
		return Component.empty()
				.append(Component.literal("[").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal("338").withStyle(ChatFormatting.LIGHT_PURPLE))
				.append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY))
				.append(Component.literal("α ").withStyle(ChatFormatting.GRAY))
				.append(Component.literal("[MVP").setStyle(card.withColor(ChatFormatting.AQUA)))
				.append(Component.literal("+").setStyle(card.withColor(ChatFormatting.GREEN)))
				.append(Component.literal("] " + name).setStyle(card.withColor(ChatFormatting.AQUA)))
				.append(Component.literal(": fiesta flask").withStyle(ChatFormatting.WHITE));
	}

	private static List<Component> parts(Component component) {
		List<Component> out = new ArrayList<>(List.of(component));
		for (Component sibling : component.getSiblings()) out.addAll(parts(sibling));
		return out;
	}

	private static Plates platesFor(String plated) {
		return new Plates() {
			@Override
			public Object version() {
				return plated;
			}

			@Override
			public Around behind(String name, Component drawn, Style style, boolean chat) {
				return name.equals(plated) ? new Around(Component.literal("<" + drawn.getString() + ">"), Component.literal("|")) : null;
			}
		};
	}

	@Test
	void aPlateGoesBehindLevelRankNameAndBadge() {
		for (LiveBadges at : List.of(badges, front, beforeName)) at.plates(platesFor("Prinses"));
		Component line = prinsesLine("Prinses");
		assertEquals("<[338] α [MVP+] Prinses [ ]>[338] α [MVP+] Prinses [ ]|: fiesta flask", badges.decorate(line).getString());
		assertEquals("<[338] α [MVP+] Prinses[ ] >[ ] [338] α [MVP+] Prinses|: fiesta flask", front.decorate(line).getString());
		assertEquals("<[338] α [MVP+] Prinses[ ] >[338] α [MVP+] [ ] Prinses|: fiesta flask", beforeName.decorate(line).getString());
	}

	@Test
	void aPlateWithoutABadge() {
		front.plates(platesFor("Someone"));
		assertEquals("<[338] α [MVP+] Someone>[338] α [MVP+] Someone|: fiesta flask", front.decorate(prinsesLine("Someone")).getString());
		Component other = prinsesLine("Nobody");
		assertSame(other, front.decorate(other));
		assertEquals("<§8[§3266§8] §b§lSomeone>§8[§3266§8] §b§lSomeone|", front.decorateTab(Component.literal("§8[§3266§8] §b§lSomeone")).getString());
	}

	@Test
	void aPlateLeavesTheChannelAndTheMessageAlone() {
		badges.plates(platesFor("Prinses"));
		front.plates(platesFor("Prinses"));
		assertEquals("Guild > <[MVP+] Prinses [Officer] [ ]>[MVP+] Prinses [ ] [Officer]|: 7 lapis",
				badges.decorate(Component.literal("Guild > [MVP+] Prinses [Officer]: 7 lapis")).getString());
		assertEquals("[ ] From <[MVP+] Prinses>[MVP+] Prinses|: hi", front.decorate(Component.literal("From [MVP+] Prinses: hi")).getString());
	}

	@Test
	void aPlateThatIsTakenOffIsGoneFromTheTabList() {
		Component line = Component.literal("§8[§3266§8] §bSomeone");
		front.plates(platesFor("Someone"));
		front.decorateTab(line);
		front.plates(platesFor("Nobody"));
		assertSame(line, front.decorateTab(line));
	}

	@Test
	void badgeInGreyBracketsAfterTheNameAndStylesStay() {
		Component line = prinsesLine("Prinses");
		Component out = badges.decorate(line);
		assertEquals("[338] α [MVP+] Prinses [ ]: fiesta flask", out.getString());
		assertEquals(TextUtil.toLegacy(line).replace("Prinses§f:", "Prinses§r §8[§f\uFFFC§f §8]§f:"), TextUtil.toLegacy(out));
		assertEquals(TextUtil.hoverTexts(line).getFirst(), TextUtil.hoverTexts(out).getFirst());
		List<Component> flat = parts(out);
		Component badge = flat.stream().filter(c -> c.getContents() instanceof ObjectContents).findFirst().orElseThrow();
		Component open = flat.get(flat.indexOf(badge) - 1);
		assertEquals("[", ((PlainTextContents) open.getContents()).text());
		assertEquals(0x555555, open.getStyle().getColor().getValue());
		assertEquals(badge.getStyle().getHoverEvent(), open.getStyle().getHoverEvent());
		Component gap = flat.get(flat.indexOf(badge) + 1);
		assertEquals("skysurveyor:gap", gap.getStyle().getFont().toString().replaceAll(".*\\[id=(.*)\\]", "$1"));
		AtlasSprite sprite = assertInstanceOf(AtlasSprite.class, ((ObjectContents) badge.getContents()).contents());
		assertEquals("minecraft:items", sprite.atlas().toString());
		assertEquals("minecraft:item/spyglass", sprite.sprite().toString());
		assertEquals(0xFFFFFF, badge.getStyle().getColor().getValue());
		HoverEvent.ShowText hover = assertInstanceOf(HoverEvent.ShowText.class, badge.getStyle().getHoverEvent());
		assertEquals("§cSurveyor Developer\n§7Makes the Surveyor mod.\n\n§8Badge from Surveyor\n\n§c§lSPECIAL BADGE", hover.value().getString());
		assertEquals(null, badge.getStyle().getClickEvent());
	}

	@Test
	void legacyStringLineKeepsItsColourAfterTheBadge() {
		Component out = badges.decorate(Component.literal("§8[§d338§8] §7α §b[MVP§a+§b] Prinses§f: fiesta flask"));
		List<String> pieces = new ArrayList<>();
		out.visit((style, text) -> {
			pieces.add(text);
			return Optional.empty();
		}, Style.EMPTY);
		assertEquals(List.of("§8[§d338§8] §7α §b[MVP§a+§b] Prinses", " ", "[", "￼", " ", "]", "§b§f: fiesta flask"), pieces);
	}

	@Test
	void othersAndGameTextComeBackUntouched() {
		Component other = prinsesLine("TunnelRat42");
		assertSame(other, badges.decorate(other));
		Component game = Component.literal("WOW! You found a Glacite Mineshaft portal!");
		assertSame(game, badges.decorate(game));
		Component translated = Component.translatable("chat.type.text", "Prinses", "hi");
		assertSame(translated, badges.decorate(translated));
	}

	@Test
	void tabNameGetsTheBadgeAfterHypixelsSymbol() {
		Component line = Component.empty().withStyle(ChatFormatting.AQUA)
				.append(Component.literal("§8[§d338§8] §b"))
				.append(Component.literal("Prinses"))
				.append(Component.literal(" §7α"));
		Component out = badges.decorateTab(line);
		assertEquals("§8[§d338§8] §bPrinses §7α [ ]", out.getString());
		assertEquals(TextUtil.toLegacy(line) + "§r §8[§f\uFFFC§f §8]", TextUtil.toLegacy(out));
		Component plain = Component.literal("§8[§d338§8] §bPrinses §6§l⸕");
		assertEquals("§8[§d338§8] §bPrinses §6§l⸕ [ ]", badges.decorateTab(plain).getString());
		Component other = Component.literal("§8[§5393§8] §bTunnelRat42 §b§lᛝ§7♲");
		assertSame(other, badges.decorateTab(other));
	}

	@Test
	void nametagByUuidAndLearnsTheName() {
		UUID prinses = UUID.fromString("a50427ae-48e9-4dfa-b44e-f2814d58eda0");
		Component tag = Component.empty().withStyle(ChatFormatting.AQUA).append(Component.literal("[MVP§a+§b] ")).append(Component.literal("Koningin"));
		Component out = badges.decorateNametag(tag, prinses, "Koningin");
		assertEquals("[MVP§a+§b] Koningin [ ]", out.getString());
		assertEquals("[338] α [MVP+] Koningin [ ]: fiesta flask", badges.decorate(prinsesLine("Koningin")).getString());
		Component old = prinsesLine("Prinses");
		assertSame(old, badges.decorate(old));
		assertSame(tag, badges.decorateNametag(tag, UUID.randomUUID(), "Koningin"));
		assertEquals("??? [ ]", badges.decorateNametag(Component.literal("???"), prinses, "Koningin").getString());
		assertNull(badges.decorateNametag(null, prinses, "Koningin"));
	}

	@Test
	void loreLinesCopied() {
		Component seller = Component.literal("§7Seller: §b[MVP§a+§b] Prinses");
		Component other = Component.literal("§7Seller: §a[VIP] TunnelRat42");
		Component name = Component.literal("§6Divan's Drill");
		List<Component> in = List.of(name, seller, other);
		List<Component> lines = badges.decorateLore(in);
		assertSame(seller, in.get(1), "game's list untouched");
		assertSame(name, lines.get(0));
		assertEquals("§7Seller: §b[MVP§a+§b] Prinses [ ]", lines.get(1).getString());
		assertSame(other, lines.get(2));
		List<Component> none = List.of(name, other);
		assertSame(none, badges.decorateLore(none));
	}

	@Test
	void sameLineTwiceIsTheSameObject() {
		Placement[] place = {Placement.AFTER};
		LiveBadges memo = new LiveBadges(() -> place[0]);
		Component tab = Component.literal("§8[§d338§8] §bPrinses §7α");
		Component first = memo.decorateTab(tab);
		assertSame(first, memo.decorateTab(Component.literal("§8[§d338§8] §bPrinses §7α")));
		Component npc = Component.literal("Goblin ");
		assertSame(npc, memo.decorateTab(npc));
		Component npcAgain = Component.literal("Goblin ");
		assertSame(npcAgain, memo.decorateTab(npcAgain), "callers own object when unchanged");
		place[0] = Placement.FRONT;
		assertEquals("[ ] §8[§d338§8] §bPrinses §7α", memo.decorateTab(tab).getString());
	}

	@Test
	void twoRolesShareOneBracketPair() {
		BadgeList.Holder gus = new BadgeList.Holder(UUID.randomUUID(), "Glacite_Gus", List.of(Role.CONTRIBUTOR, Role.RESPECTED_MINER), null);
		Component out = LiveBadges.badges(gus);
		assertEquals("[  ]", out.getString());
		assertEquals(2, parts(out).stream().filter(c -> c.getContents() instanceof ObjectContents).count());
	}

	@Test
	void frontByDefault() {
		assertEquals("[ ] [338] α [MVP+] Prinses: fiesta flask", front.decorate(prinsesLine("Prinses")).getString());
		assertEquals("[ ] §8[§d338§8] §7α §b[MVP§a+§b] Prinses§f: fiesta flask",
				front.decorate(Component.literal("§8[§d338§8] §7α §b[MVP§a+§b] Prinses§f: fiesta flask")).getString());
		assertEquals("[ ] §2Guild > §b[MVP§a+§b] Prinses §3[Officer]§f: hi",
				front.decorate(Component.literal("§2Guild > §b[MVP§a+§b] Prinses §3[Officer]§f: hi")).getString());
		assertEquals("[ ] §8[§d338§8] §bPrinses §7α", front.decorateTab(Component.literal("§8[§d338§8] §bPrinses §7α")).getString());
		List<Component> lines = front.decorateLore(List.of(Component.literal("§7Seller: §b[MVP§a+§b] Prinses"),
				Component.literal("§r §bPrinses§f: §eArcher§b (§e37§b)")));
		assertEquals("§7Seller: [ ] §7§b[MVP§a+§b] Prinses", lines.get(0).getString());
		assertEquals("§r [ ] §bPrinses§f: §eArcher§b (§e37§b)", lines.get(1).getString());
		UUID prinses = UUID.fromString("a50427ae-48e9-4dfa-b44e-f2814d58eda0");
		Component tag = Component.empty().withStyle(ChatFormatting.AQUA).append(Component.literal("[MVP§a+§b] ")).append(Component.literal("Prinses"));
		assertEquals("[ ] [MVP§a+§b] Prinses", front.decorateNametag(tag, prinses, "Prinses").getString());
	}

	@Test
	void beforeTheName() {
		Component out = beforeName.decorate(prinsesLine("Prinses"));
		assertEquals("[338] α [MVP+] [ ] Prinses: fiesta flask", out.getString());
		assertEquals(TextUtil.hoverTexts(prinsesLine("Prinses")).getFirst(), TextUtil.hoverTexts(out).getFirst());
		assertEquals("§8[§d338§8] [ ] §8§bPrinses §7α", beforeName.decorateTab(Component.literal("§8[§d338§8] §bPrinses §7α")).getString());
		List<Component> lines = beforeName.decorateLore(List.of(Component.literal("§7Seller: §b[MVP§a+§b] Prinses")));
		assertEquals("§7Seller: §b[MVP§a+§b] [ ] §bPrinses", lines.get(0).getString());
		UUID prinses = UUID.fromString("a50427ae-48e9-4dfa-b44e-f2814d58eda0");
		Component tag = Component.empty().withStyle(ChatFormatting.AQUA).append(Component.literal("[MVP§a+§b] ")).append(Component.literal("Prinses"));
		assertEquals("[MVP§a+§b] [ ] Prinses", beforeName.decorateNametag(tag, prinses, "Prinses").getString());
		assertEquals("[ ] ???", beforeName.decorateNametag(Component.literal("???"), prinses, "Prinses").getString());
	}

	@Test
	void islandMembersOnlyUnderTheIslandHeader() {
		Component header = Component.literal("§r           §b§lIsland");
		assertSame(header, badges.decorateTab(header));
		assertEquals("§aPrinses [ ]", badges.decorateTab(Component.literal("§aPrinses")).getString());
		Component offline = Component.literal("§bMole22 §7(Offline 12d§7)");
		assertSame(offline, badges.decorateTab(offline));
		assertEquals("§bPrinses §7(Offline 35d+§7) [ ]", badges.decorateTab(Component.literal("§bPrinses §7(Offline 35d+§7)")).getString());
		badges.decorateTab(Component.literal(""));
		Component raw = Component.literal("§0Prinses");
		assertSame(raw, badges.decorateTab(raw));
		Component fresh = Component.literal("§rPrinses");
		assertSame(fresh, badges.decorateTab(fresh));
		front.decorateTab(header);
		assertEquals("[ ] §aPrinses", front.decorateTab(Component.literal("§aPrinses")).getString());
	}

	@Test
	void emblemThatIsntText() {
		Component emblem = Component.object(new AtlasSprite(AtlasIds.ITEMS, Identifier.parse("minecraft:item/red_banner")), Component.literal("\uE102"))
				.withStyle(ChatFormatting.RED);
		Component line = Component.empty().append(Component.literal("§8[§d342§8] ")).append(emblem)
				.append(Component.literal(" §6[MVP§5++§6] Prinses§f: now you see?"));
		Component out = badges.decorate(line);
		assertEquals(2, parts(out).stream().filter(c -> c.getContents() instanceof ObjectContents).count());
		assertSame(emblem.getContents(), parts(out).stream().filter(c -> c.getContents() instanceof ObjectContents).findFirst().orElseThrow().getContents());
		assertEquals("[342] \uFFFC [MVP++] Prinses [\uFFFC ]: now you see?", TextUtil.toLegacy(out).replaceAll("§.", ""));
		assertEquals(2, parts(front.decorate(line)).stream().filter(c -> c.getContents() instanceof ObjectContents).count());
	}

	@Test
	void membersAfterALevelledOneAndGuests() {
		badges.decorateTab(Component.literal("§r           §b§lIsland"));
		assertEquals("§8[§5394§8] §bMole22 §f", badges.decorateTab(Component.literal("§8[§5394§8] §bMole22 §f")).getString());
		assertEquals("§bPrinses [ ]", badges.decorateTab(Component.literal("§bPrinses")).getString());
		badges.decorateTab(Component.literal(""));
		badges.decorateTab(Component.literal("§r          §5§lGuests §f(1)"));
		assertEquals("§8[§d342§8] §6Prinses §a[✌] [ ]", badges.decorateTab(Component.literal("§8[§d342§8] §6Prinses §a[✌]")).getString());
		Component raw = Component.literal("§0Prinses");
		assertSame(raw, badges.decorateTab(raw));
	}

	@Test
	void friendsListLineByLine() {
		String list = "§9§m-----------------------------------------------------§9\n§9                           §6Friends (Page 1 of 4) §e§l>>§9\n"
				+ "§9§bMole22 §eis currently Busy§9\n§9§aPrinses §eis in SkyBlock - Garden§9\n§9§bTunnelRat42 §cis currently offline§9\n"
				+ "§9§aprinses §cis currently offline§9\n§9§m-----------------------------------------------------";
		Component out = badges.decorate(Component.literal(list));
		assertEquals(list.replace("§aPrinses ", "§aPrinses [ ]§a ").replace("§aprinses ", "§aprinses [ ]§a "), out.getString());
		assertEquals(2, parts(out).stream().filter(c -> c.getContents() instanceof ObjectContents).count());
		assertEquals(list.replace("§9§aPrinses", "[ ] §9§9§aPrinses").replace("§9§aprinses", "[ ] §9§9§aprinses"),
				front.decorate(Component.literal(list)).getString());
	}

	private String chat(LiveBadges placed, String line) {
		return placed.decorate(Component.literal(line)).getString();
	}

	@Test
	void guildListHasManyNamesOnALine() {
		String line = "§b[MVP§0+§b] TunnelRat42§c ●  §b[MVP§c+§b] Prinses§c ●  §a[VIP] Mole22§a ●  §bmovlder§a ●  ";
		assertEquals("§b[MVP§0+§b] TunnelRat42§c ●  [ ] §c§b[MVP§c+§b] Prinses§c ●  §a[VIP] Mole22§a ●  [ ] §a§bmovlder§a ●  ", chat(front, line));
		assertEquals("[MVP+] TunnelRat42 ●  [MVP+] Prinses [ ] ●  [VIP] Mole22 ●  movlder [ ] ●  ", chat(badges, line).replaceAll("§.", ""));
		Component others = Component.literal("§b[MVP§0+§b] TunnelRat42§c ●  §a[VIP] Mole22§a ●  ");
		assertSame(others, front.decorate(others));
	}

	@Test
	void linesFromTheGameThatNameSomeone() {
		assertEquals("Party Members: [MVP+] Prinses [ ] ● [VIP] Mole22 ●", chat(badges, "Party Members: [MVP+] Prinses ● [VIP] Mole22 ●"));
		assertEquals("[MVP+] Prinses [ ] joined the party.", chat(badges, "[MVP+] Prinses joined the party."));
		assertEquals("Guild > Prinses [ ] joined.", chat(badges, "Guild > Prinses joined."));
		assertEquals(" ☠ Prinses [ ] was killed by Ghost.", chat(badges, " ☠ Prinses was killed by Ghost."));
		assertEquals("[MVP+] Prinses [ ]: hi movlder", chat(badges, "[MVP+] Prinses: hi movlder"));
	}

	@Test
	void aNameSomeoneTypedGetsNoBadge() {
		for (String line : List.of("[MVP+] TunnelRat42: hi Prinses", "[338] α [MVP+] TunnelRat42: hi Prinses", "Guild > [VIP] TunnelRat42 [Officer]: hi Prinses",
				"From [VIP] TunnelRat42: Prinses", "TunnelRat42: a: Prinses", "xPrinses joined.", "Prinses_2 joined.")) {
			Component said = Component.literal(line);
			assertSame(said, badges.decorate(said), line);
		}
	}
}
