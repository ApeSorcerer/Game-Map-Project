package com.softwareProject.vantage.adapters.http;

import com.softwareProject.vantage.domain.model.GameSettings;

public class UpdateSettingsRequest {
    private long playerId;
    private GameSettings settings;

    public long getPlayerId() {
        return playerId;
    }

    public void setPlayerId(long playerId) {
        this.playerId = playerId;
    }

    public GameSettings getSettings() {
        return settings;
    }

    public void setSettings(GameSettings settings) {
        this.settings = settings;
    }
}
