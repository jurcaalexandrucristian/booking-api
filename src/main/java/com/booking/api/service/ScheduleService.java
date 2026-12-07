package com.booking.api.service;

import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.booking.api.common.WorkingHoursRequest;
import com.booking.api.common.WorkingHoursResponse;
import com.booking.api.handler.BusinessRuleException;
import com.booking.api.handler.NotFoundException;
import com.booking.api.repository.UserRepository;
import com.booking.api.repository.WorkingHoursRepository;
import com.booking.api.schedule.WorkingHours;
import com.booking.api.user.User;

@Service 
public class ScheduleService {
    private final WorkingHoursRepository workingHoursRepository;
    private final UserRepository userRepository;

    public ScheduleService(WorkingHoursRepository workingHoursRepository, UserRepository userRepository) {
        this.workingHoursRepository = workingHoursRepository;
        this.userRepository = userRepository;
    }

    @Transactional (readOnly = true)
    public List<WorkingHoursResponse> getWeek(Long providerId) {
        return workingHoursRepository.findByProviderIdOrderByDayOfWeekAscStartTimeAsc(providerId).stream()
                                .map(WorkingHoursResponse::from)
                                .toList();
    }

    @Transactional
    public List<WorkingHoursResponse> replaceWeek(Long providerId, List<WorkingHoursRequest> blocks) {
        User provider = userRepository.findById(providerId)
                    .orElseThrow(() -> NotFoundException.of("User", providerId));
        if (!provider.isProvider())
            throw new BusinessRuleException("Only providers have working hours");
        requireNoOverlaps(blocks);
        workingHoursRepository.deleteAllForProvider(providerId);
        List<WorkingHours> saved = workingHoursRepository.saveAll(blocks.stream()
                .map(block -> new WorkingHours(provider, block.dayOfWeek(), block.startTime(), block.endTime()))
                .toList());
        return saved.stream()
                .sorted(Comparator.comparing(WorkingHours::getDayOfWeek).thenComparing(WorkingHours::getStartTime))
                .map(WorkingHoursResponse::from)
                .toList();
    }

    private static void requireNoOverlaps(List<WorkingHoursRequest> blocks) {
        Map<DayOfWeek, List<WorkingHoursRequest>> blocksByDay = blocks.stream()
                .collect(Collectors.groupingBy(WorkingHoursRequest::dayOfWeek));
        blocksByDay.forEach((day, dayBlocks) -> {
            List<WorkingHoursRequest> sortedBlocks = dayBlocks.stream()
                    .sorted(Comparator.comparing(WorkingHoursRequest::startTime))
                    .toList();
            for (int i = 0; i < sortedBlocks.size() - 1; i++)
                if (sortedBlocks.get(i).startTime().isBefore(sortedBlocks.get(i -1).endTime()))
                    throw new BusinessRuleException("Overlapping working hours for " + day);
        });
    }
}
