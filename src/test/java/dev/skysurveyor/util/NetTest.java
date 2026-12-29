package dev.skysurveyor.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import dev.skysurveyor.util.LocalNet.Answer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NetTest {
	private static final int MAX = 1000;
	private static final URI OWN = URI.create("https://api.surveyormod.com/v1/me");
	private static final URI LIST = URI.create("https://api.hypixel.net/list");

	private static String text(LocalNet local, URI uri) throws IOException, InterruptedException {
		return new String(local.net.get(uri, MAX), StandardCharsets.UTF_8);
	}

	private static byte[] gzip(String text) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
			zip.write(text.getBytes(StandardCharsets.UTF_8));
		}
		return out.toByteArray();
	}

	@Test
	void onlyTheseHosts() {
		assertEquals(Set.of("api.hypixel.net", "api.eliteskyblock.com", "hysky.de", "raw.githubusercontent.com", "api.surveyormod.com"), Net.HOSTS);
	}

	@ParameterizedTest
	@ValueSource(strings = {"https://example.com", "http://127.0.0.1.example.com:80", "http://127.0.0.1:80@example.com", "http://127.0.0.1", "http://localhost:8787", "http://127.0.0.1:8787/x"})
	void onlyThisPcCanStandInForOurServer(String address) {
		assertNull(Net.local(address));
	}

	@Test
	void aServerOnThisPc() {
		assertEquals("http://127.0.0.1:8787", Net.local("http://127.0.0.1:8787"));
		assertFalse(Net.isLocal());
		assertEquals(OWN, Net.own("me"));
	}

	@Test
	void onlyOurServerIsSentAnything() throws Exception {
		try (LocalNet local = new LocalNet(uri -> Answer.ok("{}"))) {
			assertThrows(IOException.class, () -> local.net.toOwnServer("PUT", LIST, "{}", "token", MAX));
			assertThrows(IOException.class, () -> local.net.toOwnServer("PUT", URI.create("http://api.surveyormod.com/v1/me"), "{}", "token", MAX));
			assertEquals(List.of(), local.asked);
			local.net.toOwnServer("PUT", OWN, "{\"a\":1}", "token", MAX);
			assertEquals(List.of("PUT Bearer token {\"a\":1}"), local.sent);
		}
	}

	@Test
	void theTokenDoesntFollowARedirect() throws Exception {
		try (LocalNet local = new LocalNet(uri -> Answer.redirect("https://hysky.de/here"))) {
			assertThrows(Net.BadStatus.class, () -> local.net.toOwnServer("DELETE", OWN, null, "token", MAX));
			assertEquals(List.of(OWN.toString()), local.asked);
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"https://example.com/", "http://api.hypixel.net/", "https://api.hypixel.net.example.com/", "https://x.hysky.de/",
			"https://api.hypixel.net:8443/", "https://api.hypixel.net@example.com/", "https://me@api.hypixel.net/", "file:///etc/hosts", "/list"})
	void anyOtherAddressIsNeverAsked(String address) throws IOException {
		try (LocalNet local = new LocalNet(uri -> Answer.ok("no"))) {
			assertThrows(IOException.class, () -> local.net.get(URI.create(address), MAX));
			assertEquals(List.of(), local.asked);
		}
	}

	@Test
	void asksWithItsName() throws Exception {
		try (LocalNet local = new LocalNet(uri -> Answer.ok("hi"))) {
			assertEquals("hi", text(local, LIST));
			assertEquals(List.of("GET Surveyor/1.2.3 (+https://github.com/forenick/Surveyor)"), local.seen);
		}
	}

	@Test
	void redirectToAListedHostIsFollowed() throws Exception {
		try (LocalNet local = new LocalNet(uri -> switch (uri.getPath()) {
			case "/list" -> Answer.redirect("/moved");
			case "/moved" -> Answer.redirect("https://hysky.de/here");
			default -> Answer.ok("found");
		})) {
			assertEquals("found", text(local, LIST));
			assertEquals(List.of("https://api.hypixel.net/list", "https://api.hypixel.net/moved", "https://hysky.de/here"), local.asked);
		}
	}

	@ParameterizedTest
	@ValueSource(strings = {"https://example.com/", "//example.com/", "http://api.hypixel.net/list", "https://a b"})
	void redirectElsewhereFails(String location) throws Exception {
		try (LocalNet local = new LocalNet(uri -> Answer.redirect(location))) {
			assertThrows(IOException.class, () -> local.net.get(LIST, MAX));
			assertEquals(List.of(LIST.toString()), local.asked);
		}
	}

	@Test
	void redirectsStopAfterAFew() throws Exception {
		try (LocalNet local = new LocalNet(uri -> Answer.redirect("/list"))) {
			assertThrows(IOException.class, () -> local.net.get(LIST, MAX));
			assertEquals(1 + Net.MAX_REDIRECTS, local.asked.size());
		}
	}

	@Test
	void redirectWithoutATargetFails() throws Exception {
		try (LocalNet local = new LocalNet(uri -> Answer.status(302))) {
			assertThrows(IOException.class, () -> local.net.get(LIST, MAX));
		}
	}

	@Test
	void badStatusHoldsRetryAfter() throws Exception {
		try (LocalNet local = new LocalNet(uri -> new Answer(429, Map.of("Retry-After", "120"), new byte[0]))) {
			Net.BadStatus bad = assertThrows(Net.BadStatus.class, () -> local.net.get(LIST, MAX));
			assertEquals(429, bad.status());
			assertEquals("120", bad.retryAfter());
		}
	}

	@Test
	void unpacksGzip() throws Exception {
		byte[] packed = gzip("packed");
		try (LocalNet local = new LocalNet(uri -> new Answer(200, Map.of("Content-Encoding", "gzip"), packed))) {
			assertEquals("packed", text(local, LIST));
		}
	}

	@Test
	void neverMoreThanTheCap() throws Exception {
		byte[] packed = gzip("x".repeat(MAX + 1));
		assertTrue(packed.length < MAX);
		try (LocalNet local = new LocalNet(uri -> uri.getPath().equals("/packed")
				? new Answer(200, Map.of("Content-Encoding", "gzip"), packed)
				: Answer.ok("x".repeat(uri.getPath().equals("/fits") ? MAX : MAX + 1)))) {
			assertEquals(MAX, text(local, URI.create("https://hysky.de/fits")).length());
			assertThrows(IOException.class, () -> local.net.get(URI.create("https://hysky.de/plain"), MAX));
			assertThrows(IOException.class, () -> local.net.get(URI.create("https://hysky.de/packed"), MAX));
		}
	}

	@Test
	void closingStopsARunningDownload() throws Exception {
		CountDownLatch started = new CountDownLatch(1);
		CountDownLatch never = new CountDownLatch(1);
		try (LocalNet local = new LocalNet(uri -> {
			started.countDown();
			try {
				never.await();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			return Answer.ok("late");
		})) {
			CompletableFuture<byte[]> running = CompletableFuture.supplyAsync(() -> {
				try {
					return local.net.get(LIST, MAX);
				} catch (IOException | InterruptedException e) {
					throw new IllegalStateException(e);
				}
			});
			assertTrue(started.await(5, TimeUnit.SECONDS));
			local.net.close();
			ExecutionException failed = assertThrows(ExecutionException.class, () -> running.get(5, TimeUnit.SECONDS));
			assertInstanceOf(Net.Closed.class, failed.getCause().getCause());
			assertThrows(Net.Closed.class, () -> local.net.get(LIST, MAX));
			assertEquals(1, local.asked.size());
		}
	}

	@Test
	void nothingElseOpensAConnection() throws IOException {
		Path main = Path.of("src/main/java");
		Path net = main.resolve("dev/skysurveyor/util/Net.java");
		List<String> banned = List.of("java.net.http", "URLConnection", "openStream(", "java.net.Socket", "HttpClient");
		assertTrue(Files.readString(net).contains("HttpClient"));
		try (Stream<Path> files = Files.walk(main)) {
			List<String> found = files.filter(file -> file.toString().endsWith(".java") && !file.equals(net)).flatMap(file -> {
				String code = read(file);
				return banned.stream().filter(code::contains).map(word -> file + ": " + word);
			}).toList();
			assertEquals(List.of(), found);
		}
	}

	private static String read(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
