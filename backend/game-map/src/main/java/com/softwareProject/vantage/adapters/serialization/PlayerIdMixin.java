package com.softwareProject.vantage.adapters.serialization;

import com.softwareProject.vantage.domain.model.PlayerId;
import org.springframework.boot.jackson.JacksonMixin;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

@JacksonMixin(PlayerId.class)
abstract class PlayerIdMixin {
    @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
    PlayerIdMixin(long value) {}

    @JsonValue
    abstract long value();
}
