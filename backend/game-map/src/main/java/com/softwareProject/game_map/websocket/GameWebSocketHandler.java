package com.softwareProject.game_map.websocket;

import com.softwareProject.game_map.model.*;
import com.softwareProject.game_map.model.storm.StormStatus;
import com.softwareProject.game_map.service.*;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;

import com.softwareProject.game_map.model.WebSocketMessage;


@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final RoomManager roomManager;
    private final LocationVisibilityService visibilityService;
    private static final double METERS_PER_DEGREE_LAT = 111320.0;
    private final TeamService teamService;
    private final PowerupsService powerupsService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final WebSocketMessageService webSocketMessageService;
    private final RoomConnectionRegistry connections;
    private final StormService stormService;

    public GameWebSocketHandler(RoomManager roomManager,LocationVisibilityService visibilityService, TeamService teamService,
                                PowerupsService powerupsService, WebSocketMessageService webSocketMessageService,
                                RoomConnectionRegistry connections, StormService stormService) {
        this.roomManager = roomManager;
        this.visibilityService = visibilityService;
        this.teamService = teamService;
        this.powerupsService = powerupsService;
        this.webSocketMessageService = webSocketMessageService;
        this.connections = connections;
        this.stormService = stormService;
    }



    private static class PlayerLocationData{
        private long playerId;
        private double lat;
        private double lng;
        private double accuracy;
        private boolean approximate; //whether or not vicinity is selected visibility
        private boolean inStorm; //caught by the storm, so revealed exactly to everyone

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
        public boolean getInStorm() {
            return inStorm;
        }
        public void setInStorm(boolean inStorm) {
            this.inStorm = inStorm;
        }
    }
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {

        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        String roomCode = parts[2];


        Room room = roomManager.getRoom(roomCode);
        if (room == null) return;

        RoomConnectionRegistry.Connection senderSession = connections.get(session);

        if (senderSession == null) {
            return;
        }

        long senderId = senderSession.playerId();
        Player sender = room.getPlayer(senderId);
        if (sender == null || !roomCode.equals(senderSession.roomCode())) return;

        JsonNode json = objectMapper.readTree(message.getPayload());
        String type = json.get("type").asText();

        switch (type) {
            //Recieve a location update from a player
            case "PLAYER_LOCATION":
                JsonNode dataNode = json.get("data");
                PlayerLocationData data = objectMapper.treeToValue(dataNode, PlayerLocationData.class);
                data.setPlayerId(senderId); //ignore client supplied id and set to session id - prevents malicious id faking
                if (!Double.isFinite(data.getLat()) || !Double.isFinite(data.getLng()) || !Double.isFinite(data.getAccuracy()) || data.getLat() < -90 || data.getLat() > 90 || data.getLng() < -180 || data.getLng() > 180) break;
                data.setApproximate(false);
                // the storm's penalty: anyone caught in it is shown exactly to everyone, whatever the visibility setting
                StormStatus storm = stormService.statusOf(room, new GeoPoint(data.getLat(), data.getLng()), data.getAccuracy());
                data.setInStorm(storm != null && storm.inStorm());
                // the sender's own way to safety; before the reveal below, which ends this case
                if (storm != null) stormService.sendStatus(roomCode, senderId, storm);
                if (data.getInStorm()) {
                    Map<String, Object> revealed = new HashMap<>();
                    revealed.put("type", "PLAYER_LOCATION");
                    revealed.put("data", data);
                    webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(revealed)));
                    break;
                }

                //for every player in the session,check if that player
                // is allowed to see the player we just recieved the location data from
                for (RoomConnectionRegistry.Connection playerSession : connections.getRoomConnections(roomCode)){
                    Player viewer = room.getPlayer(playerSession.playerId());
                    if (viewer == null) continue;
                    //if the visibility service determines that this player is allowed to see the player we
                    // recieved location update from, send the data to that player's session
                    if (visibilityService.canSeePlayer(roomCode, viewer, sender, room.getSettings() )){

                        LocationVisibility roomVisibility = room.getSettings().getLocationVisibility();

                        if (roomVisibility != LocationVisibility.VICINITY){
                            Map<String, Object> response = new HashMap<>();
                            response.put("type", "PLAYER_LOCATION");
                            response.put("data", data);
                            webSocketMessageService.sendToPlayer(roomCode, viewer.getId(), new TextMessage(objectMapper.writeValueAsString(response)));
                        } else { //vicinity visibility selected

                           PlayerLocationData approximate = approximateLocation(data, room.getSettings().getLocationAccuracy());

                            Map<String, Object> response = new HashMap<>();
                            response.put("type", "PLAYER_LOCATION");
                            response.put("data", approximate);

                            String responseJson = objectMapper.writeValueAsString(response);

                            webSocketMessageService.sendToPlayer(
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
                teamService.createTeam(roomCode, senderId, teamName);
                room = roomManager.getRoom(roomCode);
                // Notifying players of room state changes
                WebSocketMessage lobbyUpdate = new WebSocketMessage("LOBBY_UPDATE", room);
                String lobbyJson = objectMapper.writeValueAsString(lobbyUpdate);
                webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(lobbyJson)); // send to players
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
                if (targetPlayerId == senderId && room.getHost().getId() != senderId
                        && (room.getSettings() == null || !room.getSettings().isPlayersChooseTeams())) {
                    throw new IllegalArgumentException("Players cannot choose their own teams in this game.");
                }
                teamService.assignPlayer(roomCode, targetPlayerId, teamId);
                room = roomManager.getRoom(roomCode);

                WebSocketMessage lobbyUpdate = new WebSocketMessage("LOBBY_UPDATE",room); // notify players
                String lobbyJson = objectMapper.writeValueAsString(lobbyUpdate);
                webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(lobbyJson)); // broadcast to all connections
                break;
            case "GAME_START": {
                if (room.getHost().getId() != senderId) break;
                roomManager.startGame(roomCode, senderId);
                room = roomManager.getRoom(roomCode);
                Map<String, Object> started = new HashMap<>();
                started.put("type", "GAME_START");
                started.put("from", senderId);
                started.put("settings", room.getSettings());
                webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(started)));
                stormService.onGameStarted(room);
                break;
            }
            case "PLAYER_LEFT": {
                roomManager.leaveRoom(roomCode, senderId);
                Map<String, Object> left = new HashMap<>();
                left.put("type", "PLAYER_LEFT");
                left.put("playerId", senderId);
                webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(left)));
                Room remaining = roomManager.getRoom(roomCode);
                if (remaining == null) stormService.stop(roomCode);
                if (remaining != null) {
                    WebSocketMessage update = new WebSocketMessage("LOBBY_UPDATE", remaining);
                    webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(update)));
                }
                break;
            }
            case "USE_POWERUP": {
                if (!room.isStarted()){
                    Map<String, Object> response = new HashMap<>();
                    response.put("type", "POWERUP_RESULT");
                    response.put("success", false);
                    try {
                        webSocketMessageService.sendToPlayer(roomCode, senderId, new TextMessage(objectMapper.writeValueAsString(response)));
                    } catch (Exception e) {
                        throw new IllegalStateException("Game has not started yet", e);
                    }
                    return;
                }
                JsonNode powerupInfo = json.get("data");
                try {
                    powerupsService.attemptUsePowerup(senderId, roomCode, powerupInfo);
                } catch (IllegalArgumentException | IllegalStateException e) {
                    Map<String, Object> response = new HashMap<>();
                    response.put("type", "POWERUP_RESULT");
                    response.put("success", false);
                    response.put("message", e.getMessage());
                    webSocketMessageService.sendToPlayer(
                            roomCode,
                            senderId,
                            new TextMessage(objectMapper.writeValueAsString(response))
                    );
                }
                break;
            }
            case "STORM_STATE":
            case "STORM_STATUS":
                // only the server announces the storm and judges who is in it; relaying these would let a client fake them
                break;
            default:
                webSocketMessageService.broadcastToRoom(roomCode, message);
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

        connections.register(roomCode, playerId, session);
        stormService.onPlayerConnected(room, playerId);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, org.springframework.web.socket.CloseStatus status) throws Exception {
        connections.remove(session);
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

