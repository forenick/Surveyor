package dev.skysurveyor.coleweight;

// you on the leaderboard: the weight it has for you plus what you mined since. next = null at place 1
public record Standing(String name, double weight, int place, WeightBoard.Row next, Double pace) {
	static Standing of(WeightBoard board, WeightBoard.Row own, double gained, Double pace) {
		double weight = own.weight() + gained;
		return new Standing(own.name(), weight, board.place(own.name(), weight), board.next(own.name(), weight), pace);
	}

	public Double toNext() {
		return next == null ? null : next.weight() - weight;
	}

	public Long millisTo(double target) {
		return pace == null || pace <= 0 || target < weight ? null : Math.round((target - weight) / pace * 3_600_000);
	}

	public Long nextMillis() {
		return next == null ? null : millisTo(next.weight());
	}
}
