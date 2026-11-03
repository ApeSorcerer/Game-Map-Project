package com.softwareProject.game_map.websocket;

import com.softwareProject.game_map.model.*;
import com.softwareProject.game_map.service.*;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.CloseStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;

import com.softwareProject.game_map.model.WebSocketMessage;


@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final RoomManager roomManager;
    private final LocationVisibilityService visibilityService;
    private final TeamService teamService;
    private final PowerupsService powerupsService;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final WebSocketMessageService webSocketMessageService;
    private final WebSocketSessionManager webSocketSessionManager;

    public GameWebSocketHandler(RoomManager roomManager,LocationVisibilityService visibilityService, TeamService teamService,
                                PowerupsService powerupsService, WebSocketMessageService webSocketMessageService,WebSocketSessionManager webSocketSessionManager) {
        this.roomManager = roomManager;
        this.visibilityService = visibilityService;
        this.teamService = teamService;
        this.powerupsService = powerupsService;
        this.webSocketMessageService = webSocketMessageService;
        this.webSocketSessionManager = webSocketSessionManager;
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {

        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        String roomCode = parts[2];


        Room room = roomManager.getRoom(roomCode);
        if (room == null) return;

        PlayerSession senderSession = webSocketSessionManager.getSession(session);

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
                if (!visibilityService.isValidLocation(data.getLat(), data.getLng(), data.getAccuracy())) {
                    break;
                }

                //for every player in the session,check if that player
                // is allowed to see the player we just recieved the location data from
                for (PlayerSession playerSession : webSocketSessionManager.getRoomSessions(roomCode)){
                    Player viewer = playerSession.getPlayer();
                    //if the visibility service determines that this player is allowed to see the player we
                    // recieved location update from, send the data to that player's session
                    if (visibilityService.canSeePlayer(viewer, senderSession.getPlayer(), room.getSettings())){

                        PlayerLocationData visibleLocation = visibilityService.getVisibleLocation(data,room.getSettings());
                            Map<String, Object> response = new HashMap<>();
                            response.put("type", "PLAYER_LOCATION");
                            response.put("data", visibleLocation);
                            webSocketMessageService.sendToPlayer(roomCode, viewer.getId(), new TextMessage(objectMapper.writeValueAsString(response)));
                    }
                }
                break;
            case "CREATE_TEAM": {
                JsonNode teamData = json.get("data");
                String teamName = teamData.get("name").asText();

                teamService.createTeam(room, senderId, teamName);
                webSocketMessageService.broadcastLobbyUpdate(roomCode,room);
                break;
            }
            case "JOIN_TEAM": {
                // Hosts can assign any player; other players can only choose for themselves.
                JsonNode teamData = json.get("data");
                long teamId = teamData.get("teamId").asLong();
                long targetPlayerId = teamData.has("playerId") ? teamData.get("playerId").asLong() : senderId;
                teamService.assignPlayer(room, senderId, targetPlayerId, teamId);

                webSocketMessageService.broadcastLobbyUpdate(roomCode,room);
                break;
            }
            case "GAME_START": {
                roomManager.startGame(roomCode, senderId);
                Map<String, Object> started = new HashMap<>();
                started.put("type", "GAME_START");
                started.put("from", senderId);
                started.put("settings", room.getSettings());
                webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(started)));
                break;
            }
            case "PLAYER_LEFT": {
                roomManager.leaveRoom(roomCode, senderId);
                Map<String, Object> left = new HashMap<>();
                left.put("type", "PLAYER_LEFT");
                left.put("playerId", senderId);
                webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(left)));
                Room remaining = roomManager.getRoom(roomCode);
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

        webSocketSessionManager.addSession(roomCode,player,session);
    }
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        String path = session.getUri().getPath();
        String[] parts = path.split("/");

        String roomCode = parts[2];
        webSocketSessionManager.removeSession(roomCode, session);
    }
}

