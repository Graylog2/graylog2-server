/*
 * Copyright (C) 2020 Graylog, Inc.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the Server Side Public License, version 1,
 * as published by MongoDB, Inc.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * Server Side Public License for more details.
 *
 * You should have received a copy of the Server Side Public License
 * along with this program. If not, see
 * <http://www.mongodb.com/licensing/server-side-public-license>.
 */
package org.graylog2.jersey;

import org.glassfish.grizzly.filterchain.BaseFilter;
import org.glassfish.grizzly.filterchain.FilterChainBuilder;
import org.glassfish.grizzly.filterchain.FilterChainContext;
import org.glassfish.grizzly.filterchain.FilterChainEvent;
import org.glassfish.grizzly.filterchain.NextAction;
import org.glassfish.grizzly.http.HttpEvents;
import org.glassfish.grizzly.http.HttpHeader;
import org.glassfish.grizzly.http.Method;
import org.glassfish.grizzly.http.server.AddOn;
import org.glassfish.grizzly.http.server.HttpHandler;
import org.glassfish.grizzly.http.server.HttpServer;
import org.glassfish.grizzly.http.server.NetworkListener;
import org.glassfish.grizzly.http.server.Request;
import org.glassfish.grizzly.http.server.Response;
import org.glassfish.grizzly.http.util.Header;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static com.google.common.base.Preconditions.checkState;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.graylog2.shared.utilities.StringUtils.f;

class IgnoreH2cUpgradeAddOnTest {
    private static final String LOOPBACK_HOST = "127.0.0.1";
    private static final int SOCKET_TIMEOUT_MILLIS = 5_000;
    private static final String HTTP2_SETTINGS_VALUE = "AAMAAABkAAQAoAAAAAIAAAAA";
    private static final String RECEIVED_UPGRADE_HEADER = "X-Received-Upgrade";
    private static final String RECEIVED_HTTP2_SETTINGS_HEADER = "X-Received-HTTP2-Settings";

    private HttpServer server;
    private NetworkListener listener;
    private BlockingQueue<ObservedUpgradeEvent> observedUpgradeEvents;

