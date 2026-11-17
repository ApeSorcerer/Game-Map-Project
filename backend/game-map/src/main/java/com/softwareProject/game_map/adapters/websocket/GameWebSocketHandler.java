package com.softwareProject.game_map.adapters.websocket;

import com.softwareProject.game_map.application.LocationVisibilityService;
import com.softwareProject.game_map.application.PowerupsService;
import com.softwareProject.game_map.application.RoomManager;
import com.softwareProject.game_map.application.RoomNotFoundException;
import com.softwareProject.game_map.application.TeamService;
import com.softwareProject.game_map.application.commands.UsePowerupCommand;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.PlayerLocationData;
import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.TeamId;
import com.softwareProject.game_map.domain.model.GameStatus;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.storm.StormPlan;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.CloseStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;
import java.util.HashMap;
import java.util.Map;


@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final RoomManager roomManager;
    private final LocationVisibilityService visibilityService;
    private final TeamService teamService;
    private final PowerupsService powerupsService;
    private final ObjectMapper objectMapper;
    private final WebSocketMessageService webSocketMessageService;
    private final RoomConnectionRegistry connections;

    public GameWebSocketHandler(RoomManager roomManager,LocationVisibilityService visibilityService, TeamService teamService,
                                PowerupsService powerupsService, WebSocketMessageService webSocketMessageService,
                                RoomConnectionRegistry connections, ObjectMapper objectMapper) {
        this.roomManager = roomManager;
        this.visibilityService = visibilityService;
        this.teamService = teamService;
        this.powerupsService = powerupsService;
        this.webSocketMessageService = webSocketMessageService;
        this.connections = connections;
        this.objectMapper = objectMapper;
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

        PlayerId senderId = new PlayerId(senderSession.playerId());
        Player sender = room.getPlayer(senderId);
        if (sender == null || !roomCode.equals(senderSession.roomCode())) return;

        JsonNode json = objectMapper.readTree(message.getPayload());
        String type = json.get("type").asText();

        if (room.getStatus() == GameStatus.FINISHED
                && !"PLAYER_LEFT".equals(type)) {
            sendFailure(roomCode, senderId, "GAME_ACTION_RESULT", "The game has finished");
            return;
        }

        switch (type) {
            //Recieve a location update from a player
            case "PLAYER_LOCATION":
                JsonNode dataNode = json.get("data");
                PlayerLocationData data = objectMapper.treeToValue(dataNode, PlayerLocationData.class);
                data.setPlayerId(senderId); //ignore client supplied id and set to session id - prevents malicious id faking
                if (!visibilityService.isValidLocation(data.getLat(), data.getLng(), data.getAccuracy())) {
                    break;
                }
                StormPlan plan = room.stormPlan();
                long now = System.currentTimeMillis();
                boolean inStorm = plan != null && plan.isInStorm(room.getSettings().getBoundary(),
                        new GeoPoint(data.getLat(), data.getLng()), data.getAccuracy(), now);
                data.setInStorm(inStorm);

                //for every player in the session,check if that player
                // is allowed to see the player we just recieved the location data from
                for (RoomConnectionRegistry.Connection playerSession : connections.getRoomConnections(roomCode)){
                    Player viewer = room.getPlayer(new PlayerId(playerSession.playerId()));
                    if (viewer == null) continue;
                    //if the visibility service determines that this player is allowed to see the player we
                    // recieved location update from, send the data to that player's session
                    if (inStorm || visibilityService.canSeePlayer(roomCode, viewer, sender, room.getSettings() )){
                        PlayerLocationData visibleLocation = visibilityService.getVisibleLocation(
                                data, room.getSettings(), inStorm || visibilityService.shouldRevealExactLocation(roomCode, viewer, sender));
                            Map<String, Object> response = new HashMap<>();
                            response.put("type", "PLAYER_LOCATION");
                            response.put("data", visibleLocation);
                            webSocketMessageService.sendToPlayer(roomCode, viewer.getId().value(), new TextMessage(objectMapper.writeValueAsString(response)));
                    }
                }
                if (plan != null) {
                    Map<String, Object> stormStatus = new HashMap<>();
                    stormStatus.put("type", "STORM_STATUS");
                    stormStatus.put("data", Map.of("inStorm", inStorm));
                    webSocketMessageService.sendToPlayer(roomCode, senderId.value(), new TextMessage(objectMapper.writeValueAsString(stormStatus)));
                }
                break;
            case "CREATE_TEAM": {
                JsonNode teamData = json.get("data");
                String teamName = teamData.get("name").asText();

                teamService.createTeam(roomCode, senderId, teamName);
                room = roomManager.getRoom(roomCode);
                // Notifying players of room state changes
                webSocketMessageService.broadcastLobbyUpdate(roomCode, room);
                break;
            }
            case "JOIN_TEAM": {
                // Hosts can assign any player; other players can only choose for themselves.
                JsonNode teamData = json.get("data");
                TeamId teamId = new TeamId(teamData.get("teamId").asLong());
                PlayerId targetPlayerId = teamData.has("playerId")
                        ? new PlayerId(teamData.get("playerId").asLong())
                        : senderId;
                teamService.assignPlayer(roomCode, senderId, targetPlayerId, teamId);
                room = roomManager.getRoom(roomCode);

                webSocketMessageService.broadcastLobbyUpdate(roomCode,room);
                break;
            }
            case "GAME_START": {
                roomManager.startGame(roomCode, senderId);
                Map<String, Object> started = new HashMap<>();
                started.put("type", "GAME_START");
                started.put("from", senderId.value());
                started.put("settings", room.getSettings());
                webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(started)));
                // reload so the storm seed set by startGame is there
                sendStormPlan(roomCode, roomManager.getRoom(roomCode), null);
                break;
            }
            case "END_GAME": {
                try {
                    roomManager.endGame(roomCode, senderId);
                } catch (IllegalArgumentException | IllegalStateException | RoomNotFoundException e) {
                    sendFailure(roomCode, senderId, "GAME_END_RESULT", e.getMessage());
                }
                break;
            }
            case "GAME_END": {
                sendFailure(roomCode, senderId, "GAME_ACTION_RESULT", "GAME_END is a server event");
                break;
            }
            case "PLAYER_LEFT": {
                roomManager.leaveRoom(roomCode, senderId);
                Map<String, Object> left = new HashMap<>();
                left.put("type", "PLAYER_LEFT");
                left.put("playerId", senderId.value());
                webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(left)));
                break;
            }

            case "POWERUP_VISIBILITY_READY": {
                powerupsService.visibilityReady(roomCode, senderId);
                break;
            }

            case "USE_POWERUP": {
                JsonNode powerupInfo = json.get("data");

                Powerup powerup = null;

                try {
                    if (powerupInfo != null && powerupInfo.hasNonNull("powerupType")) {
                        powerup = Powerup.valueOf(
                                powerupInfo.get("powerupType").asText()
                        );
                    }
                } catch (IllegalArgumentException e) {
                    // Invalid powerup type
                }

                if (powerup == null) {
                    Map<String, Object> response = new HashMap<>();
                    response.put("type", "POWERUP_RESULT");
                    response.put("success", false);
                    response.put("message", "Invalid or missing powerup type");

                    webSocketMessageService.sendToPlayer(
                            roomCode,
                            senderId.value(),
                            new TextMessage(objectMapper.writeValueAsString(response))
                    );
                    return;
                }

                try {
                    PlayerId targetPlayerId = powerupInfo != null && powerupInfo.hasNonNull("targetPlayerId")
                            ? new PlayerId(powerupInfo.get("targetPlayerId").asLong())
                            : null;
                    UsePowerupCommand command = new UsePowerupCommand(roomCode, senderId, powerup, targetPlayerId);
                    powerupsService.usePowerup(command);
                } catch (IllegalArgumentException | IllegalStateException e) {
                    Map<String, Object> response = new HashMap<>();
                    response.put("type", "POWERUP_RESULT");
                    response.put("success", false);
                    response.put("powerUpType", powerup.name());
                    response.put("message", e.getMessage());

                    webSocketMessageService.sendToPlayer(
                            roomCode,
                            senderId.value(),
                            new TextMessage(objectMapper.writeValueAsString(response))
                    );
                }

                break;
            }
            case "STORM_PLAN", "STORM_STATUS":
                break; // server-only messages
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
        PlayerId playerId = new PlayerId(Long.parseLong(parts[3]));

        Room room = roomManager.getRoom(roomCode);
        if (room == null) return;

        Player player = room.getPlayer(playerId);
        if (player == null) return;

        //Debug statement
        System.out.println("Room Code :  " + roomCode + "\n Player ID: " + playerId);

        connections.register(roomCode, playerId.value(), session);
        powerupsService.sendCurrentState(roomCode, playerId);
        sendStormPlan(roomCode, room, playerId);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        connections.remove(session);
    }

    // playerId null sends to the whole room
    private void sendStormPlan(String roomCode, Room room, PlayerId playerId) throws Exception {
        StormPlan plan = room == null ? null : room.stormPlan();
        if (plan == null) return;
        ObjectNode data = objectMapper.valueToTree(plan);
        data.put("serverTime", System.currentTimeMillis());
        Map<String, Object> response = new HashMap<>();
        response.put("type", "STORM_PLAN");
        response.put("data", data);
        TextMessage text = new TextMessage(objectMapper.writeValueAsString(response));
        if (playerId == null) {
            webSocketMessageService.broadcastToRoom(roomCode, text);
        } else {
            webSocketMessageService.sendToPlayer(roomCode, playerId.value(), text);
        }
    }

    private void sendFailure(String roomCode, PlayerId playerId, String type, String detail) throws Exception {
        Map<String, Object> response = new HashMap<>();
        response.put("type", type);
        response.put("success", false);
        response.put("message", detail);
        webSocketMessageService.sendToPlayer(roomCode, playerId.value(),
                new TextMessage(objectMapper.writeValueAsString(response)));
    }
}

