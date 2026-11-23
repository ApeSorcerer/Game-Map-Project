package com.softwareProject.game_map.application;

import com.softwareProject.game_map.application.commands.UsePowerupCommand;
import com.softwareProject.game_map.application.ports.PowerupStateRepository;
import com.softwareProject.game_map.application.ports.SeekAndDestroyTargetRepository;
import com.softwareProject.game_map.application.ports.PowerupNotificationPort;
import com.softwareProject.game_map.application.ports.TaskScheduler;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.domain.model.Powerup;
import com.softwareProject.game_map.domain.model.Room;
import com.softwareProject.game_map.domain.model.GameStatus;

import org.springframework.stereotype.Service;

import java.time.Duration;

/** Coordinates power-up use, activation timing, state updates, and player notifications. */
@Service
public class PowerupsService {

    private final RoomManager roomManager;
    private final PowerupStateRepository powerupStates;
    private final SeekAndDestroyTargetRepository seekAndDestroyTargets;
    private final PowerupNotificationPort notificationPort;
    private final TaskScheduler taskScheduler;

    /** Creates the service with room access, state storage, scheduling, and notification dependencies. */
    public PowerupsService(
            RoomManager roomManager,
            PowerupStateRepository powerupStates,
            SeekAndDestroyTargetRepository seekAndDestroyTargets,
            PowerupNotificationPort notificationPort,
            TaskScheduler taskScheduler
    ) {
        this.roomManager = roomManager;
        this.powerupStates = powerupStates;
        this.seekAndDestroyTargets = seekAndDestroyTargets;
        this.notificationPort = notificationPort;
        this.taskScheduler = taskScheduler;
    }

    /** Validates a requested power-up and starts its effect for the requesting player. */
    public void usePowerup(UsePowerupCommand command) {

        String roomCode = command.roomCode();

        Room room = roomManager.getRoom(roomCode);

        if (room == null) {
            throw new IllegalArgumentException("Room not found");
        }
        if (room.getStatus() == GameStatus.FINISHED) throw new IllegalStateException("The game has finished");

        Powerup powerup = command.powerup();

        // Domain validates whether this powerup is allowed.
        room.validatePowerupUse(command.playerId(), command.powerup());

        Player player = room.getPlayer(command.playerId());

        switch (powerup) {
            case UAV -> activateUavForPlayer(player, roomCode, room);
            case SeekAndDestroy -> activateSeekAndDestroy(command, player, room);
            default -> throw new IllegalArgumentException("This powerup is not implemented yet");
        }
    }

    /** Sends the current supported power-up status to a player after they connect. */
    public void sendCurrentState(String roomCode, PlayerId playerId) {
        for (Powerup powerup : new Powerup[] { Powerup.UAV, Powerup.SeekAndDestroy }) {
            PowerupStateRepository.Status status = powerupStates.status(roomCode, playerId, powerup);
            SeekAndDestroyTargetRepository.Target target = powerup == Powerup.SeekAndDestroy && status.active()
                    ? seekAndDestroyTargets.getTarget(roomCode, playerId) : null;
            notificationPort.powerupState(roomCode, playerId, powerup, status.active(), status.waitingForVisibility(),
                    target == null ? null : target.playerId(),
                    status.activeSecondsRemaining(), status.cooldownSecondsRemaining());
            if (powerup == Powerup.UAV && status.waitingForVisibility()) {
                notificationPort.requestLocationRefresh(roomCode, playerId);
            }
        }
    }

    /** Starts a pending UAV duration once the required fresh location visibility is ready. */
    public void visibilityReady(String roomCode, PlayerId playerId) {
        PowerupStateRepository.Status status = powerupStates.status(roomCode, playerId, Powerup.UAV);
        if (!status.waitingForVisibility()) return;
        Room room = roomManager.getRoom(roomCode);
        if (room == null || room.getStatus() != GameStatus.IN_PROGRESS) return;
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

        long activationId = powerupStates.activate(
                roomCode,
                player.getId(),
                Powerup.UAV,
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
        if (room.getPlayers().stream().noneMatch(other -> !other.getId().equals(player.getId()))) {
            beginUavDuration(player, roomCode, room);
        }
    }

    private void beginUavDuration(Player player, String roomCode, Room room) {
        int duration = room.getSettings().getUavDurationForTeam(player.getTeamId());
        int cooldown = room.getSettings().getUavCooldownForTeam(player.getTeamId());
        PowerupStateRepository.Status status = powerupStates.status(roomCode, player.getId(), Powerup.UAV);
        if (!status.waitingForVisibility()) return;
        // A matching pending activation is transitioned exactly once by startDuration.
        long activationId = powerupStates.startDuration(roomCode, player.getId(), Powerup.UAV);
        if (activationId < 0) return;

        // Schedule the effect to end only after a fresh location has reached the requester.
        taskScheduler.schedule(() -> {

            boolean ended = powerupStates.end(
                    roomCode,
                    player.getId(),
                    Powerup.UAV,
                    activationId
            );

            if (ended) {
                notificationPort.powerupEnded(
                        roomCode,
                        player.getId(),
                        Powerup.UAV,
                        cooldown,
                        null
                );
            }

        }, Duration.ofSeconds(duration));

        notificationPort.powerupStarted(roomCode, player.getId(), Powerup.UAV, duration, cooldown);
    }

    private void activateSeekAndDestroy(UsePowerupCommand command, Player seeker, Room room) {
        PlayerId targetId = command.targetPlayerId();
        Player target = targetId == null ? null : room.getPlayer(targetId);
        if (target == null || target.getId().equals(seeker.getId())) {
            throw new IllegalArgumentException("Choose another player as the Seek and Destroy target");
        }

        int duration = room.getSettings().getSeekAndDestroyDurationForTeam(seeker.getTeamId());
        int cooldown = room.getSettings().getSeekAndDestroyCooldownForTeam(seeker.getTeamId());
        String roomCode = command.roomCode();
        long activationId = powerupStates.activate(roomCode, seeker.getId(), Powerup.SeekAndDestroy, duration, cooldown);
        if (activationId == -1) throw new IllegalStateException("Seek and Destroy is on cooldown or already active");

        seekAndDestroyTargets.setTarget(roomCode, seeker.getId(), targetId, activationId);
        long startedActivation = powerupStates.startDuration(roomCode, seeker.getId(), Powerup.SeekAndDestroy);
        if (startedActivation < 0) {
            seekAndDestroyTargets.clearTarget(roomCode, seeker.getId(), activationId);
            throw new IllegalStateException("Could not start Seek and Destroy");
        }

        taskScheduler.schedule(() -> {
            if (powerupStates.end(roomCode, seeker.getId(), Powerup.SeekAndDestroy, startedActivation)) {
                seekAndDestroyTargets.clearTarget(roomCode, seeker.getId(), startedActivation);
                notificationPort.powerupEnded(roomCode, seeker.getId(), Powerup.SeekAndDestroy, cooldown, targetId);
            }
        }, Duration.ofSeconds(duration));
        notificationPort.powerupStarted(roomCode, seeker.getId(), Powerup.SeekAndDestroy, duration, cooldown);
        notificationPort.requestLocationRefresh(roomCode, seeker.getId());
    }
}
