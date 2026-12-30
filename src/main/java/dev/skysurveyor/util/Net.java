package dev.skysurveyor.util;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.zip.GZIPInputStream;

public final class Net implements AutoCloseable {
	public static final String OWN_SERVER = "api.surveyormod.com";
	static final Set<String> HOSTS = Set.of("api.hypixel.net", "api.eliteskyblock.com", "hysky.de", "raw.githubusercontent.com", OWN_SERVER);
	// to test with the server on this PC. only that, so nobody can be talked into sending a login elsewhere
	private static final String LOCAL = local(System.getProperty("skysurveyor.server"));
	static final int MAX_REDIRECTS = 3;
	static final Duration WHOLE_DOWNLOAD = Duration.ofSeconds(60);
	private static final Duration CONNECT = Duration.ofSeconds(10);
	private static final Duration HEADERS = Duration.ofSeconds(30);

	private final String userAgent;
	private HttpClient http;
	private volatile boolean closed;
	private volatile CompletableFuture<?> download;

	public Net(String version) {
		this(version, null);
	}

	Net(String version, HttpClient http) {
		this.userAgent = "Surveyor/" + version + " (+https://github.com/forenick/Surveyor)";
		this.http = http;
	}

	static String local(String address) {
		return address != null && address.matches("http://127\\.0\\.0\\.1:\\d{1,5}") ? address : null;
	}

	public static boolean isLocal() {
		return LOCAL != null;
	}

	public static URI own(String path) {
		return URI.create((LOCAL == null ? "https://" + OWN_SERVER : LOCAL) + "/v1/" + path);
	}

	private static boolean isLocal(URI uri) {
		return LOCAL != null && uri.toString().startsWith(LOCAL + "/");
	}

	static HttpClient client() {
		return HttpClient.newBuilder().connectTimeout(CONNECT).followRedirects(HttpClient.Redirect.NEVER).build();
	}

	public byte[] get(URI uri, int maxBytes) throws IOException, InterruptedException {
		long deadline = System.nanoTime() + WHOLE_DOWNLOAD.toNanos();
		URI at = checked(uri);
		for (int redirects = 0; ; redirects++) {
			HttpResponse<byte[]> response = send(request(at).GET().build(), maxBytes, deadline);
			int status = response.statusCode();
			if (status == 200) return unpack(response, maxBytes);
			if (!isRedirect(status)) {
				throw new BadStatus(at.getHost(), status, response.headers().firstValue("Retry-After").orElse(null));
			}
			if (redirects == MAX_REDIRECTS) throw new IOException(uri.getHost() + " redirected too often");
			at = redirected(at, response.headers().firstValue("Location").orElse(null));
		}
	}

	// the only way to send something. a redirect fails, so the token can't end up anywhere else
	public byte[] toOwnServer(String method, URI uri, String json, String token, int maxBytes) throws IOException, InterruptedException {
		if (!isLocal(uri) && !OWN_SERVER.equalsIgnoreCase(checked(uri).getHost())) throw new IOException("Not our server: " + uri.getHost());
		HttpRequest.Builder request = request(uri).method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
		if (json != null) request.header("Content-Type", "application/json");
		if (token != null) request.header("Authorization", "Bearer " + token);
		HttpResponse<byte[]> response = send(request.build(), maxBytes, System.nanoTime() + WHOLE_DOWNLOAD.toNanos());
		if (response.statusCode() == 200) return unpack(response, maxBytes);
		throw new BadStatus(uri.getHost(), response.statusCode(), response.headers().firstValue("Retry-After").orElse(null));
	}

	@Override
	public void close() {
		closed = true;
		CompletableFuture<?> running = download;
		if (running != null) running.cancel(true);
		shutdown();
	}

	private synchronized void shutdown() {
		if (http != null) http.shutdownNow();
	}

	// made on the first download: it loads the certificates, too slow for the thread that starts the game
	private synchronized HttpClient http() throws Closed {
		if (closed) throw new Closed();
		if (http == null) http = client();
		return http;
	}

	static URI checked(URI uri) throws IOException {
		if (isLocal(uri)) return uri;
		String host = uri.getHost();
		if (!"https".equalsIgnoreCase(uri.getScheme()) || host == null || !HOSTS.contains(host.toLowerCase(Locale.ROOT))
				|| uri.getPort() != -1 && uri.getPort() != 443 || uri.getRawUserInfo() != null) {
			throw new IOException("Not on the download list: " + uri.getScheme() + "://" + uri.getRawAuthority());
		}
		return uri;
	}

	static boolean isRedirect(int status) {
		return status == 301 || status == 302 || status == 303 || status == 307 || status == 308;
	}

	static URI redirected(URI from, String location) throws IOException {
		if (location == null) throw new IOException(from.getHost() + " redirected nowhere");
		URI to;
		try {
			to = from.resolve(location);
		} catch (IllegalArgumentException e) {
			throw new IOException(from.getHost() + " sent a broken redirect", e);
		}
		return checked(to);
	}

	private HttpRequest.Builder request(URI uri) {
		return HttpRequest.newBuilder(uri).timeout(HEADERS).header("User-Agent", userAgent).header("Accept-Encoding", "gzip");
	}

	private HttpResponse<byte[]> send(HttpRequest request, int maxBytes, long deadline) throws IOException, InterruptedException {
		if (closed) throw new Closed();
		URI uri = request.uri();
		CompletableFuture<HttpResponse<byte[]>> pending = http().sendAsync(request,
				HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), maxBytes));
		download = pending;
		try {
			// close() can have run just before download was set and found nothing to cancel, so look again
			if (closed) throw new Closed();
			return pending.get(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
		} catch (TimeoutException e) {
			throw new IOException(uri.getHost() + " took over " + WHOLE_DOWNLOAD.toSeconds() + "s", e);
		} catch (CancellationException e) {
			throw new Closed();
		} catch (ExecutionException e) {
			if (closed) throw new Closed();
			if (e.getCause() instanceof IOException io) throw io;
			throw new IOException(uri.getHost() + " failed", e.getCause());
		} finally {
			pending.cancel(true);
			download = null;
		}
	}

	private static byte[] unpack(HttpResponse<byte[]> response, int maxBytes) throws IOException {
		if (response.headers().firstValue("Content-Encoding").filter("gzip"::equalsIgnoreCase).isEmpty()) return response.body();
		try (InputStream in = new GZIPInputStream(new ByteArrayInputStream(response.body()))) {
			byte[] bytes = in.readNBytes(maxBytes);
			if (in.read() >= 0) throw new IOException("too big");
			return bytes;
		}
	}

	public static final class BadStatus extends IOException {
		private final String host;
		private final int status;
		private final String retryAfter;

		BadStatus(String host, int status, String retryAfter) {
			super(host + " answered " + status);
			this.host = host;
			this.status = status;
			this.retryAfter = retryAfter;
		}

		public String host() {
			return host;
		}

		public int status() {
			return status;
		}

		public String retryAfter() {
			return retryAfter;
		}
	}

	public static final class Closed extends IOException {
		Closed() {
			super("game closing");
		}
	}
}
