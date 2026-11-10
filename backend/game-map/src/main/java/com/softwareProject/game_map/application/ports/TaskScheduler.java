package com.softwareProject.game_map.application.ports;

import java.time.Duration;

public interface TaskScheduler {

    void schedule(Runnable task, Duration delay);
}