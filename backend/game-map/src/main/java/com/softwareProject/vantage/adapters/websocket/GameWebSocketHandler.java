package com.softwareProject.vantage.adapters.websocket;

import com.softwareProject.vantage.application.LocationVisibilityService;
import com.softwareProject.vantage.application.PowerupsService;
import com.softwareProject.vantage.application.RoomManager;
import com.softwareProject.vantage.application.PlayerSessionTokenService;
import com.softwareProject.vantage.application.exceptions.RoomNotFoundException;
import com.softwareProject.vantage.application.TeamService;
import com.softwareProject.vantage.application.commands.UsePowerupCommand;
import com.softwareProject.vantage.domain.model.Player;
import com.softwareProject.vantage.domain.model.PlayerId;
import com.softwareProject.vantage.domain.model.PlayerLocationData;
import com.softwareProject.vantage.domain.model.Powerup;
import com.softwareProject.vantage.domain.model.Room;
import com.softwareProject.vantage.domain.model.TeamId;
import com.softwareProject.vantage.domain.model.GameStatus;
import com.softwareProject.vantage.domain.model.LocationVisibility;
import com.softwareProject.vantage.application.BoundaryAlertService;
import com.softwareProject.vantage.domain.model.GameBoundary;
import com.softwareProject.vantage.domain.model.GeoPoint;
import com.softwareProject.vantage.domain.model.PlayerBoundaryState;
import com.softwareProject.vantage.domain.model.storm.StormPlan;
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
/**
 * Handles real-time game room connections and events.
 * Authenticates each player before registering their socket and coordinates room updates through application services.
 */
public class GameWebSocketHandler extends TextWebSocketHandler {
    private final RoomManager roomManager;
    private final LocationVisibilityService visibilityService;
    private final TeamService teamService;
    private final PowerupsService powerupsService;
    private final ObjectMapper objectMapper;
    private final WebSocketMessageService webSocketMessageService;
    private final RoomConnectionRegistry connections;
    private final BoundaryAlertService boundaryAlerts;
    private final PlayerSessionTokenService tokenService;

    public GameWebSocketHandler(RoomManager roomManager,LocationVisibilityService visibilityService, TeamService teamService,
                                PowerupsService powerupsService, WebSocketMessageService webSocketMessageService,
                                RoomConnectionRegistry connections, ObjectMapper objectMapper,
                                BoundaryAlertService boundaryAlerts, PlayerSessionTokenService tokenService) {
        this.roomManager = roomManager;
        this.visibilityService = visibilityService;
        this.teamService = teamService;
        this.powerupsService = powerupsService;
        this.webSocketMessageService = webSocketMessageService;
        this.connections = connections;
        this.objectMapper = objectMapper;
        this.boundaryAlerts = boundaryAlerts;
        this.tokenService = tokenService;
    }


