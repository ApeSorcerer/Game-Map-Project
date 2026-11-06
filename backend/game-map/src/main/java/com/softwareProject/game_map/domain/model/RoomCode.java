package com.softwareProject.game_map.domain.model;

import java.util.Objects;
import java.util.regex.Pattern;

public class RoomCode {
    private static final Pattern VALID_CODE = Pattern.compile("\\d{6}");
    private final String code;

    public RoomCode(String code) {
        if (code == null || !VALID_CODE.matcher(code).matches()) {
            throw new IllegalArgumentException("Room codes must be six digits.");
        }
        this.code = code;
    }
    public String getCode(){
        return code;
    }
    public boolean codeMatches(RoomCode checkedCode){
        return checkedCode != null && equals(checkedCode);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof RoomCode roomCode && code.equals(roomCode.code);
    }

    @Override
    public int hashCode() {
        return Objects.hash(code);
    }

    @Override
    public String toString() {
        return code;
    }

}
