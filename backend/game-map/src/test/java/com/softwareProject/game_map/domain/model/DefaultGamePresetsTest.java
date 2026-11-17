package com.softwareProject.game_map.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;

class DefaultGamePresetsTest {

    @Test
    void everyDefaultIsValidAndBelongsToNoHost() {
        assertThat(DefaultGamePresets.all()).isNotEmpty().allSatisfy(preset -> {
            GameSettings settings = preset.getSettings();
            assertThat(preset.hasOwner()).as(preset.getName()).isFalse();
            assertThatCode(settings::validate).as(preset.getName()).doesNotThrowAnyException();
            assertThat(settings.getTeamSize()).as(preset.getName()).isBetween(0, settings.getPlayerLimit());
        });
    }
}
