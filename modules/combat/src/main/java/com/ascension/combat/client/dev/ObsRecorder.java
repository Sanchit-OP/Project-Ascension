package com.ascension.combat.client.dev;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

/**
 * Starts and stops OBS Studio's recording for {@link CameraPath}, over OBS's own WebSocket server (protocol 5, built into
 * OBS 28 and later), the same server and password {@code tools/trailer/obs_record.py} uses: port 4455, the password in the
 * environment variable {@code OBS_WS_PASSWORD} or on the first line of {@code %APPDATA%\obs-studio\trailer-ws.txt}. The
 * password is never logged. JDK classes only ({@code java.net.http}), so nothing is added to the mod's dependencies.
 *
 * <p>Each call opens a connection, asks for one thing and closes. The returned future finishes only when OBS reports the
 * recording really started (or stopped, with the file it wrote), not merely that it was asked, so a path flown after
 * {@code rec start} is all on the recording.
 */
final class ObsRecorder {

    private static final URI SERVER = URI.create("ws://localhost:4455");

    /** OBS's event subscription bit for output events, which carry RecordStateChanged. */
    private static final int OUTPUTS = 1 << 6;

    private ObsRecorder() {
    }

    /** Finishes when OBS says the recording has started. */
    static CompletableFuture<String> start() {
        return session("StartRecord", "OBS_WEBSOCKET_OUTPUT_STARTED").orTimeout(15, TimeUnit.SECONDS);
    }

    /** Finishes with the path of the file OBS wrote, once OBS says the recording has stopped. */
    static CompletableFuture<String> stop() {
        return session("StopRecord", "OBS_WEBSOCKET_OUTPUT_STOPPED").orTimeout(60, TimeUnit.SECONDS);
    }

    /** Copies a finished recording to {@code folder/name.<its extension>}; returns where it went. */
    static Path copy(String recorded, Path folder, String name) throws IOException {
        Path source = Path.of(recorded);
        String file = source.getFileName().toString();
        String extension = file.contains(".") ? file.substring(file.lastIndexOf('.')) : "";
        Files.createDirectories(folder);
        Path target = folder.resolve(name + extension);
        Files.copy(source, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        return target;
    }

    private static CompletableFuture<String> session(String request, String wantedState) {
        Session listener = new Session(request, wantedState);
        HttpClient.newHttpClient().newWebSocketBuilder()
                .connectTimeout(Duration.ofSeconds(3))
                .buildAsync(SERVER, listener)
                .whenComplete((socket, error) -> {
                    if (error != null) {
                        listener.result.completeExceptionally(error);
                    }
                });
        return listener.result;
    }

    private static String password() {
        String env = System.getenv("OBS_WS_PASSWORD");
        if (env != null && !env.isBlank()) {
            return env.trim();
        }

        String appData = System.getenv("APPDATA");
        if (appData == null) {
            return "";
        }
        Path file = Path.of(appData, "obs-studio", "trailer-ws.txt");
        try {
            return Files.exists(file) ? Files.readAllLines(file, StandardCharsets.UTF_8).stream().findFirst().orElse("").trim() : "";
        } catch (IOException e) {
            return "";
        }
    }

    /** OBS's challenge answer: base64(sha256(base64(sha256(password + salt)) + challenge)). */
    static String authentication(String password, String salt, String challenge) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            String secret = Base64.getEncoder().encodeToString(sha.digest((password + salt).getBytes(StandardCharsets.UTF_8)));
            return Base64.getEncoder().encodeToString(sha.digest((secret + challenge).getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class Session implements WebSocket.Listener {
        private final String request;
        private final String wantedState;
        private final StringBuilder buffer = new StringBuilder();
        final CompletableFuture<String> result = new CompletableFuture<>();

        Session(String request, String wantedState) {
            this.request = request;
            this.wantedState = wantedState;
        }

        @Override
        public void onOpen(WebSocket socket) {
            socket.request(1);
        }

        @Override
        public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            this.buffer.append(data);
            if (last) {
                String text = this.buffer.toString();
                this.buffer.setLength(0);
                try {
                    handle(socket, JsonParser.parseString(text).getAsJsonObject());
                } catch (RuntimeException e) {
                    this.result.completeExceptionally(e);
                }
                if (this.result.isDone()) {
                    socket.sendClose(WebSocket.NORMAL_CLOSURE, "");
                }
            }
            socket.request(1);
            return null;
        }

        private void handle(WebSocket socket, JsonObject message) {
            int op = message.get("op").getAsInt();
            JsonObject d = message.getAsJsonObject("d");
            switch (op) {
                case 0 -> { // Hello: identify, with the challenge answered when OBS asks for a password.
                    JsonObject identify = new JsonObject();
                    identify.addProperty("rpcVersion", 1);
                    identify.addProperty("eventSubscriptions", OUTPUTS);
                    if (d.has("authentication")) {
                        JsonObject auth = d.getAsJsonObject("authentication");
                        identify.addProperty("authentication",
                                authentication(password(), auth.get("salt").getAsString(), auth.get("challenge").getAsString()));
                    }
                    send(socket, 1, identify);
                }
                case 2 -> { // Identified: ask.
                    JsonObject ask = new JsonObject();
                    ask.addProperty("requestType", this.request);
                    ask.addProperty("requestId", "camera-path");
                    ask.add("requestData", new JsonObject());
                    send(socket, 6, ask);
                }
                case 7 -> { // The answer to the request: only a refusal matters; the state event says when it is done.
                    JsonObject status = d.getAsJsonObject("requestStatus");
                    if (!status.get("result").getAsBoolean()) {
                        this.result.completeExceptionally(new IllegalStateException("OBS refused " + this.request + ": code "
                                + status.get("code").getAsInt() + (status.has("comment") ? " " + status.get("comment").getAsString() : "")));
                    }
                }
                case 5 -> { // An event.
                    if ("RecordStateChanged".equals(d.get("eventType").getAsString())) {
                        JsonObject data = d.getAsJsonObject("eventData");
                        if (this.wantedState.equals(data.get("outputState").getAsString())) {
                            this.result.complete(data.has("outputPath") && !data.get("outputPath").isJsonNull()
                                    ? data.get("outputPath").getAsString() : "");
                        }
                    }
                }
                default -> { }
            }
        }

        private static void send(WebSocket socket, int op, JsonObject d) {
            JsonObject message = new JsonObject();
            message.addProperty("op", op);
            message.add("d", d);
            socket.sendText(message.toString(), true);
        }

        @Override
        public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
            // 4009 is OBS's "authentication failed".
            this.result.completeExceptionally(new IllegalStateException("OBS closed the connection: " + code
                    + (code == 4009 ? " (wrong password)" : "") + (reason.isEmpty() ? "" : " " + reason)));
            return null;
        }

        @Override
        public void onError(WebSocket socket, Throwable error) {
            this.result.completeExceptionally(error);
        }
    }
}
