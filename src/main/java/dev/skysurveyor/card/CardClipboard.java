package dev.skysurveyor.card;

import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

import dev.skysurveyor.util.Guard;

public final class CardClipboard {
	static final long TIMEOUT_SECONDS = 5;

	public enum Os {
		WINDOWS, MAC, LINUX, OTHER
	}

	public enum Kind {
		AWT, STDIN, COMMAND, NONE
	}

	public record Route(Kind kind, List<String> command) {
		static final Route NONE = new Route(Kind.NONE, List.of());
	}

	private CardClipboard() {
	}

	public static Os os(String name) {
		String lower = name == null ? "" : name.toLowerCase(Locale.ROOT);
		if (lower.startsWith("windows")) return Os.WINDOWS;
		if (lower.startsWith("mac")) return Os.MAC;
		if (lower.contains("linux") || lower.contains("bsd")) return Os.LINUX;
		return Os.OTHER;
	}

	public static Route route(Os os, Map<String, String> env, Path png) {
		return switch (os) {
			case WINDOWS -> new Route(Kind.AWT, List.of());
			case MAC -> new Route(Kind.COMMAND, List.of("osascript", "-e",
					"set the clipboard to (read (POSIX file \"" + quoted(png.toAbsolutePath().toString()) + "\") as «class PNGf»)"));
			case LINUX -> {
				if (set(env, "WAYLAND_DISPLAY")) yield new Route(Kind.STDIN, List.of("wl-copy", "--type", "image/png"));
				if (set(env, "DISPLAY")) yield new Route(Kind.STDIN, List.of("xclip", "-selection", "clipboard", "-t", "image/png"));
				yield Route.NONE;
			}
			case OTHER -> Route.NONE;
		};
	}

	private static boolean set(Map<String, String> env, String key) {
		String value = env.get(key);
		return value != null && !value.isBlank();
	}

	private static String quoted(String path) {
		return path.replace("\\", "\\\\").replace("\"", "\\\"");
	}

	public static void allowAwt(String osName) {
		if (os(osName) == Os.WINDOWS) System.setProperty("java.awt.headless", "false");
	}

	public static boolean copy(Path png) {
		Route route = route(os(System.getProperty("os.name")), System.getenv(), png);
		return Guard.get("card clipboard", () -> switch (route.kind()) {
			case AWT -> awt(png);
			case STDIN, COMMAND -> run(route, png);
			case NONE -> false;
		}, () -> false);
	}

	private static boolean awt(Path png) {
		if (GraphicsEnvironment.isHeadless()) return false;
		try {
			BufferedImage image = ImageIO.read(new ByteArrayInputStream(Files.readAllBytes(png)));
			if (image == null) return false;
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new ImageSelection(image), null);
			return true;
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	static boolean run(Route route, Path png) {
		// wl-copy and xclip leave a child running that serves the clipboard. with a pipe we would wait for it
		// the png goes in as a file, writing it ourselves could block past the timeout
		ProcessBuilder builder = new ProcessBuilder(route.command()).redirectOutput(ProcessBuilder.Redirect.DISCARD)
				.redirectError(ProcessBuilder.Redirect.DISCARD);
		if (route.kind() == Kind.STDIN) builder.redirectInput(png.toFile());
		Process process;
		try {
			process = builder.start();
		} catch (IOException e) {
			return false;
		}
		try {
			if (route.kind() != Kind.STDIN) process.getOutputStream().close();
			if (process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) return process.exitValue() == 0;
			process.destroyForcibly().waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS);
			return false;
		} catch (IOException e) {
			process.destroyForcibly();
			return false;
		} catch (InterruptedException e) {
			process.destroyForcibly();
			Thread.currentThread().interrupt();
			return false;
		}
	}

	private record ImageSelection(Image image) implements Transferable {
		@Override
		public DataFlavor[] getTransferDataFlavors() {
			return new DataFlavor[] {DataFlavor.imageFlavor};
		}

		@Override
		public boolean isDataFlavorSupported(DataFlavor flavor) {
			return DataFlavor.imageFlavor.equals(flavor);
		}

		@Override
		public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
			if (!isDataFlavorSupported(flavor)) throw new UnsupportedFlavorException(flavor);
			return image;
		}
	}
}
