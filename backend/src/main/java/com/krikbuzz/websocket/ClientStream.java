package com.krikbuzz.websocket;

import com.krikbuzz.model.Ball;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * Ordered, gap-free delivery to one client.
 * <p>
 * All work for a client goes through one mailbox, so it runs one task at a time. A ball is
 * persisted before it is published, and the client is registered before its replay query.
 * So a ball is either returned by the replay query or published afterwards (or both, in which
 * case the sequence check drops the second copy). A jump in sequence is repaired from the store.
 */
public final class ClientStream {

    public interface Sink {
        void send(String message) throws Exception;
        void close();
    }

    private static final int PAGE = 500;
    private static final int MAX_PENDING = 1_000;

    private final String matchId;
    private final Sink sink;
    private final BallStore store;
    private final Executor executor;
    private final Function<Ball, String> encoder;
    private final Queue<Task> mailbox = new ConcurrentLinkedQueue<>();
    private final AtomicInteger pending = new AtomicInteger();
    private final AtomicBoolean draining = new AtomicBoolean();
    private final AtomicBoolean resync = new AtomicBoolean();
    private volatile boolean closed;
    private long lastSent;

    private interface Task { void run() throws Exception; }

    public ClientStream(String matchId, long since, Sink sink, BallStore store, Executor executor,
                        Function<Ball, String> encoder) {
        this.matchId = matchId;
        this.sink = sink;
        this.store = store;
        this.executor = executor;
        this.encoder = encoder;
        // A client ahead of the log (for example after a database reset) must not be muted.
        this.lastSent = Math.max(0, Math.min(since, store.latestSeq(matchId)));
    }

    public String matchId() { return matchId; }

    public boolean isClosed() { return closed; }

    public void replay() { submit(this::catchUp); }

    public void onBall(Ball ball) {
        submit(() -> {
            if (ball.seq() <= lastSent) return;
            if (ball.seq() == lastSent + 1) send(ball);
            else catchUp();
        });
    }

    /** Non-sequenced messages: chat, commentary, scoreboard. */
    public void onMessage(String message) { submit(() -> sink.send(message)); }

    public void close() {
        closed = true;
        mailbox.clear();
        sink.close();
    }

    private void catchUp() throws Exception {
        List<Ball> page;
        do {
            page = store.after(matchId, lastSent, PAGE);
            for (Ball b : page) if (b.seq() > lastSent) send(b);
        } while (page.size() == PAGE && !closed);
    }

    private void send(Ball ball) throws Exception {
        sink.send(encoder.apply(ball));
        lastSent = ball.seq();
    }

    private void submit(Task task) {
        if (closed) return;
        // Keep memory bounded for a slow client: drop the notification and re-read the store later.
        if (pending.get() >= MAX_PENDING) {
            resync.set(true);
        } else {
            pending.incrementAndGet();
            mailbox.add(task);
        }
        schedule();
    }

    private void schedule() {
        if (draining.compareAndSet(false, true)) executor.execute(this::drain);
    }

    private void drain() {
        try {
            Task task;
            while (!closed && (task = mailbox.poll()) != null) {
                pending.decrementAndGet();
                task.run();
            }
            if (!closed && resync.getAndSet(false)) catchUp();
        } catch (Exception e) {
            close();
        } finally {
            draining.set(false);
            if (!closed && (!mailbox.isEmpty() || resync.get())) schedule();
        }
    }
}
