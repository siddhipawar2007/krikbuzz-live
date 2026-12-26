package com.krikbuzz.websocket;

import com.krikbuzz.model.Ball;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Rooms of connected clients, one per match. */
public class BallHub {

    private final Map<String, Set<ClientStream>> rooms = new ConcurrentHashMap<>();

    /** Registers first, then replays. The order matters, see {@link ClientStream}. */
    public void join(ClientStream client) {
        rooms.computeIfAbsent(client.matchId(), k -> ConcurrentHashMap.newKeySet()).add(client);
        client.replay();
    }

    public void leave(ClientStream client) {
        Set<ClientStream> room = rooms.get(client.matchId());
        if (room != null) room.remove(client);
        client.close();
    }

    public void publish(Ball ball) { forEach(ball.matchId(), c -> c.onBall(ball)); }

    public void broadcast(String matchId, String message) { forEach(matchId, c -> c.onMessage(message)); }

    public int connected() {
        return rooms.values().stream().mapToInt(r -> (int) r.stream().filter(c -> !c.isClosed()).count()).sum();
    }

    private void forEach(String matchId, java.util.function.Consumer<ClientStream> action) {
        Set<ClientStream> room = rooms.get(matchId);
        if (room == null) return;
        room.removeIf(ClientStream::isClosed);
        room.forEach(action);
    }
}
