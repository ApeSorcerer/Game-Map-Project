package com.softwareProject.game_map.adapters.http;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.softwareProject.game_map.application.GamePresetService;
import com.softwareProject.game_map.domain.model.GamePreset;
import com.softwareProject.game_map.domain.model.HostAccount;

/**
 * REST endpoints for game presets under {@code /api/presets}.
 * <p>
 * Every endpoint except {@code GET /api/presets/defaults} needs a signed-in host, and responds 401 Unauthorized
 * without one. Hosts can read the defaults but only change their own presets: anything else gives 403 Forbidden.
 * An unknown id gives 404 Not Found, and an invalid preset gives 400 Bad Request.
 */
@RestController
@CrossOrigin
@RequestMapping("/api/presets")
public class GamePresetController {

    private final GamePresetService gamePresetService;

    /**
     * Creates the controller.
     *
     * @param gamePresetService the preset use cases
     */
    public GamePresetController(
            GamePresetService gamePresetService) {
        this.gamePresetService = gamePresetService;
    }

    /**
     * {@code GET /api/presets}: lists the presets the signed-in host can use, the defaults followed by their own.
     *
     * @param host the signed-in host
     * @return the default presets, then the host's custom presets
     */
    @GetMapping
    public List<GamePreset> getAvailablePresets(@CurrentHost HostAccount host) {
        return gamePresetService.getAvailablePresets(host.getId());
    }

    /**
     * {@code GET /api/presets/defaults}: lists the built-in default presets. No sign-in is needed.
     *
     * @return every default preset
     */
    @GetMapping("/defaults")
    public List<GamePreset> getDefaultPresets() {
        return gamePresetService.getDefaultPresets();
    }

    /**
     * {@code POST /api/presets}: creates a custom preset owned by the signed-in host. Responds 201 Created.
     *
     * @param host    the signed-in host, who becomes the owner
     * @param request the preset's name and settings
     * @return the saved preset, with its new id
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GamePreset createPreset(
            @CurrentHost HostAccount host,
            @RequestBody PresetRequest request) {
        return gamePresetService.createPreset(host.getId(), request.name(), request.settings());
    }

    /**
     * {@code GET /api/presets/{id}}: gets a default preset or one of the signed-in host's own.
     *
     * @param host the signed-in host
     * @param id   the preset's id
     * @return the preset
     */
    @GetMapping("/{id}")
    public GamePreset getPreset(
            @CurrentHost HostAccount host,
            @PathVariable Long id) {
        return gamePresetService.getPreset(id, host.getId());
    }

    /**
     * {@code PUT /api/presets/{id}}: replaces the name and settings of one of the signed-in host's presets.
     *
     * @param host    the signed-in host
     * @param id      the preset's id
     * @param request the new name and settings
     * @return the updated preset
     */
    @PutMapping("/{id}")
    public GamePreset updatePreset(
            @CurrentHost HostAccount host,
            @PathVariable Long id,
            @RequestBody PresetRequest request) {
        return gamePresetService.updatePreset(id, host.getId(), request.name(), request.settings());
    }

    /**
     * {@code DELETE /api/presets/{id}}: deletes one of the signed-in host's presets. Responds 204 No Content.
     *
     * @param host the signed-in host
     * @param id   the preset's id
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePreset(
            @CurrentHost HostAccount host,
            @PathVariable Long id) {
        gamePresetService.deletePreset(id, host.getId());
    }
}
