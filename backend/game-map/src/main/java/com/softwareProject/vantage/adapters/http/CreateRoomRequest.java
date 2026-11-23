package com.softwareProject.vantage.adapters.http;

/** Body of POST /rooms */
public record CreateRoomRequest(
        String name,
        Long playerId
) {}
