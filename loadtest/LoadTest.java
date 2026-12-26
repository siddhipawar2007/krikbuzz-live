import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 50 WebSocket fans; 10 of them disconnect and resume with their last sequence number.
 * Run: java LoadTest.java [http://localhost:8080] [clients] [seconds]
 * Latency uses the ball's createdAt, so run it on the server machine (or with synced clocks).
 */
public class LoadTest {
    static final Pattern SEQ = Pattern.compile("\"seq\":(\\d+)");
    static final Pattern AT = Pattern.compile("\"createdAt\":\"([^\"]+)\"");
    static final HttpClient HTTP = HttpClient.newHttpClient();
    static final List<Long> latencies = new CopyOnWriteArrayList<>();

    static final class Fan implements WebSocket.Listener {
        final List<Long> seqs = new CopyOnWriteArrayList<>();
        final StringBuilder buffer = new StringBuilder();
        volatile WebSocket socket;
        volatile boolean replaying;
        volatile Instant connectedAt;

        void connect(String ws, long since) {
            connectedAt = Instant.now();
            socket = HTTP.newWebSocketBuilder().buildAsync(URI.create(ws + "/ws?matchId=demo&since=" + since), this).join();
        }

        long last(long fallback) { return seqs.isEmpty() ? fallback : seqs.get(seqs.size() - 1); }

        @Override public CompletionStage<?> onText(WebSocket s, CharSequence data, boolean end) {
            buffer.append(data);
            if (end) {
                String m = buffer.toString();
                buffer.setLength(0);
                Matcher seq = SEQ.matcher(m);
                if (m.startsWith("{\"type\":\"ball\"") && seq.find()) {
                    seqs.add(Long.parseLong(seq.group(1)));
                    Matcher at = AT.matcher(m);
                    // replayed balls are old by design, so only live ones count towards latency
                    if (at.find() && Instant.parse(at.group(1)).isAfter(connectedAt)) {
                        latencies.add(Duration.between(Instant.parse(at.group(1)), Instant.now()).toMillis());
                    }
                }
            }
            s.request(1);
            return null;
        }
    }

    static long latestSeq(String base, long since) throws Exception {
        String body = HTTP.send(HttpRequest.newBuilder(URI.create(base + "/api/matches/demo/balls?since=" + since)).build(),
                HttpResponse.BodyHandlers.ofString()).body();
        Matcher m = SEQ.matcher(body);
        long last = since;
        while (m.find()) last = Math.max(last, Long.parseLong(m.group(1)));
        return last;
    }

    public static void main(String[] args) throws Exception {
        String base = args.length > 0 ? args[0] : "http://localhost:8080";
        int clients = args.length > 1 ? Integer.parseInt(args[1]) : 50;
        int seconds = args.length > 2 ? Integer.parseInt(args[2]) : 60;
        String ws = base.replaceFirst("^http", "ws");

        long start = latestSeq(base, 0);
        for (long next; (next = latestSeq(base, start)) > start; ) start = next;

        List<Fan> fans = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            Fan fan = new Fan();
            fan.connect(ws, start);
            fans.add(fan);
        }
        Thread.sleep(seconds * 300L);
        List<Fan> droppers = fans.subList(0, clients / 5);
        droppers.forEach(f -> f.socket.abort());
        Thread.sleep(seconds * 300L);
        for (Fan f : droppers) f.connect(ws, f.last(start));
        Thread.sleep(seconds * 400L);

        long end = fans.stream().mapToLong(f -> f.last(0)).min().orElse(0);
        int bad = 0;
        for (Fan f : fans) {
            long expected = start + 1;
            boolean ok = true;
            for (long seq : f.seqs) ok &= seq == expected++;
            if (!ok || expected - 1 < end) bad++;
        }
        List<Long> sorted = latencies.stream().sorted().toList();
        long p95 = sorted.isEmpty() ? -1 : sorted.get((int) (sorted.size() * 0.95));
        long max = sorted.isEmpty() ? -1 : sorted.get(sorted.size() - 1);
        System.out.printf("clients=%d reconnected=%d balls=%d..%d live-samples=%d p95=%dms max=%dms clients-with-gaps-or-duplicates=%d%n",
                clients, droppers.size(), start + 1, end, sorted.size(), p95, max, bad);
        boolean pass = bad == 0 && end > start && max >= 0 && max < 1000;
        System.out.println(pass ? "PASS" : "FAIL");
        System.exit(pass ? 0 : 1);
    }
}
