package com.softwareProject.game_map.adapters.http;

/** Body of POST /rooms */
public record CreateRoomRequest(
        String name,
        Long playerId
) {}