    @BeforeEach
    void setUp() throws Exception {
        observedUpgradeEvents = new LinkedBlockingQueue<>();
        server = new HttpServer();
        listener = new NetworkListener("grizzly", LOOPBACK_HOST, 0);
        listener.registerAddOn(new IgnoreH2cUpgradeAddOn());
        listener.registerAddOn(new RecordingUpgradeAddOn(observedUpgradeEvents));
        server.addListener(listener);
        server.getServerConfiguration().addHttpHandler(new EchoHttpHandler(), "/");
        server.start();
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.shutdownNow();
        }
    }

    @Test
    void setupFailsWhenHttpServerFilterIsMissing() {
        final FilterChainBuilder emptyBuilder = FilterChainBuilder.stateless();

        assertThatThrownBy(() -> new IgnoreH2cUpgradeAddOn().setup(listener, emptyBuilder))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("HttpServerFilter");
    }

    @ParameterizedTest
    @ValueSource(strings = {"h2c", "H2C", "h2", "H2"})
    void readsFixedLengthPostBodyWithWholeHttp2UpgradeOfferWithoutRewritingHeaders(String upgradeProtocol) throws Exception {
        final String body = "{\"message\":\"fixed-length\"}";
        final byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);

        try (final Socket socket = openLoopbackSocket()) {
            final OutputStream out = socket.getOutputStream();
            final BufferedInputStream in = new BufferedInputStream(socket.getInputStream());

            final String rawRequest = f(
                    "POST / HTTP/1.1\r\n"
                            + "Host: %s:%d\r\n"
                            + "Connection: Upgrade, HTTP2-Settings\r\n"
                            + "Upgrade: %s\r\n"
                            + "HTTP2-Settings: %s\r\n"
                            + "Content-Type: application/json\r\n"
                            + "Content-Length: %d\r\n"
                            + "\r\n",
                    LOOPBACK_HOST, listener.getPort(), upgradeProtocol, HTTP2_SETTINGS_VALUE, bodyBytes.length);
            out.write(rawRequest.getBytes(StandardCharsets.US_ASCII));
            out.write(bodyBytes);
            out.flush();

            final WireHttpResponse response = readHttpResponse(in);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).isEqualTo(body);
            assertThat(response.headers().get(RECEIVED_UPGRADE_HEADER.toLowerCase(Locale.ROOT)))
                    .isEqualTo(upgradeProtocol);
            assertThat(response.headers().get(RECEIVED_HTTP2_SETTINGS_HEADER.toLowerCase(Locale.ROOT)))
                    .isEqualTo(HTTP2_SETTINGS_VALUE);
            assertThat(observedUpgradeEvents).isEmpty();
        }
    }

    @Test
    void readsChunkedPostBodyWithH2cUpgradeWithoutRewritingHeaders() throws Exception {
        final String chunk1 = "{\"message\":";
        final String chunk2 = "\"chunked\"}";
        final String expectedBody = f("%s%s", chunk1, chunk2);

        try (final Socket socket = openLoopbackSocket()) {
            final OutputStream out = socket.getOutputStream();
            final BufferedInputStream in = new BufferedInputStream(socket.getInputStream());

            final String rawRequest = f(
                    "POST / HTTP/1.1\r\n"
                            + "Host: %s:%d\r\n"
                            + "Connection: Upgrade, HTTP2-Settings\r\n"
                            + "Upgrade: h2c\r\n"
                            + "HTTP2-Settings: %s\r\n"
                            + "Content-Type: application/json\r\n"
                            + "Transfer-Encoding: chunked\r\n"
                            + "\r\n"
                            + "%x\r\n%s\r\n"
                            + "%x\r\n%s\r\n"
                            + "0\r\n\r\n",
                    LOOPBACK_HOST, listener.getPort(), HTTP2_SETTINGS_VALUE,
                    chunk1.getBytes(StandardCharsets.UTF_8).length, chunk1,
                    chunk2.getBytes(StandardCharsets.UTF_8).length, chunk2);
            out.write(rawRequest.getBytes(StandardCharsets.UTF_8));
            out.flush();

            final WireHttpResponse response = readHttpResponse(in);
            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).isEqualTo(expectedBody);
            assertThat(response.headers().get(RECEIVED_UPGRADE_HEADER.toLowerCase(Locale.ROOT)))
                    .isEqualTo("h2c");
            assertThat(response.headers().get(RECEIVED_HTTP2_SETTINGS_HEADER.toLowerCase(Locale.ROOT)))
                    .isEqualTo(HTTP2_SETTINGS_VALUE);
            assertThat(observedUpgradeEvents).isEmpty();
        }
    }

    @Test
    void preservesKeepAliveConnectionAfterIgnoredH2cUpgrade() throws Exception {
        final String firstBody = "{\"sequence\":1}";
        final String secondBody = "{\"sequence\":2}";
        final byte[] firstBodyBytes = firstBody.getBytes(StandardCharsets.UTF_8);
        final byte[] secondBodyBytes = secondBody.getBytes(StandardCharsets.UTF_8);

        try (final Socket socket = openLoopbackSocket()) {
            final OutputStream out = socket.getOutputStream();
            final BufferedInputStream in = new BufferedInputStream(socket.getInputStream());

            final String firstRequest = f(
                    "POST / HTTP/1.1\r\n"
                            + "Host: %s:%d\r\n"
                            + "Connection: Upgrade, HTTP2-Settings\r\n"
                            + "Upgrade: h2c\r\n"
                            + "HTTP2-Settings: %s\r\n"
                            + "Content-Length: %d\r\n"
                            + "\r\n",
                    LOOPBACK_HOST, listener.getPort(), HTTP2_SETTINGS_VALUE, firstBodyBytes.length);
            out.write(firstRequest.getBytes(StandardCharsets.US_ASCII));
            out.write(firstBodyBytes);
            out.flush();

            final WireHttpResponse firstResponse = readHttpResponse(in);
            assertThat(firstResponse.statusCode()).isEqualTo(200);
            assertThat(firstResponse.body()).isEqualTo(firstBody);
            assertThat(firstResponse.headers().get("connection")).isNotEqualToIgnoringCase("close");

            final String secondRequest = f(
                    "POST / HTTP/1.1\r\n"
                            + "Host: %s:%d\r\n"
                            + "Content-Length: %d\r\n"
                            + "\r\n",
                    LOOPBACK_HOST, listener.getPort(), secondBodyBytes.length);
            out.write(secondRequest.getBytes(StandardCharsets.US_ASCII));
            out.write(secondBodyBytes);
            out.flush();

            final WireHttpResponse secondResponse = readHttpResponse(in);
            assertThat(secondResponse.statusCode()).isEqualTo(200);
            assertThat(secondResponse.body()).isEqualTo(secondBody);
            assertThat(observedUpgradeEvents).isEmpty();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"h2c, h2", "h2c, websocket", "websocket, h2c", "h2, websocket", "websocket"})
    void leavesMixedAndNonHttp2UpgradeOffersUntouched(String upgradeHeaderValue) throws Exception {
        try (final Socket socket = openLoopbackSocket()) {
            final OutputStream out = socket.getOutputStream();

            final String rawRequest = f(
                    "GET / HTTP/1.1\r\n"
                            + "Host: %s:%d\r\n"
                            + "Connection: Upgrade, HTTP2-Settings\r\n"
                            + "Upgrade: %s\r\n"
                            + "HTTP2-Settings: %s\r\n"
                            + "\r\n",
                    LOOPBACK_HOST, listener.getPort(), upgradeHeaderValue, HTTP2_SETTINGS_VALUE);
            out.write(rawRequest.getBytes(StandardCharsets.US_ASCII));
            out.flush();

            final ObservedUpgradeEvent event = observedUpgradeEvents.poll(5, TimeUnit.SECONDS);
            assertThat(event).isNotNull();
            assertThat(event.upgradeHeaders()).containsExactly(upgradeHeaderValue);
            assertThat(event.upgradeValue()).isEqualTo(upgradeHeaderValue);
            assertThat(event.http2Settings()).isEqualTo(HTTP2_SETTINGS_VALUE);
            assertThat(event.upgradeFlag()).isTrue();
            assertThat(event.ignoreContentModifiers()).isTrue();
        }
    }

    @Test
    void leavesMultiHeaderMixedUpgradeOfferUntouched() throws Exception {
        try (final Socket socket = openLoopbackSocket()) {
            final OutputStream out = socket.getOutputStream();

            final String rawRequest = f(
                    "GET / HTTP/1.1\r\n"
                            + "Host: %s:%d\r\n"
                            + "Connection: Upgrade, HTTP2-Settings\r\n"
                            + "Upgrade: websocket\r\n"
                            + "Upgrade: h2c\r\n"
                            + "HTTP2-Settings: %s\r\n"
                            + "\r\n",
                    LOOPBACK_HOST, listener.getPort(), HTTP2_SETTINGS_VALUE);
            out.write(rawRequest.getBytes(StandardCharsets.US_ASCII));
            out.flush();

            final ObservedUpgradeEvent event = observedUpgradeEvents.poll(5, TimeUnit.SECONDS);
            assertThat(event).isNotNull();
            assertThat(event.upgradeHeaders()).containsExactly("websocket", "h2c");
            assertThat(event.http2Settings()).isEqualTo(HTTP2_SETTINGS_VALUE);
            assertThat(event.upgradeFlag()).isTrue();
            assertThat(event.ignoreContentModifiers()).isTrue();
        }
    }

    @Test
    void readsPostBodyFromJavaHttpClient() throws Exception {
        try (final HttpClient client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_2)
                .connectTimeout(Duration.ofSeconds(5))
                .build()) {
            final String body = "{\"message\":\"hello\"}";
            final HttpRequest request = HttpRequest.newBuilder(
                            URI.create(f("http://%s:%d/", LOOPBACK_HOST, listener.getPort())))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            final HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body()).isEqualTo(body);
            assertThat(observedUpgradeEvents).isEmpty();
        }
    }

    private Socket openLoopbackSocket() throws IOException {
        final Socket socket = new Socket(LOOPBACK_HOST, listener.getPort());
        socket.setSoTimeout(SOCKET_TIMEOUT_MILLIS);
        return socket;
    }

    private static WireHttpResponse readHttpResponse(InputStream in) throws IOException {
        final String statusLine = readLine(in);
        final String[] parts = statusLine.split(" ", 3);
        checkState(parts.length >= 2, "Unexpected HTTP status line: %s", statusLine);
        final int statusCode = Integer.parseInt(parts[1]);

        final Map<String, String> headers = new LinkedHashMap<>();
        String line;
        while (!(line = readLine(in)).isEmpty()) {
            final int colon = line.indexOf(':');
            checkState(colon > 0, "Malformed HTTP header line: %s", line);
            final String name = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
            final String value = line.substring(colon + 1).trim();
            headers.put(name, value);
        }

        final String contentLengthHeader = headers.get("content-length");
        final byte[] bodyBytes;
        if (contentLengthHeader != null) {
            final int contentLength = Integer.parseInt(contentLengthHeader);
            bodyBytes = in.readNBytes(contentLength);
            checkState(bodyBytes.length == contentLength,
                    "Expected %s body bytes, got %s", contentLength, bodyBytes.length);
        } else {
            bodyBytes = new byte[0];
        }

        return new WireHttpResponse(statusCode, headers, new String(bodyBytes, StandardCharsets.UTF_8));
    }

    private static String readLine(InputStream in) throws IOException {
        final ByteArrayOutputStream line = new ByteArrayOutputStream();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') {
                break;
            }
            if (b != '\r') {
                line.write(b);
            }
        }
        checkState(b != -1 || line.size() > 0, "Unexpected EOF while reading HTTP response");
        return line.toString(StandardCharsets.US_ASCII);
    }

    private record WireHttpResponse(int statusCode, Map<String, String> headers, String body) {
    }

    private record ObservedUpgradeEvent(
            List<String> upgradeHeaders,
            String upgradeValue,
            String http2Settings,
            boolean upgradeFlag,
            boolean ignoreContentModifiers
    ) {
    }

    private static final class RecordingUpgradeAddOn implements AddOn {
        private final BlockingQueue<ObservedUpgradeEvent> events;

        private RecordingUpgradeAddOn(BlockingQueue<ObservedUpgradeEvent> events) {
            this.events = events;
        }

        @Override
        public void setup(NetworkListener networkListener, FilterChainBuilder builder) {
            final int ignoreFilterIndex = builder.indexOfType(IgnoreH2cUpgradeAddOn.IgnoreH2cUpgradeFilter.class);
            checkState(ignoreFilterIndex >= 0, "IgnoreH2cUpgradeFilter not found in filter chain");
            builder.add(ignoreFilterIndex + 1, new RecordingUpgradeFilter(events));
        }
    }

    private static final class RecordingUpgradeFilter extends BaseFilter {
        private final BlockingQueue<ObservedUpgradeEvent> events;

        private RecordingUpgradeFilter(BlockingQueue<ObservedUpgradeEvent> events) {
            this.events = events;
        }

        @Override
        public NextAction handleEvent(FilterChainContext ctx, FilterChainEvent event) {
            if (event instanceof HttpEvents.IncomingHttpUpgradeEvent upgrade) {
                final HttpHeader request = upgrade.getHttpHeader();
                final List<String> upgradeHeaders = new ArrayList<>();
                for (final String value : request.getHeaders().values(Header.Upgrade)) {
                    upgradeHeaders.add(value);
                }
                events.add(new ObservedUpgradeEvent(
                        List.copyOf(upgradeHeaders),
                        request.getUpgrade(),
                        request.getHeader(Header.HTTP2Settings),
                        request.isUpgrade(),
                        request.isIgnoreContentModifiers()
                ));
            }
            return ctx.getInvokeAction();
        }
    }

    private static final class EchoHttpHandler extends HttpHandler {
        @Override
        public void service(Request request, Response response) throws Exception {
            final String upgradeHeader = request.getHeader(Header.Upgrade);
            if (upgradeHeader != null) {
                response.setHeader(RECEIVED_UPGRADE_HEADER, upgradeHeader);
            }
            final String http2Settings = request.getHeader(Header.HTTP2Settings);
            if (http2Settings != null) {
                response.setHeader(RECEIVED_HTTP2_SETTINGS_HEADER, http2Settings);
            }

            final byte[] body = Method.POST.equals(request.getMethod())
                    ? request.getInputStream().readAllBytes()
                    : new byte[0];

            response.setStatus(200);
            response.setContentType("text/plain; charset=UTF-8");
            response.setContentLength(body.length);
            response.getOutputStream().write(body);
        }
    }
}
