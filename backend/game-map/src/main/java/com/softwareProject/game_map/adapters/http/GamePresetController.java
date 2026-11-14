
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.softwareProject.game_map.domain.model.GamePreset;
import com.softwareProject.game_map.domain.model.PlayerId;
import com.softwareProject.game_map.application.GamePresetService;

@RestController
@CrossOrigin
@RequestMapping("/api/presets")
public class GamePresetController {

    private final GamePresetService gamePresetService;

    public GamePresetController(
            GamePresetService gamePresetService) {
        this.gamePresetService = gamePresetService;
    }

    // GET /api/presets?hostId=...
    @GetMapping
    public List<GamePreset> getAvailablePresets(
            @RequestParam long hostId) {
        return gamePresetService.getAvailablePresets(new PlayerId(hostId));
    }

    // GET /api/presets/all (admin use)
    @GetMapping("/all")
    public List<GamePreset> getAllPresets() {
        return gamePresetService.getAllPresets();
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
            @RequestBody GamePreset preset) {
        return gamePresetService.createPreset(preset);
    }

    // GET /api/presets/host/{hostId}
    @GetMapping("/host/{hostId}")
    public List<GamePreset> getPresetsByHost(
            @PathVariable long hostId) {
        return gamePresetService.getPresetsByHost(new PlayerId(hostId));
    }

    // GET /api/presets/{id}
    @GetMapping("/{id}")
    public GamePreset getPreset(@PathVariable Long id) {
        return gamePresetService.getPreset(id);
    }

    // PUT /api/presets/{id}
    @PutMapping("/{id}")
    public GamePreset updatePreset(
            @PathVariable Long id,
            @RequestBody GamePreset preset) {
        return gamePresetService.updatePreset(id, preset);
    }

    // DELETE /api/presets/{id}?hostId=...
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePreset(
            @PathVariable Long id,
            @RequestParam long hostId) {
        gamePresetService.deletePreset(id, new PlayerId(hostId));
    }
}
