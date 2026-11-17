package com.softwareProject.game_map.support;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;

/**
 * Starts the whole application (real controllers, services, JPA adapters, BCrypt, token hashing) against
 * the in-memory database from {@code application-integration-test.properties}.
 *
 * <p>Every class carrying this annotation shares one cached application context and one database, so
 * tests stay independent by creating their own uniquely named hosts rather than by wiping tables.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("integration-test")
public @interface IntegrationTest {
}
