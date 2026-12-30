package dev.skysurveyor.performance;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.skysurveyor.detection.TextPatterns;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartyTest {
	private final Party party = new Party(TextPatterns.defaults());

	@Test
	void joiningAndLeaving() {
		party.onChat("§b[MVP§f+§b] Steve_1 §ejoined the party.");
		party.onChat("§aSteve_2 §ejoined the party.");
		assertTrue(party.has("steve_1"));
		party.onChat("§b[MVP§f+§b] Steve_1 §ehas left the party.");
		assertFalse(party.has("Steve_1"));
		assertTrue(party.has("Steve_2"));
		party.onChat("§eYou left the party.");
		assertFalse(party.has("Steve_2"));
	}

	@Test
	void theListNamesEveryone() {
		party.onChat("§eParty Leader: §6[MVP§6++§6] Steve_1 §a●");
		party.onChat("§eParty Moderators: §b[MVP§3+§b] Steve_2§a ● ");
		party.onChat("§eParty Members: §6[MVP§2++§6] Steve_3§a ● §7Steve_4§c ● ");
		for (String name : List.of("Steve_1", "Steve_2", "Steve_3", "Steve_4")) assertTrue(party.has(name), name);
	}

	@Test
	void aListIsKnownOnceItIsComplete() {
		party.onTab(List.of("§9§lParty: §r§7No party"));
		party.onChat("§6Party Members (3)");
		party.onChat("§eParty Leader: §6[MVP§6++§6] Steve_1 §a●");
		assertFalse(party.isKnown(), "the members come in the next message");
		party.onChat("§eParty Members: §6[MVP§2++§6] Steve_3§a ● §7Steve_4§c ● ");
		party.onChat("§9§m-----------------------------------------------------");
		assertTrue(party.isKnown() && party.has("Steve_4"));
	}

	@Test
	void joiningSomeonesParty() {
		party.onChat("§9§m-----------------------------§9\n§eYou have joined §b[MVP§f+§b] Steve_1's §eparty!\n§9§m-----------------------------");
		assertTrue(party.has("Steve_1"));
		party.onChat("§eYou'll be partying with: §b[MVP] Steve_2§e, §7Steve_3");
		assertTrue(party.has("Steve_2") && party.has("Steve_3"));
	}

	@Test
	void onlyAClearTextEmptiesIt() {
		party.onChat("§b[MVP§f+§b] Steve_1 §ejoined the party.");
		party.onTab(List.of("§9§lParty: §r§7Loading..."));
		party.onChat("§eThe party leader, §a[VIP] Steve_2 §ehas disconnected, they have §c5 §eminutes to rejoin before the party is disbanded.");
		assertTrue(party.has("Steve_1"));
		party.onChat("§cThe party was disbanded because all invites expired and the party was empty.");
		assertFalse(party.has("Steve_1"));
	}

	@Test
	void aTabListThatIsBehindKeepsWhoJustJoined() {
		party.onTab(List.of("§9§lParty: §r§7No party"));
		party.onChat("§b[MVP§f+§b] Steve_1 §ejoined the party.");
		party.onTab(List.of("§9§lParty: §r§7No party"));
		assertTrue(party.has("Steve_1"));
		party.onTab(List.of("§9§lParty: §r§7Loading..."));
		party.onTab(List.of("§9§lParty: §r§7No party"));
		assertTrue(party.has("Steve_1"));
	}

	@Test
	void aPartyFinderPartyIsUnknownWhateverTheTabListStillSays() {
		party.onTab(List.of("§9§lParty: §r§7No party"));
		party.onChat("§dParty Finder §f> §bSteve_1 §ejoined the dungeon group!");
		party.onTab(List.of("§9§lParty: §r§7No party"));
		assertFalse(party.isKnown());
		party.onChat("§eYou left the party.");
		assertTrue(party.isKnown());
		party.onTab(List.of("§9§lParty: §r§f(2)"));
		assertFalse(party.isKnown());
	}

	@Test
	void anInviteIsNoMember() {
		party.onChat("§b[MVP§a+§b] Steve_1 §einvited §b[MVP§6+§b] Steve_2 §eto the party! They have §c60 §eseconds to accept.");
		assertFalse(party.has("Steve_2"));
	}

	@Test
	void notKnownUntilTheGameSaysWhoIsInIt() {
		assertFalse(party.isKnown());
		party.onChat("§b[MVP§f+§b] Steve_1 §ejoined the party.");
		assertFalse(party.isKnown(), "there can be more");
		party.onChat("§eParty Leader: §6[MVP§6++§6] Steve_1 §a●");
		assertTrue(party.isKnown());
	}

	@Test
	void withoutAPartyItIsKnown() {
		party.onChat("§cYou are not currently in a party.");
		assertTrue(party.isKnown());
		party.onChat("§aSteve_2 §ejoined the party.");
		assertTrue(party.isKnown() && party.has("Steve_2"));
	}

	@Test
	void anotherPartyOrTimeOfflineIsUnknownAgain() {
		party.onTab(List.of("§9§lParty: §r§7No party"));
		party.onChat("§eYou have joined §b[MVP§f+§b] Steve_1's §eparty!");
		assertFalse(party.isKnown());
		party.onChat("§cYou are not in a party right now.");
		assertTrue(party.isKnown());
		party.onOffline();
		assertFalse(party.isKnown());
	}
}
