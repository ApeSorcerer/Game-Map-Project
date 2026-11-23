package com.softwareProject.vantage.adapters.persistence;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;

import com.softwareProject.vantage.adapters.persistence.entities.HostSessionJpaEntity;

public interface SpringDataHostSessionRepository extends JpaRepository<HostSessionJpaEntity, String> {

    void deleteByHostIdAndExpiresAtLessThanEqual(Long hostId, Instant now);
}
