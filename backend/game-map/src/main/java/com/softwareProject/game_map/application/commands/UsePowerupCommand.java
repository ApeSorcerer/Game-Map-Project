package com.softwareProject.game_map.application.commands;

import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.PlayerId;

public record UsePowerupCommand(
        String roomCode,
        PlayerId playerId,
        Powerup powerup
) {}
