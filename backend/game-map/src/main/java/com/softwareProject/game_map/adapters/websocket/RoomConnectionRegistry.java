package com.softwareProject.game_map.adapters.websocket;

import com.softwareProject.game_map.application.ports.ConnectionRegistry;
import com.softwareProject.game_map.domain.model.PlayerId;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

// Process-local live socket connections, deliberately outside the Room aggregate.
@Service
public class RoomConnectionRegistry implements ConnectionRegistry {
    public record Connection(String roomCode, long playerId, WebSocketSession originalSession, WebSocketSession session) {}
    private final Map<String, Map<Long, Connection>> byRoom = new ConcurrentHashMap<>();
    private final Map<WebSocketSession, Connection> bySession = new ConcurrentHashMap<>();
    private final Set<String> disconnected = ConcurrentHashMap.newKeySet();

    public boolean register(String roomCode, long playerId, WebSocketSession session) {
        remove(session);
        WebSocketSession safeSession = new ConcurrentWebSocketSessionDecorator(session, 5000, 1024 * 1024);
        Connection connection = new Connection(roomCode, playerId, session, safeSession);
        Connection replaced = byRoom.computeIfAbsent(roomCode, ignored -> new ConcurrentHashMap<>()).put(playerId, connection);
        if (replaced != null) {
            bySession.remove(replaced.originalSession());
            bySession.remove(replaced.session());
            closeConnection(replaced);
        }
        bySession.put(session, connection);
        bySession.put(safeSession, connection);
        return disconnected.remove(key(roomCode, playerId));
    }
    public Connection get(WebSocketSession session) { return bySession.get(session); }
    public Connection get(String roomCode, long playerId) {
        Map<Long, Connection> room = byRoom.get(roomCode);
        return room == null ? null : room.get(playerId);
    }
    public Collection<Connection> getRoomConnections(String roomCode) {
        Map<Long, Connection> room = byRoom.get(roomCode);
        return room == null ? List.of() : List.copyOf(room.values());
    }
    public Connection remove(WebSocketSession session) {
        Connection connection = bySession.remove(session);
        if (connection == null) return null;
        if (byRoom.getOrDefault(connection.roomCode(), Map.of()).get(connection.playerId()) != connection) return connection;
        bySession.remove(connection.originalSession());
        bySession.remove(connection.session());
        Map<Long, Connection> room = byRoom.get(connection.roomCode());
        if (room != null) {
            boolean removed = room.remove(connection.playerId(), connection);
            if (removed) disconnected.add(key(connection.roomCode(), connection.playerId()));
            if (room.isEmpty()) byRoom.remove(connection.roomCode(), room);
        }
        return connection;
    }
    public void removePlayer(String roomCode, PlayerId playerId) {
        long numericPlayerId = playerId.value();
        Map<Long, Connection> room = byRoom.get(roomCode);
        if (room == null) return;
        Connection c = room.remove(numericPlayerId);
        disconnected.remove(key(roomCode, numericPlayerId));
        if (c != null) { bySession.remove(c.originalSession()); bySession.remove(c.session()); closeConnection(c); }
        if (room.isEmpty()) byRoom.remove(roomCode, room);
    }
    public void removeRoom(String roomCode) {
        disconnected.removeIf(key -> key.startsWith(roomCode + ":"));
        Map<Long, Connection> room = byRoom.remove(roomCode);
        if (room != null) room.values().forEach(c -> {
            bySession.remove(c.originalSession());
            bySession.remove(c.session());
            closeConnection(c);
        });
    }
    private void closeConnection(Connection connection) {
        if (connection == null) return;
        try {
            if (connection.originalSession().isOpen()) connection.originalSession().close();
        } catch (java.io.IOException ignored) {
            // A closed or unreachable socket needs no further cleanup.
        }
    }
    private static String key(String roomCode, long playerId) { return roomCode + ":" + playerId; }
}
