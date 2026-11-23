package com.softwareProject.vantage.application.commands;

import com.softwareProject.vantage.domain.model.Powerup;
import com.softwareProject.vantage.domain.model.PlayerId;

/** Describes a player's request to use a power-up in a room. */
public record UsePowerupCommand(
        String roomCode,
        PlayerId playerId,
        Powerup powerup,
        PlayerId targetPlayerId
) {
    /** Creates a request for a power-up that does not require a target player. */
    public UsePowerupCommand(String roomCode, PlayerId playerId, Powerup powerup) {
        this(roomCode, playerId, powerup, null);
    }
}
