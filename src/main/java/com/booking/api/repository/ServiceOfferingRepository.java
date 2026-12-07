package com.booking.api.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.booking.api.service.ServiceOffering;

public interface ServiceOfferingRepository extends JpaRepository<ServiceOffering, Long> {
    List<ServiceOffering> findByProviderIdAndActiveTrueOrderByName(Long providerId);

    @EntityGraph (attributePaths = "provider")
    Optional<ServiceOffering> findWithProviderById(Long id);
}