    /** Processes a message from the authenticated player's WebSocket session. */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {

        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        String roomCode = parts[2];


        Room room = roomManager.getRoom(roomCode);
        if (room == null) return;

        RoomConnectionRegistry.Connection senderSession = connections.get(session);

        if (senderSession == null) return;

        PlayerId senderId = new PlayerId(senderSession.playerId());
        Player sender = room.getPlayer(senderId);
        if (sender == null || !roomCode.equals(senderSession.roomCode())) { sendFailure(roomCode, senderId, "ERROR", "Player is not in this room"); return; }

        JsonNode json;
        String type;
        try { json = objectMapper.readTree(message.getPayload()); type = json.path("type").asText(null); }
        catch (Exception e) { sendFailure(roomCode, senderId, "ERROR", "Invalid message"); return; }
        if (type == null || type.isBlank()) { sendFailure(roomCode, senderId, "ERROR", "Message type is required"); return; }

        if (room.getStatus() == GameStatus.FINISHED
                && !"PLAYER_LEFT".equals(type)) {
            sendFailure(roomCode, senderId, "GAME_ACTION_RESULT", "The game has finished");
            return;
        }

        try {
        switch (type) {
            //Recieve a location update from a player
            case "PLAYER_LOCATION":
                JsonNode dataNode = json.get("data");
                PlayerLocationData data = objectMapper.treeToValue(dataNode, PlayerLocationData.class);
                data.setPlayerId(senderId); //ignore client supplied id and set to session id - prevents malicious id faking
                if (!visibilityService.isValidLocation(data.getLat(), data.getLng(), data.getAccuracy())) {
                    sendFailure(roomCode, senderId, "ERROR", "Invalid location data"); break;
                }
                // Border Alerts: updated players zone, timer and give warning.
                // runs before loop so a player revealed by this update,
                // is revealed straight away
                if (room.getStatus() == GameStatus.IN_PROGRESS) {
                    StormPlan storm = room.stormPlan();
                    GameBoundary boundary = storm != null ? storm.boundaryAt(System.currentTimeMillis())
                            : room.getSettings() == null ? null : room.getSettings().getBoundary();
                    BoundaryAlertService.Change change = boundaryAlerts.update(
                        roomCode, senderId, boundary,
                        new GeoPoint(data.getLat(), data.getLng()),
                        System.currentTimeMillis());
                    sendBoundaryMessages(roomCode, room, sender, change);
                }

                PlayerLocationData approximateLocation = room.getSettings().getLocationVisibility()
                        == LocationVisibility.VICINITY
                        ? visibilityService.getVisibleLocation(roomCode, data, room.getSettings(), false) : null;
                //for every player in the session,check if that player
                // is allowed to see the player we just recieved the location data from
                for (RoomConnectionRegistry.Connection playerSession : connections.getRoomConnections(roomCode)){
                    Player viewer = room.getPlayer(new PlayerId(playerSession.playerId()));
                    if (viewer == null) continue;
                    //if the visibility service determines that this player is allowed to see the player we
                    // recieved location update from, send the data to that player's session
                    if (visibilityService.canSeePlayer(roomCode, viewer, sender, room.getSettings() )){
                        boolean forceExact = visibilityService.shouldRevealExactLocation(roomCode, viewer, sender);
                        PlayerLocationData visibleLocation = forceExact || approximateLocation == null ? data : approximateLocation;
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
                // reload so the storm seed set by startGame is there
                sendStormPlan(roomCode, roomManager.getRoom(roomCode), null);
                break;
            }
            case "END_GAME": {
                try {
                    roomManager.endGame(roomCode, senderId);
                    visibilityService.clearApproximationRoom(roomCode);
                    boundaryAlerts.clearRoom(roomCode);
                } catch (IllegalArgumentException | IllegalStateException | RoomNotFoundException e) {
                    sendFailure(roomCode, senderId, "GAME_END_RESULT", "Unable to end the game in its current state");
                }
                break;
            }
            case "GAME_END": {
                sendFailure(roomCode, senderId, "GAME_ACTION_RESULT", "GAME_END is a server event");
                break;
            }
            case "PLAYER_LEFT": {
                boolean host = room.getHost().getId().equals(senderId);
                Map<String, Object> left = new HashMap<>();
                left.put("type", host ? "HOST_LEFT" : "PLAYER_LEFT");
                left.put("playerId", senderId.value());
                webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(left)));
                roomManager.leaveRoom(roomCode, senderId);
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
                    response.put("message", "Unable to use that power-up in the current game state");

                    webSocketMessageService.sendToPlayer(
                            roomCode,
                            senderId.value(),
                            new TextMessage(objectMapper.writeValueAsString(response))
                    );
                }

                break;
            }
            default:
                sendFailure(roomCode, senderId, "ERROR", "Unknown message type");
                break;
        }
        } catch (IllegalArgumentException | IllegalStateException e) {
            sendFailure(roomCode, senderId, "ERROR", "The request is invalid for this room or game state");
        }
    }

    /** Validates the room-scoped player token before registering a new socket connection. */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String path = session.getUri().getPath();
        String[] parts = path.split("/");
        if (parts.length != 4) { session.close(CloseStatus.POLICY_VIOLATION); return; }
        String roomCode = parts[2];
        String token = org.springframework.web.util.UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams().getFirst("token");
        PlayerSessionTokenService.PlayerIdentity identity;
        long requestedPlayerId;
        try {
            identity = tokenService.validateToken(token);
            requestedPlayerId = Long.parseLong(parts[3]);
        } catch (IllegalArgumentException invalid) {
            session.close(CloseStatus.POLICY_VIOLATION); return;
        }
        if (!identity.roomCode().equals(roomCode) || identity.playerId() != requestedPlayerId) {
            session.close(CloseStatus.POLICY_VIOLATION); return;
        }
        PlayerId playerId = new PlayerId(identity.playerId());

        Room room = roomManager.getRoom(roomCode);
        if (room == null) { session.close(CloseStatus.POLICY_VIOLATION.withReason("Room not found")); return; }

        Player player = room.getPlayer(playerId);
        if (player == null) { session.close(CloseStatus.POLICY_VIOLATION.withReason("Player not found")); return; }

        //Debug statement
        boolean reconnected = connections.register(roomCode, playerId.value(), session);
        if (reconnected) broadcastPlayerEvent(roomCode, "PLAYER_RECONNECTED", playerId.value());
        powerupsService.sendCurrentState(roomCode, playerId);
        sendStormPlan(roomCode, room, playerId);
    }

    /** Cleans up a closed connection and notifies room members for reconnection handling. */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        RoomConnectionRegistry.Connection connection = connections.remove(session);
        if (connection == null) return;
        Room room = roomManager.getRoom(connection.roomCode());
        if (room != null && room.getPlayer(new PlayerId(connection.playerId())) != null) {
            notifyPlayerDisconnected(connection.roomCode(), room, connection.playerId());
        }
    }

    private void notifyPlayerDisconnected(String roomCode, Room room, long disconnectedPlayerId) throws Exception {
        Player disconnectedPlayer = room.getPlayer(new PlayerId(disconnectedPlayerId));
        if (disconnectedPlayer == null) return;
        boolean hostDisconnected = room.getHost().getId().value() == disconnectedPlayerId;
        String type = hostDisconnected ? "HOST_DISCONNECTED" : "PLAYER_DISCONNECTED";

        for (RoomConnectionRegistry.Connection recipientConnection : connections.getRoomConnections(roomCode)) {
            Player recipient = room.getPlayer(new PlayerId(recipientConnection.playerId()));
            if (recipient == null) continue;
            boolean maySeeName = recipient.getId().equals(room.getHost().getId())
                    || (disconnectedPlayer.getTeamId().isAssigned()
                    && disconnectedPlayer.getTeamId().equals(recipient.getTeamId()));
            Map<String, Object> event = new HashMap<>();
            event.put("type", type);
            event.put("message", maySeeName
                    ? disconnectedPlayer.getName() + " disconnected. They can reconnect to rejoin."
                    : "A player disconnected. They can reconnect to rejoin.");
            webSocketMessageService.sendToPlayer(roomCode, recipientConnection.playerId(),
                    new TextMessage(objectMapper.writeValueAsString(event)));
        }
    }

    private void broadcastPlayerEvent(String roomCode, String type, long playerId) throws Exception {
        Map<String, Object> event = new HashMap<>(); event.put("type", type); event.put("playerId", playerId);
        webSocketMessageService.broadcastToRoom(roomCode, new TextMessage(objectMapper.writeValueAsString(event)));
    }

    /** Sends the storm plan and the server time. If playerId is null it goes to the whole room. */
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
        if (playerId == null) return;
        webSocketMessageService.sendToPlayer(roomCode, playerId.value(),
                new TextMessage(objectMapper.writeValueAsString(response)));
    }

    // sends boundary alert to player when near border.
    // and tells host and player when player has been revealed. (outside for 10s)
    private void sendBoundaryMessages(String roomCode, Room room, Player player,
                                      BoundaryAlertService.Change change) 
                                      throws Exception {

        PlayerBoundaryState after = change.after();
        
        // to player
        if (change.zoneChanged() || change.revealChanged()) {
            Map<String, Object> status = new HashMap<>();
            status.put("type", "BOUNDARY_STATUS");
            status.put("zone", after.zone().name());
            status.put("revealed", after.revealed());
            webSocketMessageService.sendToPlayer(roomCode, player.getId().value(),
                new TextMessage(objectMapper.writeValueAsString(status)));
        }

        // to host when a player has been revealed
        // never about themselves
        Player host = room.getHost();
        boolean justRevealed = change.revealChanged() && after.revealed();
        if (justRevealed && !host.getId().equals(player.getId())) {
            Map<String, Object> alert = new HashMap<>();
            alert.put("type", "PLAYER_OUT_OF_BOUNDS");
            alert.put("playerId", player.getId().value());
            alert.put("playerName", player.getName());
            webSocketMessageService.sendToPlayer(roomCode, host.getId().value(),
                new TextMessage(objectMapper.writeValueAsString(alert)));
        }
        // Player out of bounds is back inside, so some players shouldn't recieve this players,
        // location anymore. Their maps have a stale marker so tell them to remove it.
        // Players who have a UAV or seek and destory can still see.
        boolean justHidden = change.revealChanged() && !after.revealed();
        if (justHidden) {
            // Tells viewers frontend to delete players marker.
            Map<String, Object> hidden = new HashMap<>();
            hidden.put("type", "PLAYER_HIDDEN");
            hidden.put("playerId", player.getId().value());
            TextMessage hiddenMessage = new TextMessage(objectMapper.writeValueAsString(hidden));

            // Check every other player as viewer.
            for (RoomConnectionRegistry.Connection viewConnection : connections.getRoomConnections(roomCode)) {
                Player viewer = room.getPlayer(new PlayerId(viewConnection.playerId()));
                // skip returning player
                if (viewer == null || viewer.getId().equals(player.getId())) continue;
                // canSeePlayer no longer counts the reveal, so this is the normal visibility rule
                if (!visibilityService.canSeePlayer(roomCode, viewer, player, room.getSettings())) {
                    webSocketMessageService.sendToPlayer(roomCode, viewer.getId().value(), hiddenMessage);
                }
            }
        }
    }
}

