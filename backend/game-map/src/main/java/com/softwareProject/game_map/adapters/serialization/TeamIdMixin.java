package com.softwareProject.game_map.adapters.serialization;

import com.softwareProject.game_map.domain.model.TeamId;
import org.springframework.boot.jackson.JacksonMixin;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

@JacksonMixin(TeamId.class)
abstract class TeamIdMixin {
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    TeamIdMixin(long value) {}

    @JsonValue
    abstract long value();
}
