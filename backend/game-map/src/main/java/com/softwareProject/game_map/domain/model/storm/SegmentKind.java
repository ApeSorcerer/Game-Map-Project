package com.softwareProject.game_map.domain.model.storm;

public enum SegmentKind {
    GRACE,      // before the first shrink, zone stays at zone 0
    SHRINK,     // zone shrinks from one circle to the next
    HOLD,       // zone waits, next circle already shown
    MOVE_HOLD,  // final zone pauses before a move
    MOVE        // final zone slides to a new spot
}
