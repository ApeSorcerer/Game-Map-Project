package com.softwareProject.game_map.infrastructure.config;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/** Removes the legacy account foreign key so rooms can be hosted by anonymous players. */
@Configuration
public class RoomHostAccountConstraintMigration {

    @Bean
    ApplicationRunner dropRoomHostAccountConstraint(JdbcTemplate jdbcTemplate) {
        return args -> jdbcTemplate.execute(
                "ALTER TABLE game_rooms DROP CONSTRAINT IF EXISTS fk_game_rooms_host"
        );
    }
}
