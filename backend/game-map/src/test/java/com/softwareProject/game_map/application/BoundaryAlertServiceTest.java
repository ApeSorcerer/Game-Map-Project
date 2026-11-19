package com.softwareProject.game_map.application;

import com.softwareProject.game_map.domain.model.BoundaryZone;
import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.PlayerId;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoundaryAlertServiceTest {
    
    private static final double ORIGIN_LAT = 53.2743;
    private static final double ORIGIN_LNG = -9.0492;
    private static final String ROOM = "abcd";
    private static final PlayerId PLAYER = new PlayerId(1);

    // a point a some metres north and east of origin.
    private static GeoPoint p (double northMeters, double eastMeters) {
        double lat = ORIGIN_LAT + northMeters / 111320;
        double lng = ORIGIN_LNG + eastMeters / (111320 * Math.cos(Math.toRadians(ORIGIN_LAT)));
        return new GeoPoint(lat, lng);
    }

    private static final CircleBoundary CIRCLE = new CircleBoundary(p(0,0), 200);

    // New player to service isn't revealed
    @Test 
    void unknownPlayerIsNotRevealed() {
        BoundaryAlertService service = new BoundaryAlertService();
        assertFalse(service.isRevealed(ROOM, PLAYER));
    }

    @Test 
    void goingOutChangesZoneButNotReveal() {
        BoundaryAlertService service = new BoundaryAlertService();
        BoundaryAlertService.Change change = service.update(ROOM, PLAYER, CIRCLE, p(250,0), 0);
        assertEquals(BoundaryZone.OUT, change.after().zone());
        assertTrue(change.zoneChanged());
        assertFalse(change.revealChanged());
        assertFalse(service.isRevealed(ROOM, PLAYER));
    }

    @Test 
    void outForTenSecondsRevealed() {
        BoundaryAlertService service = new BoundaryAlertService();
        service.update(ROOM, PLAYER, CIRCLE, p(250, 0), 0);
        BoundaryAlertService.Change change = service.update(ROOM, PLAYER, CIRCLE, p(250, 0), 10000);
        assertFalse(change.zoneChanged());
        assertTrue(change.revealChanged());
        assertTrue(service.isRevealed(ROOM, PLAYER));
    }

    @Test 
    void backInHidesPlayer() {
        BoundaryAlertService service = new BoundaryAlertService();
        service.update(ROOM, PLAYER, CIRCLE, p(250, 0), 0);
        service.update(ROOM, PLAYER, CIRCLE, p(250, 0), 10000);
        service.update(ROOM, PLAYER, CIRCLE, p(0, 0), 11000);
        assertFalse(service.isRevealed(ROOM, PLAYER));
    }

    @Test 
    void noBoundaryNeverReveals(){
        BoundaryAlertService service = new BoundaryAlertService();
        service.update(ROOM, PLAYER, null, p(500, 0), 0);
        service.update(ROOM, PLAYER, null, p(500, 0), 30000);
        assertFalse(service.isRevealed(ROOM, PLAYER));
    }
}
