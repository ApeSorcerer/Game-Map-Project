package com.softwareProject.game_map.model;

public interface GameSessionRepository {
    public boolean save(Room room); //for now roon, later refactor to GameSession
    public Room findByRoomCode(RoomCode roomCode);
    public boolean delete(Room room);
}
