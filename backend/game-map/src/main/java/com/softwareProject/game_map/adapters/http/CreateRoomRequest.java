package com.softwareProject.game_map.adapters.http;

/** Body of POST /rooms: the host's username, which also signs them in to their saved presets. */
public record CreateRoomRequest(
        String name
) {}
