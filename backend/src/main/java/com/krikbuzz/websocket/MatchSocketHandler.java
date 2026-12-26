package com.krikbuzz.websocket;

import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.service.MatchBroadcaster;
import java.io.IOException;
import java.util.concurrent.ExecutorService;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/** {@code /ws?matchId=demo&since=0}. Read-only for clients; all writes go through REST. */
@Component
public class MatchSocketHandler extends TextWebSocketHandler {
    private static final String STREAM = "stream";

    private final BallHub hub;
    private final BallRepository balls;
    private final MatchRepository matches;
    private final MatchBroadcaster broadcaster;
    private final ExecutorService socketExecutor;

    public MatchSocketHandler(BallHub hub, BallRepository balls, MatchRepository matches,
                              MatchBroadcaster broadcaster, ExecutorService socketExecutor) {
        this.hub = hub;
        this.balls = balls;
        this.matches = matches;
        this.broadcaster = broadcaster;
        this.socketExecutor = socketExecutor;
    }

    @Override public void afterConnectionEstablished(WebSocketSession session) throws IOException {
        MultiValueMap<String, String> query = UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams();
        String matchId = query.getFirst("matchId");
        long since;
        try {
            since = Long.parseLong(query.getFirst("since") == null ? "0" : query.getFirst("since"));
        } catch (NumberFormatException e) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        if (matchId == null || matches.findById(matchId).isEmpty()) {
            session.close(CloseStatus.BAD_DATA);
            return;
        }
        // The stream sends one message at a time, which satisfies the session's threading rule.
        ClientStream stream = new ClientStream(matchId, since, new ClientStream.Sink() {
            @Override public void send(String message) throws IOException {
                session.sendMessage(new TextMessage(message));
            }

            @Override public void close() {
                try {
                    session.close(CloseStatus.SESSION_NOT_RELIABLE);
                } catch (IOException ignored) {
                    // already gone
                }
            }
        }, balls, socketExecutor, broadcaster::encode);
        session.getAttributes().put(STREAM, stream);
        hub.join(stream);
    }

    @Override public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        if (session.getAttributes().get(STREAM) instanceof ClientStream stream) hub.leave(stream);
    }
}
