package com.softwareProject.game_map.application;

import com.softwareProject.game_map.application.ports.ConnectionRegistry;
import com.softwareProject.game_map.application.ports.StormNotificationPort;
import com.softwareProject.game_map.application.ports.TaskScheduler;
import com.softwareProject.game_map.domain.model.CircleBoundary;
import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.GeoPoint;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.RoomCode;
import com.softwareProject.game_map.domain.model.storm.SegmentKind;
import com.softwareProject.game_map.domain.model.storm.StormPace;
import com.softwareProject.game_map.domain.model.storm.StormSegment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// The storm's timer runs on main's TaskScheduler, which can't cancel a task, so stopping a room has to make its
// pending task do nothing when it fires.
class StormServiceTest {
    private static final String CODE = "123456";
    private static final PlayerId HOST = new PlayerId(1);
    private static final long START = 1_730_000_000_000L;

    private record Scheduled(Runnable task, Duration delay) {}

    private final List<Scheduled> scheduled = new ArrayList<>();
    private final TaskScheduler scheduler = (task, delay) -> scheduled.add(new Scheduled(task, delay));
    private final RoomManager roomManager = mock(RoomManager.class);
    private final ConnectionRegistry connections = mock(ConnectionRegistry.class);
    private final StormNotificationPort notifications = mock(StormNotificationPort.class);
    private long now = START;
    private StormService storm;
    private Room room;

    @BeforeEach
    void setUp() {
        Clock clock = new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return Instant.ofEpochMilli(now); }
        };
        storm = new StormService(roomManager, notifications, connections, scheduler, clock);

        room = new Room(new Player(HOST, "Host"), new RoomCode(CODE));
        GameSettings settings = room.getSettings();
        settings.setBoundary(new CircleBoundary(new GeoPoint(53.27, -9.05), 500));
        settings.setStormEnabled(true);
        settings.setStormPace(StormPace.TEST);
        room.updateSettings(HOST, settings);
        room.startGame(HOST, START, 42L);
        when(roomManager.getRoom(CODE)).thenReturn(room);
        when(connections.hasConnections(CODE)).thenReturn(true);
    }

    // runs the one pending task at the time it was due
    private void fireTimer() {
        assertEquals(1, scheduled.size(), "one pending timer");
        Scheduled next = scheduled.remove(0);
        now += next.delay().toMillis();
        next.task().run();
    }

    private StormSegment lastBroadcast(int times) {
        ArgumentCaptor<StormSegment> segment = ArgumentCaptor.forClass(StormSegment.class);
        verify(notifications, times(times)).stormState(eq(CODE), segment.capture(), eq(4), anyLong());
        return segment.getValue();
    }

    @Test
    void announcesEachSegmentAsItBegins() {
        storm.onGameStarted(room);
        StormSegment grace = lastBroadcast(1);
        assertEquals(SegmentKind.GRACE, grace.kind());
        assertEquals(grace.endsAt() - START, scheduled.get(0).delay().toMillis());

        fireTimer();
        StormSegment shrink = lastBroadcast(2);
        assertEquals(SegmentKind.SHRINK, shrink.kind());
        assertEquals(grace.endsAt(), shrink.startsAt());
        assertEquals(shrink.endsAt() - now, scheduled.get(0).delay().toMillis());
    }

    @Test
    void aStoppedRoomsTimerDoesNothingAndAReconnectRestartsIt() {
        storm.onGameStarted(room);
        storm.stop(CODE);
        fireTimer();
        lastBroadcast(1);
        assertEquals(0, scheduled.size());

        storm.onPlayerConnected(room, HOST);
        verify(notifications).stormStateTo(eq(CODE), eq(HOST), any(), anyInt(), anyLong());
        assertEquals(1, scheduled.size());
    }

    @Test
    void stopsWhenNobodyIsConnectedOrTheRoomIsGone() {
        storm.onGameStarted(room);
        when(connections.hasConnections(CODE)).thenReturn(false);
        fireTimer();
        assertEquals(0, scheduled.size());

        when(connections.hasConnections(CODE)).thenReturn(true);
        storm.onPlayerConnected(room, HOST);
        when(roomManager.getRoom(CODE)).thenReturn(null);
        fireTimer();
        assertEquals(0, scheduled.size());
        verify(notifications, times(1)).stormState(anyString(), any(), anyInt(), anyLong());
    }

    @Test
    void aGameWithoutAStormSendsNothing() {
        Room plain = new Room(new Player(HOST, "Host"), new RoomCode("654321"));
        plain.startGame(HOST, START, 42L);
        storm.onGameStarted(plain);
        storm.onPlayerConnected(plain, HOST);
        assertEquals(null, storm.checkLocation(plain, HOST, new GeoPoint(53.27, -9.05), 10));
        verify(notifications, never()).stormState(anyString(), any(), anyInt(), anyLong());
        verify(notifications, never()).stormStatus(anyString(), any(), any());
        assertEquals(0, scheduled.size());
    }
}
