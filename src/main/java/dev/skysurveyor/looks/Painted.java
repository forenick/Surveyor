package dev.skysurveyor.looks;

import java.util.ArrayList;
import java.util.List;

// what was painted last, so a frame that would look the same paints nothing
final class Painted {
	private String key;
	private List<El> els = List.of();
	private final List<Buf> bufs = new ArrayList<>();

	boolean update(List<El> fresh, XmasPaint.Opts opts) {
		StringBuilder k = new StringBuilder().append(opts);
		for (El e : fresh) {
			k.append('|').append(e.id).append(e.x).append(',').append(e.y).append(',').append(e.w).append(',').append(e.h).append(',')
					.append(e.bw).append(',').append(e.bh).append(',').append(e.header);
		}
		if (k.toString().equals(key)) return false;
		key = k.toString();
		XmasPaint.plan(fresh);
		bufs.clear();
		for (El e : fresh) bufs.add(XmasPaint.paint(e, opts));
		els = fresh;
		return true;
	}

	List<El> els() {
		return els;
	}

	Buf buf(int i) {
		return bufs.get(i);
	}
}
