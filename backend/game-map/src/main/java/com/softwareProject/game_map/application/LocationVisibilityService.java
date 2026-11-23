package com.softwareProject.game_map.application;

import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.LocationAccuracy;
import com.softwareProject.game_map.domain.model.LocationVisibility;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.PlayerLocationData;
import com.softwareProject.game_map.application.ports.PowerupStateRepository;
import com.softwareProject.game_map.application.ports.SeekAndDestroyTargetRepository;
import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.PlayerId;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Service;
/** Applies game visibility rules when deciding which player locations can be shared. */
@Service
public class LocationVisibilityService {
    private final PowerupStateRepository powerupStates;
    private final SeekAndDestroyTargetRepository seekAndDestroyTargets;
    private final ConcurrentHashMap<ApproximationKey, ApproximationState> approximationStates = new ConcurrentHashMap<>();
    private final BoundaryAlertService boundaryAlerts;
    public LocationVisibilityService(PowerupStateRepository powerupStates, SeekAndDestroyTargetRepository seekAndDestroyTargets,
                                     BoundaryAlertService boundaryAlerts) {
        this.powerupStates = powerupStates;
        this.seekAndDestroyTargets = seekAndDestroyTargets;
        this.boundaryAlerts = boundaryAlerts;
    }

    /** Returns whether the viewer is allowed to see the target under the room's settings and active effects. */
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
                if (settings.isTeamVisibilityCustomized()
                        && viewer.getTeamId().isAssigned() && target.getTeamId().isAssigned()
                        && settings.getTeamVisibility()
                                .getOrDefault(viewer.getTeamId().value(), java.util.Set.of())
                                .contains(target.getTeamId().value())) {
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

    /** Returns whether the target is the viewer's active Seek and Destroy target. */
    public boolean isSeekAndDestroyTarget(String roomCode, Player viewer, Player target) {
        if (!powerupStates.isActive(roomCode, viewer.getId(), Powerup.SeekAndDestroy)) return false;
        SeekAndDestroyTargetRepository.Target designated = seekAndDestroyTargets.getTarget(roomCode, viewer.getId());
        return designated != null && designated.playerId().equals(target.getId());
    }
    /** Returns whether the target's exact location must be revealed to the viewer. */
    public boolean shouldRevealExactLocation(String roomCode, Player viewer, Player target) {
        return isSeekAndDestroyTarget(roomCode, viewer, target)
                || boundaryAlerts.isRevealed(roomCode, target.getId())
                || (!viewer.getId().equals(target.getId())
                && powerupStates.isActive(roomCode, viewer.getId(), Powerup.UAV));
    }
    /** Checks that latitude, longitude, and accuracy are finite and coordinates are in range. */
    public boolean isValidLocation(double lat, double lng, double accuracy){
        return Double.isFinite(lat)
                && Double.isFinite(lng)
                && Double.isFinite(accuracy)
                && lat >= -90 && lat <= 90
                && lng >= -180 && lng <= 180;
    }
    private static final double METERS_PER_DEGREE_LAT = 111320.0;
    /** Returns a stable approximate location within the configured radius of the player's location. */
    public PlayerLocationData approximateLocation(String roomCode, PlayerLocationData original, LocationAccuracy radius) {
        double radiusMeters = radius.meters();
        ApproximationKey key = new ApproximationKey(roomCode, original.getPlayerId());
        ApproximationState state = approximationStates.compute(key, (ignored, previous) -> {
            if (previous == null) {
                double angle = ThreadLocalRandom.current().nextDouble(2 * Math.PI);
                double distance = Math.sqrt(ThreadLocalRandom.current().nextDouble()) * radiusMeters * 0.98;
                return new ApproximationState(offset(original.getLat(), original.getLng(), distance, angle), original.getLat(), original.getLng());
            }
            if (previous.lastLat == original.getLat() && previous.lastLng == original.getLng()) return previous;

            // A small random walk keeps the centre from revealing a direct trail. Project it back
            // onto the allowed disk whenever the player's real position moves.
            double angle = ThreadLocalRandom.current().nextDouble(2 * Math.PI);
            double step = Math.max(0.25, radiusMeters * 0.01) * ThreadLocalRandom.current().nextDouble(0.25, 1.0);
            double[] moved = offset(previous.lat, previous.lng, step, angle);
            double[] fromPlayer = displacement(original.getLat(), original.getLng(), moved[0], moved[1]);
            double distance = Math.hypot(fromPlayer[0], fromPlayer[1]);
            double safeRadius = radiusMeters * 0.98;
            if (distance > safeRadius) {
                moved = offset(original.getLat(), original.getLng(), safeRadius, Math.atan2(fromPlayer[1], fromPlayer[0]));
            }
            return new ApproximationState(moved, original.getLat(), original.getLng());
        });

        PlayerLocationData approximate = new PlayerLocationData();
        approximate.setPlayerId(original.getPlayerId());
        approximate.setLat(state.lat);
        approximate.setLng(state.lng);
        approximate.setAccuracy(radiusMeters);
        approximate.setApproximate(true);
        return approximate;
    }
    private static double[] offset(double lat, double lng, double meters, double angle) {
        double latOffset = meters * Math.cos(angle) / METERS_PER_DEGREE_LAT;
        double metersPerDegreeLng = METERS_PER_DEGREE_LAT * Math.max(0.01, Math.cos(Math.toRadians(lat)));
        double lngOffset = meters * Math.sin(angle) / metersPerDegreeLng;
        return new double[]{lat + latOffset, lng + lngOffset};
    }
    private static double[] displacement(double lat, double lng, double targetLat, double targetLng) {
        double north = (targetLat - lat) * METERS_PER_DEGREE_LAT;
        double east = (targetLng - lng) * METERS_PER_DEGREE_LAT * Math.max(0.01, Math.cos(Math.toRadians(lat)));
        return new double[]{north, east};
    }
    /** Removes the stored approximate location for one player. */
    public void clearApproximation(String roomCode, PlayerId playerId) {
        approximationStates.remove(new ApproximationKey(roomCode, playerId));
    }
    /** Removes all stored approximate locations for a room. */
    public void clearApproximationRoom(String roomCode) {
        approximationStates.keySet().removeIf(key -> key.roomCode.equals(roomCode));
    }
    private record ApproximationKey(String roomCode, PlayerId playerId) {}
    private static final class ApproximationState {
        final double lat, lng, lastLat, lastLng;
        ApproximationState(double[] center, double lastLat, double lastLng) {
            this.lat = center[0]; this.lng = center[1]; this.lastLat = lastLat; this.lastLng = lastLng;
        }
    }
    /** Returns the location that should be shared, applying vicinity accuracy unless exact visibility is forced. */
    public PlayerLocationData getVisibleLocation(String roomCode, PlayerLocationData data, GameSettings settings, boolean forceExact){
        if (forceExact) return data;
        if (settings.getLocationVisibility() == LocationVisibility.VICINITY){
            return approximateLocation(roomCode, data, settings.getLocationAccuracy());
        }
        return data;
    }
}
