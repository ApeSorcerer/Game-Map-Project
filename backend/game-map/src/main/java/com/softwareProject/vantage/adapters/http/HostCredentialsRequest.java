package com.softwareProject.vantage.adapters.http;

public record HostCredentialsRequest(
        String username,
        String password
) {
    @Override
    public String toString() {
        return "HostCredentialsRequest[username=" + username + ", password=hidden]";
    }
}
