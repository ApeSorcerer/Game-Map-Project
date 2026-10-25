package com.softwareProject.game_map.model;

public class RoomCode {
    private String code;

    public RoomCode(String code) {
        this.code = code;
    }
    public String getCode(){
        return code;
    }
    public boolean codeMatches(RoomCode checkedCode){
        if(this.code.equals(checkedCode.getCode() )){
            return true;
        }
        return false;
    }

}
