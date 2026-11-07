package com.softwareProject.game_map.application;

import com.softwareProject.game_map.application.commands.UsePowerupCommand;
import com.softwareProject.game_map.application.ports.PowerupStateRepository;
import com.softwareProject.game_map.application.ports.PowerupNotificationPort;
import com.softwareProject.game_map.application.ports.TaskScheduler;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.PlayerId;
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
        room.validatePowerupUse(command.playerId(), command.powerup());

        Player player = room.getPlayer(command.playerId());

        switch (powerup) {
            case UAV -> activateUavForPlayer(player, roomCode, room);
        }
    }

    public void sendCurrentState(String roomCode, PlayerId playerId) {
        PowerupStateRepository.Status status = uavStates.status(roomCode, playerId);
        notificationPort.powerupState(roomCode, playerId, status.active(), status.waitingForVisibility(),
                status.activeSecondsRemaining(), status.cooldownSecondsRemaining());
        if (status.waitingForVisibility()) notificationPort.requestLocationRefresh(roomCode, playerId);
    }

    public void visibilityReady(String roomCode, PlayerId playerId) {
        PowerupStateRepository.Status status = uavStates.status(roomCode, playerId);
        if (!status.waitingForVisibility()) return;
        Room room = roomManager.getRoom(roomCode);
        if (room == null) return;
        Player player = room.getPlayer(playerId);
        if (player != null) beginUavDuration(player, roomCode, room);
    }

    private void activateUavForPlayer(
            Player player,
            String roomCode,
            Room room
    ) {

        int duration = room.getSettings().getUavDurationForTeam(player.getTeamId());
        int cooldown = room.getSettings().getUavCooldownForTeam(player.getTeamId());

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

        notificationPort.powerupActivated(
                roomCode,
                player.getId(),
                Powerup.UAV,
                duration
        );
        notificationPort.requestLocationRefresh(roomCode, player.getId());
    }

    private void beginUavDuration(Player player, String roomCode, Room room) {
        int duration = room.getSettings().getUavDurationForTeam(player.getTeamId());
        int cooldown = room.getSettings().getUavCooldownForTeam(player.getTeamId());
        PowerupStateRepository.Status status = uavStates.status(roomCode, player.getId());
        if (!status.waitingForVisibility()) return;
        // A matching pending activation is transitioned exactly once by startDuration.
        long activationId = uavStates.startDuration(roomCode, player.getId());
        if (activationId < 0) return;

        // Schedule the effect to end only after a fresh location has reached the requester.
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

        notificationPort.powerupStarted(roomCode, player.getId(), duration, cooldown);
    }
}
