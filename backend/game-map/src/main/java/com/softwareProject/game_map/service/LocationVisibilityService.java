package com.softwareProject.game_map.service;

import com.softwareProject.game_map.model.GameSettings;
import com.softwareProject.game_map.model.Player;
import org.springframework.stereotype.Service;

@Service
public class LocationVisibilityService {

    public boolean canSeePlayer(Player viewer, Player target, GameSettings settings) {
        switch (settings.getLocationVisibility()) {
            case EXACT:
                return true;
            case VICINITY:
                return true;
            case TEAM_ONLY:
                // Teams aren't implemented yet
                //if same team, yes
                return false;
            case NONE:
                return false;
            default:
                return false;
        }
    }

}
