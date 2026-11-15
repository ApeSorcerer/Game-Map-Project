package com.softwareProject.game_map.adapters.http;

import com.softwareProject.game_map.domain.model.HostAccount;

public record HostAccountResponse(
        long id,
        String username
) {
    static HostAccountResponse from(HostAccount account) {
        return new HostAccountResponse(account.getId().value(), account.getUsername());
    }
}
