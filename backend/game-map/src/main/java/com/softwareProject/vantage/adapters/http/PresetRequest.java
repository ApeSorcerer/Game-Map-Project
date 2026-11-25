package com.softwareProject.vantage.adapters.http;

import com.softwareProject.vantage.domain.model.GameSettings;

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
