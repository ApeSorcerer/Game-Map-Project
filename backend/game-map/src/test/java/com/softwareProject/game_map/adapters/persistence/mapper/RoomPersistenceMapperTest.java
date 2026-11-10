package com.softwareProject.game_map.adapters.persistence.mapper;

import com.softwareProject.game_map.adapters.persistence.entities.RoomJpaEntity;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.RoomCode;
import com.softwareProject.game_map.domain.model.storm.StormPace;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoomPersistenceMapperTest {
    private final RoomPersistenceMapper mapper = new RoomPersistenceMapper(JsonMapper.builder().build());

    private RoomJpaEntity savedRoom(StormPace pace) {
        Room room = new Room(new Player(new PlayerId(1), "Host"), new RoomCode("123456"));
        GameSettings settings = room.getSettings();
        settings.setStormPace(pace);
        room.updateSettings(new PlayerId(1), settings);
        return mapper.toEntity(room);
    }

    @Test
    void stormPaceSurvivesARoundTrip() {
        assertEquals(StormPace.FAST, mapper.toDomain(savedRoom(StormPace.FAST)).getSettings().getStormPace());
    }

    // rows saved before paces existed hold null; a name from a newer version must not break loading
    @Test
    void missingOrUnknownPaceLoadsAsNormal() {
        RoomJpaEntity row = savedRoom(StormPace.FAST);
        row.getSettings().setStormPace(null);
        assertEquals(StormPace.NORMAL, mapper.toDomain(row).getSettings().getStormPace());
        row.getSettings().setStormPace("LUDICROUS");
        assertEquals(StormPace.NORMAL, mapper.toDomain(row).getSettings().getStormPace());
    }
}
