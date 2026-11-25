package com.softwareProject.vantage.adapters.http;

import com.softwareProject.vantage.domain.model.HostAccount;

/**
 * A host account as sent to the browser. The password hash is never included.
 *
 * @param id       the host's id, which is also their player id in the rooms they create
 * @param username the normalized username
 */
public record HostAccountResponse(
        long id,
        String username
) {
    /**
     * Builds the response for an account.
     *
     * @param account the host account
     * @return the account's public details
     */
    static HostAccountResponse from(HostAccount account) {
        return new HostAccountResponse(account.getId().value(), account.getUsername());
    }
}
