package com.softwareProject.game_map.adapters.http;

/**
 * Body of {@code POST /api/hosts/register} and {@code POST /api/hosts/login}.
 *
 * @param username the username as typed
 * @param password the password as typed
 */
public record HostCredentialsRequest(
        String username,
        String password
) {
    /** Hides the password so it can't end up in logs. */
    @Override
    public String toString() {
        return "HostCredentialsRequest[username=" + username + ", password=hidden]";
    }
}
