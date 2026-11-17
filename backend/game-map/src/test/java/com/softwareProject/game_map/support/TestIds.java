package com.softwareProject.game_map.support;

import java.util.concurrent.ThreadLocalRandom;

import com.softwareProject.game_map.domain.model.PlayerId;

/** Ids for rows tests insert directly, random so tests sharing one database never collide. */
public final class TestIds {

    // Host ids go to the browser as JSON numbers, so the application keeps them within Number.MAX_SAFE_INTEGER.
    public static final long MAX_SAFE_ID = (1L << 53) - 1;

    private TestIds() {
    }

    public static PlayerId randomHostId() {
        return new PlayerId(ThreadLocalRandom.current().nextLong(1, MAX_SAFE_ID + 1));
    }
}
