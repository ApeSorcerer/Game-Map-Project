package com.softwareProject.game_map.application;

import com.softwareProject.game_map.application.commands.UsePowerupCommand;
import com.softwareProject.game_map.application.ports.PowerupStateRepository;
import com.softwareProject.game_map.application.ports.PowerupNotificationPort;
import com.softwareProject.game_map.application.ports.TaskScheduler;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.Room;

import org.springframework.stereotype.Service;

import java.time.Duration;

@Service
public class PowerupsService {

    private final RoomManager roomManager;
    private final PowerupStateRepository uavStates;
    private final PowerupNotificationPort notificationPort;
    private final TaskScheduler taskScheduler;

    public PowerupsService(
            RoomManager roomManager,
            PowerupStateRepository uavStates,
            PowerupNotificationPort notificationPort,
            TaskScheduler taskScheduler
    ) {
        this.roomManager = roomManager;
        this.uavStates = uavStates;
        this.notificationPort = notificationPort;
        this.taskScheduler = taskScheduler;
    }

    public void usePowerup(UsePowerupCommand command) {

        String roomCode = command.roomCode();

        Room room = roomManager.getRoom(roomCode);

        if (room == null) {
            throw new IllegalArgumentException("Room not found");
        }

        Powerup powerup = command.powerup();

        // Domain validates whether this powerup is allowed.
        room.validatePowerupAllowed(powerup);

        Player player = room.getPlayer(command.playerId());

        if (player == null) {
            throw new IllegalArgumentException("Player not found");
        }

        switch (powerup) {
            case UAV -> activateUavForPlayer(player, roomCode, room);
        }
    }

    private void activateUavForPlayer(
            Player player,
            String roomCode,
            Room room
    ) {

        int duration = room.getSettings().getUAV_duration_seconds();
        int cooldown = room.getSettings().getUAV_cooldown_seconds();

        long activationId = uavStates.activate(
                roomCode,
                player.getId(),
                duration,
                cooldown
        );

        if (activationId == -1) {
            throw new IllegalStateException(
                    "UAV is on cooldown or already active"
            );
        }

        // Schedule the UAV to end after its configured duration.
        taskScheduler.schedule(() -> {

            boolean ended = uavStates.end(
                    roomCode,
                    player.getId(),
                    activationId
            );

            if (ended) {
                notificationPort.powerupEnded(
                        roomCode,
                        player.getId(),
                        Powerup.UAV,
                        cooldown
                );
            }

        }, Duration.ofSeconds(duration));

        notificationPort.powerupActivated(
                roomCode,
                player.getId(),
                Powerup.UAV,
                duration
        );
    }
}