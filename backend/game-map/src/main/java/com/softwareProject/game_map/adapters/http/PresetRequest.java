package com.softwareProject.game_map.adapters.http;

import com.softwareProject.game_map.domain.model.GameSettings;

/** Body of POST and PUT /api/presets. The owner is always the signed-in host, so there's no host id. */
public record PresetRequest(
        String name,
        GameSettings settings
) {}
