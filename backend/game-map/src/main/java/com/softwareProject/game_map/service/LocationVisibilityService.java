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
                //TODO uav should maybe give exact location instead ofvicinity
                return true;
            case TEAM_ONLY:
                //team 0 is no team and set automatically. we dont want teamless player seeing eachother
                if (viewer.isUavActive() && viewer.getId() != target.getId()){
                    return true;
                }
                if (viewer.getTeamId()==target.getTeamId() && viewer.getTeamId()!=0){
                    return true;
                }
            case NONE:
                if (viewer.isUavActive() && viewer.getId() != target.getId()){
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

}
