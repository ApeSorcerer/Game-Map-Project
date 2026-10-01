package com.softwareProject.game_map.config;
import com.softwareProject.game_map.websocket.GameWebSocketHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final GameWebSocketHandler gameWebSocketHandler;
    public WebSocketConfig(GameWebSocketHandler gameWebSocketHandler){
        this.gameWebSocketHandler = gameWebSocketHandler;
    }
    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(gameWebSocketHandler,"/game/{roomCode}/{playerId}").setAllowedOriginPatterns("*");
    }
}
