package com.softwareProject.vantage.adapters.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.softwareProject.vantage.adapters.persistence.entities.HostAccountJpaEntity;

public interface SpringDataHostAccountRepository extends JpaRepository<HostAccountJpaEntity, Long> {

    Optional<HostAccountJpaEntity> findByUsername(String username);
}
