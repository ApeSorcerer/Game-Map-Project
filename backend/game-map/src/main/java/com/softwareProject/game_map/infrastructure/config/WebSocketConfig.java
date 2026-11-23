package com.softwareProject.game_map.infrastructure.config;
import com.softwareProject.game_map.adapters.websocket.GameWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
/**
 * Configures websocket communication for the game
 * <p>Registers the game WebSocket endpoint used for real-time communication between connected players</p>
 */
public class WebSocketConfig implements WebSocketConfigurer {
    private final GameWebSocketHandler gameWebSocketHandler;
    /**
     * Creates the websocket configuration
     * @param gameWebSocketHandler handler processing game connections
     */
    public WebSocketConfig(GameWebSocketHandler gameWebSocketHandler){
        this.gameWebSocketHandler = gameWebSocketHandler;
    }

    /**
     * Registers the game websocket handler at {@code /game/{roomCode}/{playerId}}
     * @param registry use to configure websocket endpoints
     */
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(gameWebSocketHandler,"/game/{roomCode}/{playerId}").setAllowedOriginPatterns("*");
    }
}
