package com.softwareProject.game_map.domain.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class PlayerBoundaryStateTest {
    
    // test initial state
    @Test 
    void initialStateIsHidden(){
        PlayerBoundaryState state = PlayerBoundaryState.initial();
        assertEquals(BoundaryZone.SAFE, state.zone());
        assertNull(state.outSinceMillis());
        assertFalse(state.revealed());
    }

    @Test 
    void outStartsTimerButNotRevealed() {
        PlayerBoundaryState state = PlayerBoundaryState.initial().next(BoundaryZone.OUT, 1000);
        assertEquals(BoundaryZone.OUT, state.zone());
        assertEquals(1000L, state.outSinceMillis());
        assertFalse(state.revealed());
    }

    @Test 
    void outButNotRevealedAtEdge(){
        PlayerBoundaryState state = PlayerBoundaryState.initial()
            .next(BoundaryZone.OUT, 0)
            .next(BoundaryZone.OUT, 9999);
        assertEquals(0L, state.outSinceMillis());
        assertFalse(state.revealed());
    }

    @Test 
    void outFor10SecondsRevealed() {
        PlayerBoundaryState state = PlayerBoundaryState.initial()
            .next(BoundaryZone.OUT, 0)
            .next(BoundaryZone.OUT, 10000);
        assertTrue(state.revealed());
    }

    @Test 
    void backInsideToleranceHidesAndResetsTimer(){
        PlayerBoundaryState state = PlayerBoundaryState.initial()
            .next(BoundaryZone.OUT, 0)
            .next(BoundaryZone.OUT, 9999)
            .next(BoundaryZone.NEAR_EDGE, 11000);
        assertEquals(BoundaryZone.NEAR_EDGE, state.zone());
        assertNull(state.outSinceMillis());
        assertFalse(state.revealed());  
    }

    // stepping out and then back in resets the time
    @Test 
    void backInsideRestartsTimer() {
        PlayerBoundaryState state = PlayerBoundaryState.initial()
            .next(BoundaryZone.OUT, 0)
            .next(BoundaryZone.NEAR_EDGE, 8000)
            .next(BoundaryZone.OUT, 9000)
            .next(BoundaryZone.OUT, 15000);
        assertEquals(9000L, state.outSinceMillis());
        assertFalse(state.revealed());
    }
}

