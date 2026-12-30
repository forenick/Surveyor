package dev.skysurveyor.coleweight;

// you on the leaderboard: its weight for you plus what you mined since. next and goal are null at the top
public record Standing(String name, double listed, long since, double weight, int place, WeightBoard.Row next, WeightBoard.Row goal, Double pace) {
	static Standing of(WeightBoard board, WeightBoard.Row own, double gained, Double pace) {
		double weight = own.weight() + gained;
		int place = board.place(own.name(), weight);
		return new Standing(own.name(), own.weight(), own.since(), weight, place, board.next(own.name(), weight), board.goal(place), pace);
	}

	public Double to(WeightBoard.Row row) {
		return row == null ? null : row.weight() - weight;
	}

	public Long millisTo(WeightBoard.Row row) {
		return row == null || pace == null || pace <= 0 || row.weight() < weight ? null : Math.round((row.weight() - weight) / pace * 3_600_000);
	}
}
