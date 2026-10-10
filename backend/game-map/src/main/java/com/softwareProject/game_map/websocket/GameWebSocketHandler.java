package com.softwareProject.game_map.websocket;

import com.softwareProject.game_map.model.*;
import com.softwareProject.game_map.service.LocationVisibilityService;
import com.softwareProject.game_map.service.PowerupsService;
import com.softwareProject.game_map.service.RoomManager;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;
import com.softwareProject.game_map.service.TeamService;
import com.softwareProject.game_map.model.WebSocketMessage;


@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final RoomManager roomManager;
    private final LocationVisibilityService visibilityService;
    private static final double METERS_PER_DEGREE_LAT = 111320.0;
    private final TeamService teamService;
    private final PowerupsService powerupsService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public GameWebSocketHandler(RoomManager roomManager,LocationVisibilityService visibilityService, TeamService teamService,  PowerupsService powerupsService) {
        this.roomManager = roomManager;
        this.visibilityService = visibilityService;
        this.teamService = teamService;
        this.powerupsService = powerupsService;
    }



    private static class PlayerLocationData{
        private long playerId;
        private double lat;
        private double lng;
        private double accuracy;
        private boolean approximate; //whether or not vicinity is selected visibility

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


        Room room = roomManager.getRoom(roomCode);
        if (room == null) return;

        PlayerSession senderSession = room.getSessionsToPlayerSessions().get(session);

        if (senderSession == null) {
            return;
        }

        long senderId = senderSession.getPlayer().getId();

        JsonNode json = objectMapper.readTree(message.getPayload());
        String type = json.get("type").asText();

        switch (type) {
            //Recieve a location update from a player
            case "PLAYER_LOCATION":
                JsonNode dataNode = json.get("data");
                PlayerLocationData data = objectMapper.treeToValue(dataNode, PlayerLocationData.class);
                data.setPlayerId(senderId); //ignore client supplied id and set to session id - prevents malicious id faking
                if (!Double.isFinite(data.getLat()) || !Double.isFinite(data.getLng()) || !Double.isFinite(data.getAccuracy()) || data.getLat() < -90 || data.getLat() > 90 || data.getLng() < -180 || data.getLng() > 180) break;

                //for every player in the session,check if that player
                // is allowed to see the player we just recieved the location data from
                for (PlayerSession playerSession : room.getSessions().values()){
                    Player viewer = playerSession.getPlayer();
                    //if the visibility service determines that this player is allowed to see the player we
                    // recieved location update from, send the data to that player's session
                    if (visibilityService.canSeePlayer(viewer, senderSession.getPlayer(), room.getSettings() )){

                        LocationVisibility roomVisibility = room.getSettings().getLocationVisibility();

                        if (roomVisibility != LocationVisibility.VICINITY){
                            Map<String, Object> response = new HashMap<>();
                            response.put("type", "PLAYER_LOCATION");
                            response.put("data", data);
                            sendToPlayer(roomCode, viewer.getId(), new TextMessage(objectMapper.writeValueAsString(response)));
                        } else { //vicinity visibility selected

                           PlayerLocationData approximate = approximateLocation(data, room.getSettings().getLocationAccuracy());

                            Map<String, Object> response = new HashMap<>();
                            response.put("type", "PLAYER_LOCATION");
                            response.put("data", approximate);

                            String responseJson = objectMapper.writeValueAsString(response);

                            sendToPlayer(
                                    roomCode,
                                    viewer.getId(),
                                    new TextMessage(responseJson)
                            );
                        }

                    }
                }
                break;
            case "CREATE_TEAM": {
                //Get team name from websocket message
                JsonNode teamData = json.get("data");
                String teamName = teamData.get("name").asText();

                // host only creates teams
                if (room.getHost().getId() != senderId) {
                    throw new IllegalArgumentException("Host can only create teams.");
                }
                teamService.createTeam(room, teamName); // create and add team
                // Notifying players of room state changes
                WebSocketMessage lobbyUpdate = new WebSocketMessage("LOBBY_UPDATE", room);
                String lobbyJson = objectMapper.writeValueAsString(lobbyUpdate);
                broadcastToRoom(roomCode, new TextMessage(lobbyJson)); // send to players
                break;
            }
            case "JOIN_TEAM":
                // Hosts can assign any player; other players can only choose for themselves.
                JsonNode teamData = json.get("data");
                long teamId = teamData.get("teamId").asLong();
                long targetPlayerId = teamData.has("playerId") ? teamData.get("playerId").asLong() : senderId;
                if (targetPlayerId != senderId && room.getHost().getId() != senderId) {
                    throw new IllegalArgumentException("Only the host can assign other players.");
                }
                teamService.assignPlayer(room, targetPlayerId, teamId);

                WebSocketMessage lobbyUpdate = new WebSocketMessage("LOBBY_UPDATE",room); // notify players
                String lobbyJson = objectMapper.writeValueAsString(lobbyUpdate);
                broadcastToRoom(roomCode, new TextMessage(lobbyJson)); // broadcast to all connections
                break;
            case "GAME_START": {
                if (room.getHost().getId() != senderId) break;
                roomManager.startGame(roomCode, senderId);
                Map<String, Object> started = new HashMap<>();
                started.put("type", "GAME_START");
                started.put("from", senderId);
                started.put("settings", room.getSettings());
                broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(started)));
                break;
            }
            case "PLAYER_LEFT": {
                roomManager.leaveRoom(roomCode, senderId);
                Map<String, Object> left = new HashMap<>();
                left.put("type", "PLAYER_LEFT");
                left.put("playerId", senderId);
                broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(left)));
                Room remaining = roomManager.getRoom(roomCode);
                if (remaining != null) {
                    WebSocketMessage update = new WebSocketMessage("LOBBY_UPDATE", remaining);
                    broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(update)));
                }
                break;
            }
            case "USE_POWERUP": {
                if (!room.isStarted()){
                    return;
                }
                JsonNode powerupInfo = json.get("data");
                powerupsService.attemptUsePowerup(senderId, roomCode, powerupInfo);
                break;
            }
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

        //TODO Will require actual secure authentication later
        // Currently a client could technically fake the id
        long playerId = Long.parseLong(parts[3]);

        Room room = roomManager.getRoom(roomCode);
        if (room == null) return;

        Player player = room.getPlayer(playerId);
        if (player == null) return;

        //Debug statement
        System.out.println("Room Code :  " + roomCode + "\n Player ID: " + playerId);

        PlayerSession playerSession = new PlayerSession(player, session);
        room.getSessions().put(playerId, playerSession);
        room.getSessionsToPlayerSessions().put(session, playerSession);
    }

    public void afterConnectionClosed(WebSocketSession session) throws Exception {
        String path = session.getUri().getPath();
        String[] parts = path.split("/");

        String roomCode = parts[2];
        Room room = roomManager.getRoom(roomCode);

        if (room != null) {
            Long playerId = room.getSessionsToPlayerSessions().get(session).getPlayer().getId();
            room.getSessions().remove(playerId);
            room.getSessionsToPlayerSessions().remove(session);
        }
    }

    public void broadcastToRoom(String roomCode, TextMessage message) throws Exception {

        Room room = roomManager.getRoom(roomCode);
        if (room == null) return;

        for (PlayerSession client : room.getSessions().values()) {
            if (client.getSession().isOpen()) {
                client.getSession().sendMessage(message);
            }
        }
    }
    public void sendToPlayer(String roomCode, long playerId, TextMessage message) throws Exception {
        Room room = roomManager.getRoom(roomCode);

        if (room == null) return;

        PlayerSession client = room.getSessions().get(playerId);

        if (client != null && client.getSession().isOpen()) {
            sendMessage(client, message);
        }
    }
    private void sendMessage(PlayerSession client, TextMessage message) throws Exception {
        synchronized (client.getSession()) {
            if (client.getSession().isOpen()) {
                client.getSession().sendMessage(message);
            }
        }
    }
    private PlayerLocationData approximateLocation(PlayerLocationData original, double radiusMeters) {

        PlayerLocationData approximate = new PlayerLocationData();

        approximate.setPlayerId(original.getPlayerId());

        // Pick a random point within the configured radius
        double angle = Math.random() * 2 * Math.PI;
        double distance = Math.sqrt(Math.random()) * radiusMeters;

        // Convert the random distance from metres to latitude/longitude
        double latOffset = distance * Math.cos(angle) / METERS_PER_DEGREE_LAT;

        double metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(original.getLat()));

        double lngOffset = distance * Math.sin(angle) / metersPerDegreeLng;

        approximate.setLat(original.getLat() + latOffset);
        approximate.setLng(original.getLng() + lngOffset);

        // Tell the frontend the radius of the possible area
        approximate.setAccuracy(radiusMeters);
        approximate.setApproximate(true);

        return approximate;
    }
}

