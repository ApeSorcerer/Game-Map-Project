package com.softwareProject.game_map.adapters.serialization;

import com.softwareProject.game_map.domain.model.Room;
import org.springframework.boot.jackson.JacksonMixin;
import com.fasterxml.jackson.annotation.JsonIgnore;

// The storm plan is regenerated from its seed and start time, so they stay on the server.
@JacksonMixin(Room.class)
abstract class RoomMixin {
    @JsonIgnore
    abstract Long getStormSeed();

    @JsonIgnore
    abstract Long getStormStartedAt();
}
