package com.softwareProject.game_map.adapters.http;

/** Reads the token from an {@code Authorization: Bearer <token>} request header. */
final class BearerToken {

    private static final String PREFIX = "Bearer ";

    private BearerToken() {
    }

    /**
     * Reads the token out of an {@code Authorization} header. The {@code Bearer} prefix is matched regardless of
     * letter case.
     *
     * @param authorizationHeader the header's value; may be {@code null}
     * @return the token, or {@code null} if the header is missing, isn't a bearer header, or has no token
     */
    static String from(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.regionMatches(true, 0, PREFIX, 0, PREFIX.length())) {
            return null;
        }
        String token = authorizationHeader.substring(PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
