package com.softwareProject.vantage.adapters.http;

import com.softwareProject.vantage.domain.model.HostAccount;

public record HostAccountResponse(
        long id,
        String username
) {
    static HostAccountResponse from(HostAccount account) {
        return new HostAccountResponse(account.getId().value(), account.getUsername());
    }
}
