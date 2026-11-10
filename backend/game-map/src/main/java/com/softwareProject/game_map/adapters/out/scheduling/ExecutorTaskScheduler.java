package com.softwareProject.game_map.adapters.out.scheduling;

import com.softwareProject.game_map.application.ports.TaskScheduler;

import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Component
public class ExecutorTaskScheduler implements TaskScheduler {

    private final ScheduledExecutorService scheduler =
            Executors.newScheduledThreadPool(2);

    @Override
    public void schedule(Runnable task, Duration delay) {

        scheduler.schedule(
                task,
                delay.toMillis(),
                TimeUnit.MILLISECONDS
        );
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdown();
    }
}