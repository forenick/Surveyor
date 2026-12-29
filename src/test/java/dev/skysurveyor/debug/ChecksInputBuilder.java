package dev.skysurveyor.debug;

import java.util.List;

final class ChecksInputBuilder {
	private long sinceStart = 30 * 60_000L;
	private boolean skyblockSeen = true;
	private boolean areaSeen = true;
	private int shaftsEntered = 4;
	private int shaftsWithCorpses = 4;
	private int blocksBroken = 600;
	private long sinceFirstBlock = 20 * 60_000L;
	private int sacksMessages = 40;
	private int unmatched = 2;
	private int overrides;
	private long bazaarAge = 34_000L;
	private long binsAge = 750_000L;
	private String lastPriceFailure;
	private int unpriced;
	private int skippedLines;
	private int unwrittenLines;
	private List<String> unreadFiles = List.of();
	private long errors;
	private int errorKinds;
	private boolean autoRecord = true;
	private boolean fullLog;
	private String calculatorMissing;
	private boolean calculatorBuilt = true;
	private String calculatorLeftOut;

	static ChecksInputBuilder fine() {
		return new ChecksInputBuilder();
	}

	static ChecksInputBuilder justStarted() {
		return fine().sinceStart(5_000L).seen(false, false).shafts(0, 0).blocks(0, 0).sacksMessages(0).text(0, 0).priceAges(-1, -1)
				.calculatorBuilt(false);
	}

	Checks.Input build() {
		return new Checks.Input(sinceStart, skyblockSeen, areaSeen, shaftsEntered, shaftsWithCorpses, blocksBroken, sinceFirstBlock, sacksMessages,
				unmatched, overrides, bazaarAge, binsAge, lastPriceFailure, unpriced, skippedLines, unwrittenLines, unreadFiles, null, errors, errorKinds, autoRecord, fullLog,
				calculatorMissing, calculatorBuilt, calculatorLeftOut);
	}

	ChecksInputBuilder sinceStart(long value) {
		sinceStart = value;
		return this;
	}

	ChecksInputBuilder seen(boolean skyblock, boolean area) {
		skyblockSeen = skyblock;
		areaSeen = area;
		return this;
	}

	ChecksInputBuilder shafts(int entered, int withCorpses) {
		shaftsEntered = entered;
		shaftsWithCorpses = withCorpses;
		return this;
	}

	ChecksInputBuilder blocks(int broken, long sinceFirst) {
		blocksBroken = broken;
		sinceFirstBlock = sinceFirst;
		return this;
	}

	ChecksInputBuilder sacksMessages(int value) {
		sacksMessages = value;
		return this;
	}

	ChecksInputBuilder text(int unmatched, int overrides) {
		this.unmatched = unmatched;
		this.overrides = overrides;
		return this;
	}

	ChecksInputBuilder priceAges(long bazaar, long bins) {
		bazaarAge = bazaar;
		binsAge = bins;
		return this;
	}

	ChecksInputBuilder priceFailure(String value) {
		lastPriceFailure = value;
		return this;
	}

	ChecksInputBuilder unpriced(int value) {
		unpriced = value;
		return this;
	}

	ChecksInputBuilder files(int unwritten, String... unread) {
		unwrittenLines = unwritten;
		unreadFiles = List.of(unread);
		return this;
	}

	ChecksInputBuilder skippedLines(int value) {
		skippedLines = value;
		return this;
	}

	ChecksInputBuilder errors(long count, int kinds) {
		errors = count;
		errorKinds = kinds;
		return this;
	}

	ChecksInputBuilder logs(boolean auto, boolean full) {
		autoRecord = auto;
		fullLog = full;
		return this;
	}

	ChecksInputBuilder calculatorMissing(String value) {
		calculatorMissing = value;
		return this;
	}

	ChecksInputBuilder calculatorBuilt(boolean value) {
		calculatorBuilt = value;
		return this;
	}

	ChecksInputBuilder calculatorLeftOut(String value) {
		calculatorLeftOut = value;
		return this;
	}
}
