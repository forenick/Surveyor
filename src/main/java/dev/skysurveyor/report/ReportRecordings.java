package dev.skysurveyor.report;

import java.io.BufferedReader;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

import dev.skysurveyor.debug.DebugInfo;
import dev.skysurveyor.recorder.RecordingFiles;

public final class ReportRecordings {
	public static final long BUDGET = 8L * 1024 * 1024; // Discord's free upload limit is 10 MB
	static final long AFTER = 15 * 60_000L;

	private ReportRecordings() {
	}

	public record Recording(Path file, long start, long end, long bytes, boolean full) {
		public String name() {
			return file.getFileName().toString();
		}
	}

	public record Pick(List<Recording> in, List<Recording> out) {
		public static final Pick NONE = new Pick(List.of(), List.of());

		public String what() {
			if (in.isEmpty()) return "Zip only";
			return in.stream().anyMatch(Recording::full) ? "Zip only, everything logged" : "Zip only, lines we read";
		}

		public List<String> lines() {
			List<String> lines = new ArrayList<>();
			for (Recording r : in) lines.add("in the zip: " + r.name() + " (" + DebugInfo.size(r.bytes()) + ")" + (r.full() ? ", Developer log" : ""));
			for (Recording r : out) lines.add("left out, zip over " + BUDGET / (1024 * 1024) + " MB: " + r.name());
			if (lines.isEmpty()) lines.add("none");
			return lines;
		}
	}

	public static Pick pick(Path folder, long from, long to, ZoneId zone) throws IOException {
		List<Recording> overlap = overlapping(folder, from, to, zone);
		List<Recording> in = new ArrayList<>();
		List<Recording> out = new ArrayList<>();
		long used = 0;
		for (Recording r : overlap) {
			if (used + r.bytes() <= BUDGET) {
				in.add(r);
				used += r.bytes();
			} else {
				out.add(r);
			}
		}
		return new Pick(List.copyOf(in), List.copyOf(out));
	}

	static List<Recording> overlapping(Path folder, long from, long to, ZoneId zone) throws IOException {
		if (!Files.isDirectory(folder)) return List.of();
		List<Recording> found = new ArrayList<>();
		try (Stream<Path> files = Files.list(folder)) {
			for (Path file : files.filter(f -> Files.isRegularFile(f) && RecordingFiles.isRecording(f)).toList()) {
				Long start = start(file.getFileName().toString(), zone);
				if (start == null) continue;
				long end = Files.getLastModifiedTime(file).toMillis();
				if (start <= to + AFTER && end >= from - 60_000L) found.add(new Recording(file, start, end, Files.size(file), RecordingFiles.isFull(file)));
			}
		}
		found.sort(Comparator.comparingLong(Recording::start).reversed());
		return found;
	}

	static Long start(String name, ZoneId zone) {
		if (name.length() < 19) return null;
		try {
			return LocalDateTime.parse(name.substring(0, 19), RecordingFiles.NAME_TIME).atZone(zone).toInstant().toEpochMilli();
		} catch (DateTimeParseException e) {
			return null;
		}
	}

	static void copy(Recording recording, OutputStream zip, Scrub scrub) throws IOException {
		Writer out = new OutputStreamWriter(new GZIPOutputStream(new KeepOpen(zip), 1 << 16), StandardCharsets.UTF_8);
		try (BufferedReader in = RecordingFiles.open(recording.file())) {
			String line;
			while ((line = in.readLine()) != null) {
				if (line.isBlank() || !line.endsWith("}")) continue;
				out.write(scrub.json(line));
				out.write('\n');
			}
		} finally {
			out.close();
		}
	}

	private static final class KeepOpen extends FilterOutputStream {
		KeepOpen(OutputStream out) {
			super(out);
		}

		@Override
		public void write(byte[] b, int off, int len) throws IOException {
			out.write(b, off, len);
		}

		@Override
		public void close() throws IOException {
			flush();
		}
	}
}
