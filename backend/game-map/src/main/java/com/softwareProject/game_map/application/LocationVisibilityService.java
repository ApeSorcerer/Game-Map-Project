package com.softwareProject.game_map.application;

import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.LocationAccuracy;
import com.softwareProject.game_map.domain.model.LocationVisibility;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.PlayerLocationData;
import com.softwareProject.game_map.application.ports.PowerupStateRepository;
import org.springframework.stereotype.Service;

@Service
public class LocationVisibilityService {
    private final PowerupStateRepository uavStates;
    public LocationVisibilityService(PowerupStateRepository uavStates) { this.uavStates = uavStates; }

    public boolean canSeePlayer(String roomCode, Player viewer, Player target, GameSettings settings) {
        switch (settings.getLocationVisibility()) {
            case EXACT:
                return true;
            case VICINITY:
                //TODO uav should maybe give exact location instead ofvicinity
                return true;
            case TEAM_ONLY:
                //team 0 is no team and set automatically. we dont want teamless player seeing eachother
                if (uavStates.isActive(roomCode, viewer.getId()) && !viewer.getId().equals(target.getId())){
                    return true;
                }
                if (!viewer.getTeamId().isAssigned() || !target.getTeamId().isAssigned()) return false;
                return viewer.getTeamId().equals(target.getTeamId())
                        || (settings.isTeamVisibilityCustomized() && settings.getTeamVisibility()
                                .getOrDefault(viewer.getTeamId().value(), java.util.Set.of())
                                .contains(target.getTeamId().value()));
            case NONE:
                if (uavStates.isActive(roomCode, viewer.getId()) && !viewer.getId().equals(target.getId())){
                    return true;
                }
                return false;
            default:
                return false;
        }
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
        if (settings.getLocationVisibility() == LocationVisibility.VICINITY){
            return approximateLocation(data, settings.getLocationAccuracy());
        }
        return data;
    }
}
