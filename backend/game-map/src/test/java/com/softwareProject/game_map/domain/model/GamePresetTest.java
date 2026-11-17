package com.softwareProject.game_map.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class GamePresetTest {

    private static final PlayerId HOST = new PlayerId(1);
    private static final PlayerId OTHER_HOST = new PlayerId(2);

    @Test
    void aDefaultPresetHasNoOwnerAndBelongsToNobody() {
        GamePreset aDefault = new GamePreset(1L, "Classic", null, new GameSettings());

        assertThat(aDefault.hasOwner()).isFalse();
        assertThat(aDefault.belongsTo(HOST)).isFalse();
        assertThat(aDefault.belongsTo(null)).isFalse();
    }

    @Test
    void aCustomPresetBelongsOnlyToItsHost() {
        GamePreset custom = new GamePreset(1L, "Mine", HOST, new GameSettings());

        assertThat(custom.hasOwner()).isTrue();
        assertThat(custom.belongsTo(new PlayerId(HOST.value()))).isTrue();
        assertThat(custom.belongsTo(OTHER_HOST)).isFalse();
        assertThat(custom.belongsTo(null)).isFalse();
    }
}
