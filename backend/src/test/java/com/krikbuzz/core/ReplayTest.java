package com.krikbuzz.core;

import static com.krikbuzz.core.Fixtures.*;
import static org.junit.jupiter.api.Assertions.*;

import com.krikbuzz.websocket.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.LongStream;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;

class ReplayTest {

    private static final class Recorder implements ClientStream.Sink {
        final List<Long> seqs = new CopyOnWriteArrayList<>();
        volatile boolean closed;
        public void send(String m) { seqs.add(Long.parseLong(m)); }
        public void close() { closed = true; }
    }

    private static ClientStream client(MemoryStore store, Recorder r, long since, Executor ex) {
        return new ClientStream("demo", since, r, store, ex, b -> Long.toString(b.seq()));
    }

    private static List<Long> range(long from, long to) { return LongStream.rangeClosed(from, to).boxed().toList(); }

    private static void await(BooleanCondition c) throws InterruptedException {
        long end = System.currentTimeMillis() + 10_000;
        while (!c.met() && System.currentTimeMillis() < end) Thread.sleep(2);
    }
    private interface BooleanCondition { boolean met(); }

    @Test void replaysOnlyMissedBallsInOrder() {
        var store = new MemoryStore();
        for (long i = 1; i <= 1200; i++) store.save(ball(i));
        var r = new Recorder();
        new BallHub().join(client(store, r, 100, Runnable::run));
        assertEquals(range(101, 1200), r.seqs);
    }

    @Test void dropsDuplicatesAndRepairsGaps() {
        var store = new MemoryStore();
        var hub = new BallHub();
        var r = new Recorder();
        hub.join(client(store, r, 0, Runnable::run));
        for (long i = 1; i <= 5; i++) store.save(ball(i));
        hub.publish(ball(1));
        hub.publish(ball(1));
        hub.publish(ball(5));   // 2..4 were never published
        hub.publish(ball(3));
        assertEquals(range(1, 5), r.seqs);
    }

    @Test void clientAheadOfLogIsNotMuted() {
        var store = new MemoryStore();
        var hub = new BallHub();
        var r = new Recorder();
        hub.join(client(store, r, 999, Runnable::run));
        store.save(ball(1));
        hub.publish(ball(1));
        assertEquals(List.of(1L), r.seqs);
    }

    /** 50 clients join at random moments while balls are being written and published. */
    @RepeatedTest(20) void noLossOrDuplicateWhileJoiningDuringLiveFeed() throws Exception {
        var store = new MemoryStore();
        var hub = new BallHub();
        var recorders = new ArrayList<Recorder>();
        var sinces = new ArrayList<Long>();
        try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
            var producer = new Thread(() -> {
                for (long i = 1; i <= 2000; i++) {
                    store.save(ball(i));
                    hub.publish(ball(i));
                    if (i % 50 == 0) Thread.yield();
                }
            });
            producer.start();
            var random = new Random();
            for (int i = 0; i < 50; i++) {
                long since = store.latestSeq("demo") / (1 + random.nextInt(4));
                var r = new Recorder();
                recorders.add(r);
                sinces.add(since);
                hub.join(client(store, r, since, ex));
                Thread.sleep(random.nextInt(2));
            }
            producer.join();
            // one more ball so that a client which joined after the last publish is also current
            store.save(ball(2001));
            hub.publish(ball(2001));
            for (var r : recorders) await(() -> !r.seqs.isEmpty() && r.seqs.get(r.seqs.size() - 1) == 2001);
        }
        for (int i = 0; i < recorders.size(); i++) assertEquals(range(sinces.get(i) + 1, 2001), recorders.get(i).seqs);
    }

    @Test void failingClientIsRemovedWithoutAffectingOthers() {
        var store = new MemoryStore();
        var hub = new BallHub();
        var good = new Recorder();
        var bad = new ClientStream.Sink() {
            public void send(String m) throws Exception { throw new java.io.IOException("gone"); }
            public void close() { }
        };
        hub.join(client(store, good, 0, Runnable::run));
        hub.join(new ClientStream("demo", 0, bad, store, Runnable::run, b -> "x"));
        store.save(ball(1));
        hub.publish(ball(1));
        assertEquals(List.of(1L), good.seqs);
        assertEquals(1, hub.connected());
    }
}
