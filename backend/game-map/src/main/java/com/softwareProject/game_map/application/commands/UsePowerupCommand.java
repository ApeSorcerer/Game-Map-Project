package com.softwareProject.game_map.application.commands;

import com.softwareProject.game_map.domain.model.Powerup;

public record UsePowerupCommand(
        String roomCode,
        long playerId,
        Powerup powerup
) {}