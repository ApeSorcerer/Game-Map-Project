package com.softwareProject.game_map.adapters.http;

public record HostCredentialsRequest(
        String username,
        String password
) {
    @Override
    public String toString() {
        return "HostCredentialsRequest[username=" + username + ", password=hidden]";
    }
}
