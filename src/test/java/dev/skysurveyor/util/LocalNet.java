package dev.skysurveyor.util;

import java.io.IOException;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ProxySelector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

public final class LocalNet implements AutoCloseable {
	public record Answer(int status, Map<String, String> headers, byte[] body) {
		public static Answer ok(String body) {
			return new Answer(200, Map.of(), body.getBytes(StandardCharsets.UTF_8));
		}

		public static Answer status(int status) {
			return new Answer(status, Map.of(), new byte[0]);
		}

		public static Answer redirect(String location) {
			return new Answer(302, Map.of("Location", location), "moved".getBytes(StandardCharsets.UTF_8));
		}
	}

	public final List<String> asked = new CopyOnWriteArrayList<>();
	public final List<String> seen = new CopyOnWriteArrayList<>();
	public final List<String> sent = new CopyOnWriteArrayList<>();
	public final Net net;
	private final HttpServer server;
	private final ExecutorService threads = Executors.newCachedThreadPool();

	public LocalNet(Function<URI, Answer> answers) throws IOException {
		server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
		server.setExecutor(threads);
		server.createContext("/", exchange -> answer(exchange, answers));
		server.start();
		net = new Net("1.2.3", new ToLocal(Net.client()));
	}

	private void answer(HttpExchange exchange, Function<URI, Answer> answers) throws IOException {
		seen.add(exchange.getRequestMethod() + " " + exchange.getRequestHeaders().getFirst("User-Agent"));
		String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		String token = exchange.getRequestHeaders().getFirst("Authorization");
		if (!exchange.getRequestMethod().equals("GET")) sent.add(exchange.getRequestMethod() + (token == null ? "" : " " + token) + " " + body);
		Answer answer = answers.apply(URI.create(exchange.getRequestHeaders().getFirst("X-Asked")));
		try (exchange) {
			answer.headers().forEach(exchange.getResponseHeaders()::set);
			exchange.sendResponseHeaders(answer.status(), answer.body().length == 0 ? -1 : answer.body().length);
			if (answer.body().length > 0) exchange.getResponseBody().write(answer.body());
		}
	}

	@Override
	public void close() {
		net.close();
		server.stop(0);
		threads.shutdownNow();
	}

	private final class ToLocal extends HttpClient {
		private final HttpClient real;

		ToLocal(HttpClient real) {
			this.real = real;
		}

		@Override
		public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> body) {
			asked.add(request.uri().toString());
			URI local = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/");
			HttpRequest.Builder to = HttpRequest.newBuilder(local).method(request.method(), request.bodyPublisher().orElse(HttpRequest.BodyPublishers.noBody()));
			request.headers().map().forEach((name, values) -> values.forEach(value -> to.header(name, value)));
			return real.sendAsync(to.header("X-Asked", request.uri().toString()).build(), body);
		}

		@Override
		public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> body,
				HttpResponse.PushPromiseHandler<T> push) {
			throw new UnsupportedOperationException();
		}

		@Override
		public <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> body) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void shutdownNow() {
			real.shutdownNow();
		}

		@Override
		public Optional<CookieHandler> cookieHandler() {
			return real.cookieHandler();
		}

		@Override
		public Optional<Duration> connectTimeout() {
			return real.connectTimeout();
		}

		@Override
		public Redirect followRedirects() {
			return real.followRedirects();
		}

		@Override
		public Optional<ProxySelector> proxy() {
			return real.proxy();
		}

		@Override
		public SSLContext sslContext() {
			return real.sslContext();
		}

		@Override
		public SSLParameters sslParameters() {
			return real.sslParameters();
		}

		@Override
		public Optional<Authenticator> authenticator() {
			return real.authenticator();
		}

		@Override
		public Version version() {
			return real.version();
		}

		@Override
		public Optional<Executor> executor() {
			return real.executor();
		}
	}
}
