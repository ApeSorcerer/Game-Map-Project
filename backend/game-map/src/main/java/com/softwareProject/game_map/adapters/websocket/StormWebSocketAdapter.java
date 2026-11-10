package com.softwareProject.game_map.adapters.websocket;

import com.softwareProject.game_map.application.ports.StormNotificationPort;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.storm.Circle;
import com.softwareProject.game_map.domain.model.storm.SegmentKind;
import com.softwareProject.game_map.domain.model.storm.StormSegment;
import com.softwareProject.game_map.domain.model.storm.StormStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.ObjectMapper;

@Component
public class StormWebSocketAdapter implements StormNotificationPort {
    private static final Logger log = LoggerFactory.getLogger(StormWebSocketAdapter.class);

    // STORM_STATE's data
    private record State(long serverNow, Segment segment, Circle next, int phase, int totalPhases, boolean moving) {}

    private record Segment(int index, SegmentKind kind, long startsAt, long endsAt, Circle from, Circle to) {}

    private final WebSocketMessageService webSocketMessageService;
    private final ObjectMapper objectMapper;

    public StormWebSocketAdapter(WebSocketMessageService webSocketMessageService, ObjectMapper objectMapper) {
        this.webSocketMessageService = webSocketMessageService;
        this.objectMapper = objectMapper;
    }

    @Override
    public void stormState(String roomCode, StormSegment segment, int totalPhases, long serverNow) {
        try {
            webSocketMessageService.broadcastToRoom(roomCode, message("STORM_STATE", state(segment, totalPhases, serverNow)));
        } catch (Exception e) {
            log.warn("Could not broadcast the storm state to room {}", roomCode, e);
        }
    }

    @Override
    public void stormStateTo(String roomCode, PlayerId playerId, StormSegment segment, int totalPhases, long serverNow) {
        sendToPlayer(roomCode, playerId, "STORM_STATE", state(segment, totalPhases, serverNow));
    }

    @Override
    public void stormStatus(String roomCode, PlayerId playerId, StormStatus status) {
        sendToPlayer(roomCode, playerId, "STORM_STATUS", status);
    }

    private void sendToPlayer(String roomCode, PlayerId playerId, String type, Object data) {
        try {
            webSocketMessageService.sendToPlayer(roomCode, playerId.value(), message(type, data));
        } catch (Exception e) {
            log.warn("Could not send {} to player {} in room {}", type, playerId.value(), roomCode, e);
        }
    }

    private static State state(StormSegment s, int totalPhases, long serverNow) {
        return new State(serverNow, new Segment(s.index(), s.kind(), s.startsAt(), s.endsAt(), s.from(), s.to()),
                s.next(), s.phase(), totalPhases, s.moving());
    }

    private TextMessage message(String type, Object data) {
        return new TextMessage(objectMapper.writeValueAsString(new WebSocketMessage(type, data)));
    }
}
