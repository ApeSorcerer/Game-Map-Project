package com.softwareProject.game_map.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import com.softwareProject.game_map.domain.model.DefaultGamePresets;
import com.softwareProject.game_map.domain.model.GamePreset;
import com.softwareProject.game_map.domain.repository.GamePresetRepository;
import com.softwareProject.game_map.support.IntegrationTest;

/** The sync runs on every startup against the same database, so it must not duplicate or re-create the defaults. */
@IntegrationTest
@Transactional
class GamePresetDefaultsSyncIntegrationTest {

    @Autowired private GamePresetService service;
    @Autowired private GamePresetRepository presets;

    @Test
    void syncingAgainKeepsEachDefaultsIdAndAddsNoDuplicates() {
        Map<String, Long> idsBefore = defaultIdsByName();
        assertThat(idsBefore.keySet()).containsExactlyInAnyOrderElementsOf(
                DefaultGamePresets.all().stream().map(GamePreset::getName).toList());

        service.syncDefaultPresets();

        assertThat(defaultIdsByName()).isEqualTo(idsBefore);
    }

    private Map<String, Long> defaultIdsByName() {
        return presets.findDefaults().stream().collect(Collectors.toMap(GamePreset::getName, GamePreset::getId));
    }
}
