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

@RestController
@CrossOrigin
@RequestMapping("/api/presets")
public class GamePresetController {

    private final GamePresetService gamePresetService;

    public GamePresetController(
            GamePresetService gamePresetService) {
        this.gamePresetService = gamePresetService;
    }

    // GET /api/presets: the defaults followed by the host's own
    @GetMapping
    public List<GamePreset> getAvailablePresets(@CurrentHost HostAccount host) {
        return gamePresetService.getAvailablePresets(host.getId());
    }

    // GET /api/presets/defaults
    @GetMapping("/defaults")
    public List<GamePreset> getDefaultPresets() {
        return gamePresetService.getDefaultPresets();
    }

    // POST /api/presets
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GamePreset createPreset(
            @CurrentHost HostAccount host,
            @RequestBody PresetRequest request) {
        return gamePresetService.createPreset(host.getId(), request.name(), request.settings());
    }

    // GET /api/presets/{id}
    @GetMapping("/{id}")
    public GamePreset getPreset(
            @CurrentHost HostAccount host,
            @PathVariable Long id) {
        return gamePresetService.getPreset(id, host.getId());
    }

    // PUT /api/presets/{id}
    @PutMapping("/{id}")
    public GamePreset updatePreset(
            @CurrentHost HostAccount host,
            @PathVariable Long id,
            @RequestBody PresetRequest request) {
        return gamePresetService.updatePreset(id, host.getId(), request.name(), request.settings());
    }

    // DELETE /api/presets/{id}
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePreset(
            @CurrentHost HostAccount host,
            @PathVariable Long id) {
        gamePresetService.deletePreset(id, host.getId());
    }
}
