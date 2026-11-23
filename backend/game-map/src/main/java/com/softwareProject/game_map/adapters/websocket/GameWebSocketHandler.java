package com.softwareProject.game_map.adapters.websocket;

import com.softwareProject.game_map.application.LocationVisibilityService;
import com.softwareProject.game_map.application.PowerupsService;
import com.softwareProject.game_map.application.RoomManager;
import com.softwareProject.game_map.application.TeamService;
import com.softwareProject.game_map.application.commands.UsePowerupCommand;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.PlayerLocationData;
import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.TeamId;
import com.softwareProject.game_map.application.PlayerSessionTokenService;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.socket.CloseStatus;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.util.HashMap;
import java.util.Map;

/**
 * Real time websocket connections handled for game rooms
 * <p> Authenticates connecting players, processes incoming game events and coordinates updates for player locations, teams,
 * game state and powerups through application services</p>
 */
@Component
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final RoomManager roomManager;
    private final LocationVisibilityService visibilityService;
    private final TeamService teamService;
    private final PowerupsService powerupsService;
    private final ObjectMapper objectMapper;
    private final WebSocketMessageService webSocketMessageService;
    private final RoomConnectionRegistry connections;
    private final PlayerSessionTokenService tokenService;

    public GameWebSocketHandler(RoomManager roomManager,LocationVisibilityService visibilityService, TeamService teamService,
                                PowerupsService powerupsService, WebSocketMessageService webSocketMessageService,
                                RoomConnectionRegistry connections, ObjectMapper objectMapper,PlayerSessionTokenService tokenService) {
        this.roomManager = roomManager;
        this.visibilityService = visibilityService;
        this.teamService = teamService;
        this.powerupsService = powerupsService;
        this.webSocketMessageService = webSocketMessageService;
        this.connections = connections;
        this.objectMapper = objectMapper;
        this.tokenService = tokenService;
    }

    /**
     * Process incoming websocket message from connected player
     * <p>
     *     Authenticated connection identity used for process location updates, team operations, game starts and player leaving as well as powerup requests.
     *     Delegates business logic to application services and sends relevant updates to connected players.
     * </p>
     * @param session player's websocket session
     * @param message incoming text message
     * @throws Exception if message processing fails
     */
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
        if (json == null || !json.hasNonNull("type")) {
            return;
        }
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
                for (RoomConnectionRegistry.Connection playerSession : connections.getRoomConnections(roomCode)){
                    Player viewer = room.getPlayer(new PlayerId(playerSession.playerId()));
                    if (viewer == null) continue;
                    //if the visibility service determines that this player is allowed to see the player we
                    // recieved location update from, send the data to that player's session
                    if (visibilityService.canSeePlayer(roomCode, viewer, sender, room.getSettings() )){
                        PlayerLocationData visibleLocation = visibilityService.getVisibleLocation(
                                data, room.getSettings(), visibilityService.shouldRevealExactLocation(roomCode, viewer, sender));
                            Map<String, Object> response = new HashMap<>();
                            response.put("type", "PLAYER_LOCATION");
                            response.put("data", visibleLocation);
                            webSocketMessageService.sendToPlayer(roomCode, viewer.getId().value(), new TextMessage(objectMapper.writeValueAsString(response)));
                    }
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
            default:
                break;
        }
    }

    /**
     * Validates and registers a newly established websocket connection
     * <p>
     *     Checks the session token, room code and player identity
     *     Invalid conenctions are closed with policy violation status
     *     Valid connections are registered and receive current powerup state
     * </p>
     * @param session newly established websocket session
     * @throws Exception if connection processing fails
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        if(parts.length !=4){
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        String roomCode = parts[2];
        String token = org.springframework.web.util.UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams().getFirst("token");
        PlayerSessionTokenService.PlayerIdentity identity;

        try{
            identity = tokenService.validateToken(token);
        } catch (IllegalArgumentException e){
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        long requestedPlayerId;

        try{
            requestedPlayerId = Long.parseLong(parts[3]);
        } catch (NumberFormatException e){
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }
        if (!identity.roomCode().equals(roomCode) || identity.playerId() != requestedPlayerId) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        PlayerId playerId = new PlayerId(identity.playerId());
        Room room = roomManager.getRoom(roomCode);
        if (room == null || room.getPlayer(playerId) == null) {
            session.close(CloseStatus.POLICY_VIOLATION);
            return;
        }

        connections.register(roomCode, playerId.value(), session);
        powerupsService.sendCurrentState(roomCode, playerId);
    }

    /**
     * Removes a closed websocket connection from  the connection registry
     * @param session closed websocket session
     * @param status connections closing status
     * @throws Exception if connection cleanup fails
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        connections.remove(session);
    }
}

