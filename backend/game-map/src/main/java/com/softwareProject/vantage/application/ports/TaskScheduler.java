package com.softwareProject.vantage.application.ports;

import java.time.Duration;

public interface TaskScheduler {

    void schedule(Runnable task, Duration delay);
}