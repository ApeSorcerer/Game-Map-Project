package com.softwareProject.game_map.application;

import com.softwareProject.game_map.domain.model.GameSettings;
import com.softwareProject.game_map.domain.model.Player;
import com.softwareProject.game_map.adapters.persistence.UavStateRegistry;
import org.springframework.stereotype.Service;

@Service
public class LocationVisibilityService {
    private final UavStateRegistry uavStates;
    public LocationVisibilityService(UavStateRegistry uavStates) { this.uavStates = uavStates; }

    public boolean canSeePlayer(String roomCode, Player viewer, Player target, GameSettings settings) {
        switch (settings.getLocationVisibility()) {
            case EXACT:
                return true;
            case VICINITY:
                //TODO uav should maybe give exact location instead ofvicinity
                return true;
            case TEAM_ONLY:
                //team 0 is no team and set automatically. we dont want teamless player seeing eachother
                if (uavStates.isActive(roomCode, viewer.getId()) && viewer.getId() != target.getId()){
                    return true;
                }
                if (viewer.getTeamId()==target.getTeamId() && viewer.getTeamId()!=0){
                    return true;
                }
            case NONE:
                if (uavStates.isActive(roomCode, viewer.getId()) && viewer.getId() != target.getId()){
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

}
