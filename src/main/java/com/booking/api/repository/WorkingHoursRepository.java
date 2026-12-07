package com.booking.api.repository;

import java.time.DayOfWeek;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.booking.api.schedule.WorkingHours;

public interface WorkingHoursRepository extends JpaRepository<WorkingHours, Long> {
    List<WorkingHours> findByProviderIdAndDayOfWeekOrderByStartTime(Long providerId, DayOfWeek dayOfWeek);
    List<WorkingHours> findByProviderIdOrderByDayOfWeekAscStartTimeAsc(Long providerId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM WorkingHours wh WHERE wh.provider.id = :providerId")
    void deleteAllForProvider(@Param("providerId") Long providerId);
}
