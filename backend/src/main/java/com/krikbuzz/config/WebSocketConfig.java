package com.krikbuzz.config;

import com.krikbuzz.websocket.MatchSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final MatchSocketHandler handler;
    private final AppProperties props;

    public WebSocketConfig(MatchSocketHandler handler, AppProperties props) {
        this.handler = handler;
        this.props = props;
    }

    @Override public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        var registration = registry.addHandler(handler, "/ws");
        // Same origin only unless ALLOWED_ORIGINS is set.
        if (props.allowedOrigins() != null && !props.allowedOrigins().isBlank()) {
            registration.setAllowedOrigins(props.allowedOrigins().split(","));
        }
    }
}
