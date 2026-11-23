package com.softwareProject.game_map;

import com.softwareProject.game_map.adapters.websocket.*;
import com.softwareProject.game_map.application.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;

import static org.mockito.Mockito.*;
class GameWebSocketHandlerTest {
    @Test
    void checkInvalidTokenConnection() throws Exception {
        PlayerSessionTokenService tokens = new PlayerSessionTokenService();
        RoomConnectionRegistry connections = mock(RoomConnectionRegistry.class);
        GameWebSocketHandler handler = createHandler(tokens, connections);
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getUri()).thenReturn(
                URI.create("ws://localhost/game/123456/1?token=invalid")
        );

        handler.afterConnectionEstablished(session);

        verify(session).close(CloseStatus.POLICY_VIOLATION);
        verifyNoInteractions(connections);
    }

    @Test
    void checkIncorrectPlayerId() throws Exception {
        PlayerSessionTokenService tokens = new PlayerSessionTokenService();
        RoomConnectionRegistry connections = mock(RoomConnectionRegistry.class);

        String token = tokens.createToken("123456", 1L);
        GameWebSocketHandler handler = createHandler(tokens, connections);
        WebSocketSession session = mock(WebSocketSession.class);

        when(session.getUri()).thenReturn(
                URI.create("ws://localhost/game/123456/2?token=" + token)
        );

        handler.afterConnectionEstablished(session);

        verify(session).close(CloseStatus.POLICY_VIOLATION);
        verifyNoInteractions(connections);
    }

    private GameWebSocketHandler createHandler(
            PlayerSessionTokenService tokens,
            RoomConnectionRegistry connections) {

        return new GameWebSocketHandler(
                mock(RoomManager.class),
                mock(LocationVisibilityService.class),
                mock(TeamService.class),
                mock(PowerupsService.class),
                mock(WebSocketMessageService.class),
                connections,
                mock(ObjectMapper.class),
                mock(BoundaryAlertService.class),
                tokens
        );
    }
}
