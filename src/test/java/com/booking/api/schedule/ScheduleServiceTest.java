package com.booking.api.schedule;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.booking.api.common.WorkingHoursRequest;
import com.booking.api.common.WorkingHoursResponse;
import com.booking.api.handler.BusinessRuleException;
import com.booking.api.repository.UserRepository;
import com.booking.api.repository.WorkingHoursRepository;
import com.booking.api.service.ScheduleService;
import com.booking.api.user.Role;
import com.booking.api.user.User;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static com.booking.api.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock private WorkingHoursRepository repository;
    @Mock private UserRepository users;
    @InjectMocks private ScheduleService scheduleService;

    private final User provider = user(1, Role.PROVIDER);

    @Test
    void acceptsBlocksThatTouch() {
        when(users.findById(1L)).thenReturn(Optional.of(provider));
        when(repository.saveAll(ArgumentMatchers.<WorkingHours>anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<WorkingHoursResponse> saved = scheduleService.replaceWeek(1L, List.of(
                block(DayOfWeek.MONDAY, 12, 17),
                block(DayOfWeek.MONDAY, 9, 12)));

        assertThat(saved).hasSize(2);
        assertThat(saved.get(0).startTime()).isEqualTo(LocalTime.of(9, 0)); // sorted
        verify(repository).deleteAllForProvider(1L);
    }

    @Test
    void rejectsOverlappingBlocksOnSameDay() {
        when(users.findById(1L)).thenReturn(Optional.of(provider));

        assertThatThrownBy(() -> scheduleService.replaceWeek(1L, List.of(
                block(DayOfWeek.MONDAY, 9, 13),
                block(DayOfWeek.MONDAY, 12, 17))))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("MONDAY");
        verify(repository, never()).deleteAllForProvider(anyLong());
    }

    @Test
    void customersHaveNoWorkingHours() {
        when(users.findById(2L)).thenReturn(Optional.of(user(2, Role.CUSTOMER)));

        assertThatThrownBy(() -> scheduleService.replaceWeek(2L, List.of(block(DayOfWeek.MONDAY, 9, 17))))
                .isInstanceOf(BusinessRuleException.class);
    }

    private static WorkingHoursRequest block(DayOfWeek day, int fromHour, int toHour) {
        return new WorkingHoursRequest(day, LocalTime.of(fromHour, 0), LocalTime.of(toHour, 0));
    }
}
