package com.softwareProject.game_map.application;

import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.LocationAccuracy;
import com.softwareProject.game_map.domain.model.LocationVisibility;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.PlayerLocationData;
import com.softwareProject.game_map.application.ports.PowerupStateRepository;
import com.softwareProject.game_map.application.ports.SeekAndDestroyTargetRepository;
import com.softwareProject.game_map.domain.model.Powerup;
import org.springframework.stereotype.Service;

@Service
public class LocationVisibilityService {
    private final PowerupStateRepository powerupStates;
    private final SeekAndDestroyTargetRepository seekAndDestroyTargets;
    private final BoundaryAlertService boundaryAlerts;
    public LocationVisibilityService(PowerupStateRepository powerupStates, SeekAndDestroyTargetRepository seekAndDestroyTargets,
                                     BoundaryAlertService boundaryAlerts) {
        this.powerupStates = powerupStates;
        this.seekAndDestroyTargets = seekAndDestroyTargets;
        this.boundaryAlerts = boundaryAlerts;
    }

    public boolean canSeePlayer(String roomCode, Player viewer, Player target, GameSettings settings) {

        if (isSeekAndDestroyTarget(roomCode, viewer, target)) return true;
        // overrides other visibility settings.
        if (boundaryAlerts.isRevealed(roomCode, target.getId())) return true; 

        switch (settings.getLocationVisibility()) {
            case EXACT:
                return true;
            case VICINITY:
                return true;
            case TEAM_ONLY:
                //team 0 is no team and set automatically. we dont want teamless player seeing eachother
                if (powerupStates.isActive(roomCode, viewer.getId(), Powerup.UAV) && !viewer.getId().equals(target.getId())){
                    return true;
                }
                if (viewer.getTeamId().equals(target.getTeamId()) && viewer.getTeamId().isAssigned()){
                    return true;
                }
                return false;
            case NONE:
                if (powerupStates.isActive(roomCode, viewer.getId(), Powerup.UAV) && !viewer.getId().equals(target.getId())){
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    public boolean isSeekAndDestroyTarget(String roomCode, Player viewer, Player target) {
        if (!powerupStates.isActive(roomCode, viewer.getId(), Powerup.SeekAndDestroy)) return false;
        SeekAndDestroyTargetRepository.Target designated = seekAndDestroyTargets.getTarget(roomCode, viewer.getId());
        return designated != null && designated.playerId().equals(target.getId());
    }
    public boolean shouldRevealExactLocation(String roomCode, Player viewer, Player target) {
        return isSeekAndDestroyTarget(roomCode, viewer, target)
                || boundaryAlerts.isRevealed(roomCode, target.getId())
                || (!viewer.getId().equals(target.getId())
                && powerupStates.isActive(roomCode, viewer.getId(), Powerup.UAV));
    }
    public boolean isValidLocation(double lat, double lng, double accuracy){
        return Double.isFinite(lat)
                && Double.isFinite(lng)
                && Double.isFinite(accuracy)
                && lat >= -90 && lat <= 90
                && lng >= -180 && lng <= 180;
    }
    private static final double METERS_PER_DEGREE_LAT = 111320.0;

    public PlayerLocationData approximateLocation(PlayerLocationData original, LocationAccuracy radius) {

        PlayerLocationData approximate = new PlayerLocationData();

        approximate.setPlayerId(original.getPlayerId());

        // Pick a random point within the configured radius
        double angle = Math.random() * 2 * Math.PI;
        double radiusMeters = radius.meters();
        double distance = Math.sqrt(Math.random()) * radiusMeters;

        // Convert the random distance from metres to latitude/longitude
        double latOffset = distance * Math.cos(angle) / METERS_PER_DEGREE_LAT;

        double metersPerDegreeLng =
                METERS_PER_DEGREE_LAT * Math.cos(Math.toRadians(original.getLat()));

        double lngOffset = distance * Math.sin(angle) / metersPerDegreeLng;

        approximate.setLat(original.getLat() + latOffset);
        approximate.setLng(original.getLng() + lngOffset);

        // Tell the frontend the radius of the possible area
        approximate.setAccuracy(radiusMeters);
        approximate.setApproximate(true);

        return approximate;
    }
    public PlayerLocationData getVisibleLocation(PlayerLocationData data, GameSettings settings){
        return getVisibleLocation(data, settings, false);
    }
    public PlayerLocationData getVisibleLocation(PlayerLocationData data, GameSettings settings, boolean forceExact){
        if (forceExact) return data;
        if (settings.getLocationVisibility() == LocationVisibility.VICINITY){
            return approximateLocation(data, settings.getLocationAccuracy());
        }
        return data;
    }
}
