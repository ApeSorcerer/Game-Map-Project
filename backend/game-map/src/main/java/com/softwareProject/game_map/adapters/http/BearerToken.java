package com.softwareProject.game_map.adapters.http;

final class BearerToken {

    private static final String PREFIX = "Bearer ";

    private BearerToken() {
    }

    static String from(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return null;
        }
        String token = authorizationHeader.substring(PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
