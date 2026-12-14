package com.booking.api.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.booking.api.booking.Booking;

public interface BookingRepository extends JpaRepository<Booking, Long> {
    @Query("""
            SELECT COUNT(b) > 0 FROM Booking b
            WHERE b.provider.id = :providerId
             AND b.status <> com.booking.api.booking.BookingStatus.CANCELLED
             AND b.startTime < :end
             AND b.endTime > :start 
        """)
    boolean existsActiveOverlapping(@Param("providerId") Long providerId, @Param("start") Instant start, @Param("end") Instant endTime);

    @Query("""
            SELECT b FROM Booking b
            WHERE b.provider.id = :providerId
             AND b.status <> com.booking.api.booking.BookingStatus.CANCELLED
             AND b.startTime < :end
             AND b.endTime > :start
            ORDER BY b.startTime
        """)
    List<Booking> findActiveRange(@Param("providerId") Long providerId, @Param("start") Instant start, @Param("end") Instant end);

    @Query(value ="SELECT true FROM pg_advisory_xact_lock(:providerId)", nativeQuery = true)
    Boolean lockProviderSchedule(@Param("providerId") Long providerId);

    @EntityGraph (attributePaths = {"service", "provider", "customer"})
    List<Booking> findByCustomerIdOrderByStartTimeDesc(Long customerId);

    @EntityGraph (attributePaths = {"service", "provider", "customer"})
    List<Booking> findByProviderIdOrderByStartTimeDesc(Long providerId);

    @EntityGraph (attributePaths = {"service", "provider", "customer"})
    Optional<Booking> findDetailedById(Long id);
}
