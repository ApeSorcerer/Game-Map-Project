package com.softwareProject.game_map.websocket;

import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.RoomCode;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class WebSocketSessionManager {
    private final Map<String, Map<Long,PlayerSession>> sessions = new ConcurrentHashMap<>();
    private final Map<WebSocketSession,PlayerSession> connections = new ConcurrentHashMap<>();

    public void addSession(String roomCode, Player player, WebSocketSession session){
        PlayerSession playerSession = new PlayerSession(player,session);
        sessions.computeIfAbsent(roomCode, code -> new ConcurrentHashMap<>()).put(player.getId(),playerSession);
        connections.put(session,playerSession);
    }
    public PlayerSession getSession(WebSocketSession session){
        return connections.get(session);
    }
    public PlayerSession getPlayerSession(String roomCode, long playerId){
        Map<Long, PlayerSession> roomSessions = sessions.get(roomCode);
        return roomSessions == null ? null : roomSessions.get(playerId);
    }
    public Collection<PlayerSession> getRoomSessions(String roomCode){
        Map<Long, PlayerSession> roomSessions= sessions.get(roomCode);
        return roomSessions == null ? java.util.List.of() : java.util.List.copyOf(roomSessions.values());
    }
    public void removeSession(String roomCode, WebSocketSession session){
        PlayerSession playerSession = connections.remove(session);
        if (playerSession == null) return;

        Map<Long, PlayerSession> roomSessions = sessions.get(roomCode);
        if (roomSessions == null) return;
        roomSessions.remove(playerSession.getPlayer().getId(),playerSession);

        if (roomSessions.isEmpty()){
            sessions.remove(roomCode,roomSessions);
        }
    }
}
