package com.softwareProject.game_map.domain.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Catalogue of the built-in presets offered to every host.
 * Each one is modelled on a classic shooter game mode and mapped onto the
 * available game settings (visibility, teams, powerups and UAV tuning).
 * Default presets have no host.
 */
public final class DefaultGamePresets {

    /** Name of the Team Deathmatch default preset. */
    public static final String TEAM_DEATHMATCH = "Team Deathmatch";
    /** Name of the Search and Destroy default preset. */
    public static final String SEARCH_AND_DESTROY = "Search and Destroy";
    /** Name of the Free-for-All default preset. */
    public static final String FREE_FOR_ALL = "Free-for-All";
    /** Name of the Hardcore default preset. */
    public static final String HARDCORE = "Hardcore";

    private DefaultGamePresets() {
    }

    /**
     * Builds every built-in preset, each with its settings already validated.
     * <p>
     * New preset and settings objects are made on every call, so callers can change what they get back
     * without affecting the catalogue. The presets have no id and no host until they are stored.
     *
     * @return an unmodifiable list of the default presets, in the order they are offered to hosts
     */
    public static List<GamePreset> all() {
        return List.of(
                preset(TEAM_DEATHMATCH, teamDeathmatch()),
                preset(SEARCH_AND_DESTROY, searchAndDestroy()),
                preset(FREE_FOR_ALL, freeForAll()),
                preset(HARDCORE, hardcore())
        );
    }

    // Two balanced teams, teammates visible, regular UAV sweeps.
    private static GameSettings teamDeathmatch() {
        GameSettings settings = new GameSettings();
        settings.setLocationVisibility(LocationVisibility.TEAM_ONLY);
        settings.setPlayerLimit(12);
        settings.setPlayersChooseTeams(false);
        settings.setTeamSize(6);
        settings.setLetPlayersJoinMidgame(true);
        enablePowerups(settings, Powerup.UAV);
        configureUav(settings, 30, 180);
        return settings;
    }

    // Tactical rounds: nobody is visible, no late joiners, scarce intel.
    private static GameSettings searchAndDestroy() {
        GameSettings settings = new GameSettings();
        settings.setLocationVisibility(LocationVisibility.NONE);
        settings.setPlayerLimit(10);
        settings.setPlayersChooseTeams(false);
        settings.setTeamSize(5);
        settings.setLetPlayersJoinMidgame(false);
        enablePowerups(settings, Powerup.UAV, Powerup.SeekAndDestroy);
        configureUav(settings, 15, 300);
        return settings;
    }

    // Every player for themselves, rough positions shown, all powerups in play.
    private static GameSettings freeForAll() {
        GameSettings settings = new GameSettings();
        settings.setLocationVisibility(LocationVisibility.VICINITY);
        settings.setLocationAccuracy(new LocationAccuracy(150));
        settings.setPlayerLimit(8);
        settings.setPlayersChooseTeams(false);
        settings.setTeamSize(1);
        settings.setLetPlayersJoinMidgame(true);
        enablePowerups(settings, Powerup.UAV, Powerup.SeekAndDestroy,
                Powerup.StormBomb, Powerup.Lie);
        configureUav(settings, 20, 240);
        return settings;
    }

    // No map intel and no powerups: pure fieldcraft.
    private static GameSettings hardcore() {
        GameSettings settings = new GameSettings();
        settings.setLocationVisibility(LocationVisibility.NONE);
        settings.setPlayerLimit(12);
        settings.setPlayersChooseTeams(false);
        settings.setTeamSize(6);
        settings.setLetPlayersJoinMidgame(false);
        settings.setAllowPowerups(false);
        return settings;
    }

    private static GamePreset preset(String name, GameSettings settings) {
        settings.validate();
        return new GamePreset(null, name, null, settings);
    }

    // getAllowedPowerups() returns a read-only copy, so build the map and set it back.
    private static void enablePowerups(GameSettings settings, Powerup... enabled) {
        settings.setAllowPowerups(true);
        Map<Powerup, Boolean> allowed = new HashMap<>(settings.getAllowedPowerups());
        for (Powerup powerup : enabled) {
            allowed.put(powerup, Boolean.TRUE);
        }
        settings.setAllowedPowerups(allowed);
    }

    private static void configureUav(GameSettings settings, int durationSeconds, int cooldownSeconds) {
        settings.setUAV_duration_seconds(durationSeconds);
        settings.setUAV_cooldown_seconds(cooldownSeconds);
    }
}
