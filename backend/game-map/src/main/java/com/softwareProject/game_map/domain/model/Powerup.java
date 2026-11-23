package com.softwareProject.game_map.domain.model;

/** Power-up types that can be configured or used in a game. */
public enum Powerup {
    UAV, //See everyone
    SeekAndDestroy, //target a specific player, reveal their location
    StormBomb, //place a "gas zone" (fortnite storm zone) anywhere on the map
    Lie // place a pretend location elswhere to decieve opponents
}
