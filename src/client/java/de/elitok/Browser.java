package de.elitok;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/** Startet Edge/Chrome außerhalb des Bildschirms und steuert es über das DevTools-Protokoll. */
public class Browser {
    public static final int WIDTH = 540, HEIGHT = 960;
    public record Frame(int width, int height, int[] argb) {}

    private final AtomicInteger ids = new AtomicInteger();
    private final AtomicReference<Frame> frame = new AtomicReference<>();
    private volatile WebSocket socket;
    private volatile boolean starting;
    public volatile String status = "Browser startet ...";
    private CompletableFuture<?> sendChain = CompletableFuture.completedFuture(null);
    private Process process;

    public synchronized void start() {
        if (starting || socket != null) return;
        starting = true;
        status = "Browser startet ...";
        Thread t = new Thread(() -> {
            try {
                connect();
            } catch (Exception e) {
                status = "Fehler: " + e.getMessage();
            } finally {
                starting = false;
            }
        }, "EliTok");
        t.setDaemon(true);
        t.start();
    }

    private void connect() throws Exception {
        Path profile = Path.of(System.getProperty("user.home"), ".elitok-profile").toAbsolutePath();
        Files.createDirectories(profile);
        Path portFile = profile.resolve("DevToolsActivePort");
        Files.deleteIfExists(portFile);

        process = new ProcessBuilder(findBrowser(),
                "--user-data-dir=" + profile,
                "--remote-debugging-port=0",
                "--no-first-run", "--no-default-browser-check",
                "--window-position=-32000,-32000",
                "--window-size=" + WIDTH + "," + HEIGHT,
                "--autoplay-policy=no-user-gesture-required",
                "--disable-backgrounding-occluded-windows",
                "--disable-renderer-backgrounding",
                "--disable-background-timer-throttling",
                "--disable-features=CalculateNativeWinOcclusion",
                "--app=https://www.tiktok.com/foryou")
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();

        HttpClient http = HttpClient.newHttpClient();
        String page = null;
        for (int i = 0; i < 100 && page == null; i++) {
            Thread.sleep(200);
            if (!Files.exists(portFile)) continue;
            List<String> lines = Files.readAllLines(portFile);
            if (lines.isEmpty()) continue;
            HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + lines.get(0) + "/json")).build();
            for (var el : JsonParser.parseString(http.send(req, HttpResponse.BodyHandlers.ofString()).body()).getAsJsonArray()) {
                JsonObject o = el.getAsJsonObject();
                if (o.get("type").getAsString().equals("page") && o.get("url").getAsString().contains("tiktok")) {
                    page = o.get("webSocketDebuggerUrl").getAsString();
                }
            }
        }
        if (page == null) throw new IllegalStateException("Keine Verbindung. Alle EliTok-Browserfenster schließen.");

        socket = http.newWebSocketBuilder().buildAsync(URI.create(page), new Listener()).join();
        send("Page.enable", "{}");
        send("Emulation.setDeviceMetricsOverride",
                "{\"width\":" + WIDTH + ",\"height\":" + HEIGHT + ",\"deviceScaleFactor\":1,\"mobile\":false}");
        send("Page.startScreencast",
                "{\"format\":\"jpeg\",\"quality\":70,\"maxWidth\":" + WIDTH + ",\"maxHeight\":" + HEIGHT + "}");
        status = "Lade TikTok ...";
    }

    private static String findBrowser() {
        String pf = System.getenv("ProgramFiles"), pf86 = System.getenv("ProgramFiles(x86)");
        String local = System.getenv("LOCALAPPDATA");
        for (String p : new String[]{
                pf86 + "\\Microsoft\\Edge\\Application\\msedge.exe",
                pf + "\\Microsoft\\Edge\\Application\\msedge.exe",
                pf + "\\Google\\Chrome\\Application\\chrome.exe",
                pf86 + "\\Google\\Chrome\\Application\\chrome.exe",
                local + "\\Google\\Chrome\\Application\\chrome.exe",
                "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
                "/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge",
                "/usr/bin/google-chrome", "/usr/bin/microsoft-edge"}) {
            if (Files.exists(Path.of(p))) return p;
        }
        throw new IllegalStateException("Edge oder Chrome nicht gefunden");
    }

    private synchronized void send(String method, String params) {
        WebSocket ws = socket;
        if (ws == null) return;
        String msg = "{\"id\":" + ids.incrementAndGet() + ",\"method\":\"" + method + "\",\"params\":" + params + "}";
        // WebSocket erlaubt nur eine Nachricht gleichzeitig, daher hintereinander
        sendChain = sendChain.handle((a, b) -> null).thenCompose(x -> ws.sendText(msg, true));
    }

    public void key(String key, int code) {
        String base = "\"key\":\"" + key + "\",\"code\":\"" + key + "\",\"windowsVirtualKeyCode\":" + code;
        send("Input.dispatchKeyEvent", "{\"type\":\"rawKeyDown\"," + base + "}");
        send("Input.dispatchKeyEvent", "{\"type\":\"keyUp\"," + base + "}");
    }

    public void js(String script) {
        JsonObject o = new JsonObject();
        o.addProperty("expression", script);
        o.addProperty("userGesture", true);
        send("Runtime.evaluate", o.toString());
    }

    /** Wirkt auf das Video, das gerade am größten sichtbar ist. */
    public void onVideo(String action) {
        js("(()=>{const s=v=>{const r=v.getBoundingClientRect();return Math.max(0,Math.min(r.bottom,innerHeight)-Math.max(r.top,0))};"
                + "const v=[...document.querySelectorAll('video')].sort((a,b)=>s(b)-s(a))[0];if(v){" + action + "}})()");
    }

    public void click(int x, int y) {
        String base = "\"x\":" + x + ",\"y\":" + y + ",\"button\":\"left\",\"clickCount\":1";
        send("Input.dispatchMouseEvent", "{\"type\":\"mousePressed\"," + base + "}");
        send("Input.dispatchMouseEvent", "{\"type\":\"mouseReleased\"," + base + "}");
    }

    public void type(String text) {
        JsonObject o = new JsonObject();
        o.addProperty("text", text);
        send("Input.insertText", o.toString());
    }

    public Frame takeFrame() {
        return frame.getAndSet(null);
    }

    public synchronized void close() {
        send("Browser.close", "{}");
        try {
            sendChain.get(2, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
        socket = null;
        if (process != null) process.destroy();
    }

    private class Listener implements WebSocket.Listener {
        private final StringBuilder buffer = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            buffer.append(data);
            if (last) {
                JsonObject o = JsonParser.parseString(buffer.toString()).getAsJsonObject();
                buffer.setLength(0);
                if (o.has("method") && o.get("method").getAsString().equals("Page.screencastFrame")) {
                    JsonObject p = o.getAsJsonObject("params");
                    // Dekodieren hier im Hintergrund, damit das Spiel nicht ruckelt
                    try {
                        var img = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(
                                Base64.getDecoder().decode(p.get("data").getAsString())));
                        int w = img.getWidth(), h = img.getHeight();
                        frame.set(new Frame(w, h, img.getRGB(0, 0, w, h, null, 0, w)));
                    } catch (java.io.IOException e) {
                        status = "Bildfehler: " + e.getMessage();
                    }
                    send("Page.screencastFrameAck", "{\"sessionId\":" + p.get("sessionId").getAsInt() + "}");
                }
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
            socket = null;
            status = "Browser wurde geschlossen. K erneut drücken.";
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            socket = null;
            status = "Verbindung verloren: " + error.getMessage();
        }
    }
}
