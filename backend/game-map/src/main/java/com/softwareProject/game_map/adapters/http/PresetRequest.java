package com.softwareProject.game_map.adapters.http;

import com.softwareProject.game_map.domain.model.GameSettings;

/**
 * Body of POST and PUT /api/presets. The owner is always the signed-in host, so there's no host id.
 *
 * @param name     the preset's name
 * @param settings the game settings the preset applies
 */
public record PresetRequest(
        String name,
        GameSettings settings
) {}
