package com.softwareProject.game_map.websocket;

import com.softwareProject.game_map.model.Player;
import com.softwareProject.game_map.model.PlayerSession;
import com.softwareProject.game_map.model.Room;
import com.softwareProject.game_map.service.LocationVisibilityService;
import com.softwareProject.game_map.service.RoomManager;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final RoomManager roomManager;
    private final LocationVisibilityService visibilityService;

    //changed map of room code to list of player sessions
    // to map of room code to map of player ids to player session
    private final Map<String, Map<Long, PlayerSession > > rooms = new HashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public GameWebSocketHandler(RoomManager roomManager,LocationVisibilityService visibilityService) {
        this.roomManager = roomManager;
        this.visibilityService = visibilityService;
    }



    private static class PlayerLocationData{
        private long playerId;
        private double lat;
        private double lng;
        private double accuracy;
        private boolean approximate;

        public long getPlayerId() {
            return playerId;
        }
        public void setPlayerId(long playerId) {
            this.playerId = playerId;
        }
        public double getLat() {
            return lat;
        }
        public void setLat(double lat) {
            this.lat = lat;
        }
        public double getLng() {
            return lng;
        }
        public void setLng(double lng) {
            this.lng = lng;
        }
        public double getAccuracy() {
            return accuracy;
        }
        public void setAccuracy(double accuracy) {
            this.accuracy = accuracy;
        }
        public boolean getApproximate() {
            return approximate;
        }
        public void setApproximate(boolean approximate) {
            this.approximate = approximate;
        }
    }
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {

        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        String roomCode = parts[2];

        JsonNode json = objectMapper.readTree(message.getPayload());
        String type = json.get("type").asText();

        switch (type) {
            //Recieve a location update from a player
            case "PLAYER_LOCATION":
                JsonNode dataNode = json.get("data");
                Room room = roomManager.getRoom(roomCode);

                PlayerLocationData data = objectMapper.treeToValue(dataNode, PlayerLocationData.class);

                //for every player in the session,check if that player
                // is allowed to see the player we just recieved the location data from
                for (PlayerSession playerSession : rooms.get(roomCode).values()){
                    Player viewer = playerSession.getPlayer();

                    //if the visibility service determines that this player is allowed to see the player we
                    // recieved location update from, send the data to that player's session
                    if (visibilityService.canSeePlayer(viewer, room.getPlayer(data.getPlayerId() ), room.getSettings() )){
                        sendToPlayer(roomCode, viewer.getId(), message);
                    }
                }
                break;
            default:
                broadcastToRoom(roomCode, message);
                break;
        }
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        String roomCode = parts[2];
        long playerId = Long.parseLong(parts[3]);
        System.out.println("Room Code :  " + roomCode + "\n Player ID: " + playerId);
        if (!rooms.containsKey(roomCode)) {
            rooms.put(roomCode, new HashMap<>());
        }
        Room room = roomManager.getRoom(roomCode);
        Player player = room.getPlayer(playerId);
        PlayerSession playerSession = new PlayerSession(player, session);
        rooms.get(roomCode).put(playerId, playerSession);
    }

    public void afterConnectionClosed(WebSocketSession session) throws Exception {
    }

    public void broadcastToRoom(String roomCode, TextMessage message) throws Exception {
        Map<Long, PlayerSession> clients = rooms.get(roomCode);

        if (clients == null) {
            return;
        }
        for (PlayerSession client : clients.values()) {
            if (client.getSession().isOpen()) {
                client.getSession().sendMessage(message);
            }
        }
    }
    public void sendToPlayer(String roomCode, long playerId, TextMessage message) throws Exception {
        Map<Long, PlayerSession> clients = rooms.get(roomCode);

        if (clients == null) {
            return;
        }

        PlayerSession client = clients.get(playerId);

        if (client != null && client.getSession().isOpen()) {
            client.getSession().sendMessage(message);
        }
    }
}

