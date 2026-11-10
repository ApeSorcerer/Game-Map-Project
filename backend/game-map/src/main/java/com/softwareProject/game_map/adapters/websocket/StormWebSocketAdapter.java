package com.softwareProject.game_map.adapters.websocket;

import com.softwareProject.game_map.application.ports.StormNotificationPort;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.storm.StormSegment;
import com.softwareProject.game_map.domain.model.storm.StormStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.ObjectMapper;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class StormWebSocketAdapter implements StormNotificationPort {
    private static final Logger log = LoggerFactory.getLogger(StormWebSocketAdapter.class);

    private final WebSocketMessageService webSocketMessageService;
    private final ObjectMapper objectMapper;

    public StormWebSocketAdapter(WebSocketMessageService webSocketMessageService, ObjectMapper objectMapper) {
        this.webSocketMessageService = webSocketMessageService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void stormState(String roomCode, StormSegment segment, int totalPhases, long serverNow) {
        try {
            webSocketMessageService.broadcastToRoom(roomCode, stateMessage(segment, totalPhases, serverNow));
        } catch (Exception e) {
            log.warn("Could not broadcast the storm state to room {}", roomCode, e);
        }
    }

    @Override
    public void stormStateTo(String roomCode, PlayerId playerId, StormSegment segment, int totalPhases, long serverNow) {
        try {
            webSocketMessageService.sendToPlayer(roomCode, playerId.value(), stateMessage(segment, totalPhases, serverNow));
        } catch (Exception e) {
            log.warn("Could not send the storm state to player {} in room {}", playerId.value(), roomCode, e);
        }
    }

    @Override
    public void stormStatus(String roomCode, PlayerId playerId, StormStatus status) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("inStorm", status.inStorm());
        data.put("outsidePlayArea", status.outsidePlayArea());
        data.put("metersToSafety", status.metersToSafety());
        data.put("bearing", status.bearing());
        try {
            webSocketMessageService.sendToPlayer(roomCode, playerId.value(), message("STORM_STATUS", data));
        } catch (Exception e) {
            log.warn("Could not send the storm status to player {} in room {}", playerId.value(), roomCode, e);
        }
    }

    // the STORM_STATE message
    private TextMessage stateMessage(StormSegment segment, int totalPhases, long serverNow) {
        Map<String, Object> seg = new LinkedHashMap<>();
        seg.put("index", segment.index());
        seg.put("kind", segment.kind());
        seg.put("startsAt", segment.startsAt());
        seg.put("endsAt", segment.endsAt());
        seg.put("from", segment.from());
        seg.put("to", segment.to());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("serverNow", serverNow);
        data.put("segment", seg);
        data.put("next", segment.next());
        data.put("phase", segment.phase());
        data.put("totalPhases", totalPhases);
        data.put("moving", segment.moving());
        return message("STORM_STATE", data);
    }

    private TextMessage message(String type, Map<String, Object> data) {
        Map<String, Object> message = new LinkedHashMap<>();
        message.put("type", type);
        message.put("data", data);
        return new TextMessage(objectMapper.writeValueAsString(message));
    }
}
