package com.softwareProject.game_map;

import com.softwareProject.game_map.adapters.websocket.*;
import com.softwareProject.game_map.application.*;
import com.softwareProject.game_map.domain.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;

import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.any;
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

    @Test
    void validPlayerTokenCanReconnectWithTheSameStableIdentity() throws Exception {
        PlayerSessionTokenService tokens = new PlayerSessionTokenService();
        RoomConnectionRegistry connections = mock(RoomConnectionRegistry.class);
        RoomManager rooms = mock(RoomManager.class);
        PowerupsService powerups = mock(PowerupsService.class);
        WebSocketMessageService messages = mock(WebSocketMessageService.class);
        ObjectMapper mapper = mock(ObjectMapper.class);
        when(mapper.writeValueAsString(any())).thenReturn("{}");
        when(connections.register(eq("123456"), eq(1L), any())).thenReturn(true);
        when(rooms.getRoom("123456")).thenReturn(new Room(new Player(new PlayerId(1L), "Host"), new RoomCode("123456")));
        String token = tokens.createToken("123456", 1L);
        GameWebSocketHandler handler = new GameWebSocketHandler(rooms, mock(LocationVisibilityService.class),
                mock(TeamService.class), powerups, messages, connections, mapper,
                mock(BoundaryAlertService.class), tokens);
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getUri()).thenReturn(URI.create("ws://localhost/game/123456/1?token=" + token));

        handler.afterConnectionEstablished(session);

        verify(connections).register("123456", 1L, session);
        verify(messages).broadcastToRoom(eq("123456"), any());
        verify(powerups).sendCurrentState("123456", new PlayerId(1L));
        verify(session, never()).close(any(CloseStatus.class));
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
