package com.booking.api.service;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.booking.api.booking.Booking;
import com.booking.api.common.BookingRequest;
import com.booking.api.common.BookingResponse;
import com.booking.api.handler.BookingConflictException;
import com.booking.api.handler.ForbiddenException;
import com.booking.api.handler.NotFoundException;
import com.booking.api.repository.BookingRepository;
import com.booking.api.repository.ServiceOfferingRepository;
import com.booking.api.repository.UserRepository;
import com.booking.api.schedule.WorkingHoursChecker;
import com.booking.api.user.Role;
import com.booking.api.user.User;

@Service 
public class BookingService {
    private static final String OVERLAP_CONTRAINT = "no_overlapping_bookings";
    private final BookingRepository bookingRepository;
    private final ServiceOfferingRepository serviceOfferingRepository;
    private final UserRepository userRepository;
    private final WorkingHoursChecker workingHoursChecker;
    private final Clock clock;

    public BookingService(BookingRepository bookings, ServiceOfferingRepository services, UserRepository users, WorkingHoursChecker checker, Clock clock) {
        this.bookingRepository = bookings;
        this.serviceOfferingRepository = services;
        this.userRepository = users;
        this.workingHoursChecker = checker;
        this.clock = clock;
    }

    @Transactional
    public BookingResponse create(Long customerId, BookingRequest request) {
        User customer = userRepository.findById(customerId)
            .orElseThrow(() -> NotFoundException.of("User", customerId));
        ServiceOffering service = serviceOfferingRepository.findWithProviderById(request.serviceId())
            .orElseThrow(() -> NotFoundException.of("Service", request.serviceId()));
        Instant now = clock.instant();
        Booking booking = Booking.create(customer, service, request.startTime(), request.notes(), now);
        Long providerId = service.getProvider().getId();
        workingHoursChecker.requireWithinWorkingHours(providerId, booking.getStartTime(), booking.getEndTime());
        bookingRepository.lockProviderSchedule(providerId);

        if (bookingRepository.existsActiveOverlapping(providerId, booking.getStartTime(), booking.getEndTime()))
            throw new BookingConflictException("This slot is already booked.");

        try {
            bookingRepository.saveAndFlush(booking);
        } catch (DataIntegrityViolationException exception) {
            if (isOverlapViolation(exception))
                throw new BookingConflictException("This slot was just booked by someone else");
            throw exception;
        }
        return BookingResponse.from(booking);
    }

    @Transactional 
    public BookingResponse confirm(Long bookingId, Long actorId) {
        Booking booking = load(bookingId);
        User actor = loadUser(actorId);
        boolean isOwnProvider = booking.getProvider().getId().equals(actorId);
        if (!isOwnProvider && actor.getRole() != Role.ADMIN)
            throw new ForbiddenException("Only the provider can confirm this booking");
        booking.confirm();
        return BookingResponse.from(booking);
    }

    @Transactional 
    public BookingResponse cancel(Long bookingId, Long actorId) {
        Booking booking = load(bookingId);
        User actor = loadUser(actorId);

        if (actor.getRole() == Role.ADMIN || booking.getProvider().getId().equals(actorId))
            booking.cancel();
        else if (booking.getCustomer().getId().equals(actorId))
            booking.cancelByCustomer(clock.instant());
        else
            throw new ForbiddenException("You cannot cancel this booking");
        return BookingResponse.from(booking);
    }

    @Transactional (readOnly = true)
    public BookingResponse get(Long bookingId, Long actorId) {
        Booking booking = load(bookingId);
        User actor = loadUser(actorId);
        boolean isInvolved = booking.getCustomer().getId().equals(actorId)
            || booking.getProvider().getId().equals(actorId);
        
        if (!isInvolved && actor.getRole() != Role.ADMIN)
            throw NotFoundException.of("Booking", bookingId);
        return BookingResponse.from(booking);
    }

    @Transactional (readOnly = true)
    public List<BookingResponse> findForCustomer(Long customerId) {
        return bookingRepository.findByCustomerIdOrderByStartTimeDesc(customerId)
            .stream()
            .map(BookingResponse::from)
            .toList();
    }

    @Transactional (readOnly = true)
    public List<BookingResponse> findForProvider(Long providerId) {
        return bookingRepository.findByProviderIdOrderByStartTimeDesc(providerId)
            .stream()
            .map(BookingResponse::from)
            .toList();
    }

    private Booking load(Long bookingId) {
        return bookingRepository.findDetailedById(bookingId)
            .orElseThrow(() -> NotFoundException.of("Booking", bookingId));
    }

    private User loadUser(Long userId) {
        return userRepository.findById(userId)
            .orElseThrow(() -> NotFoundException.of("User", userId));
    }

    private static boolean isOverlapViolation(DataIntegrityViolationException exception) {
        Throwable throwable = exception;
        while (throwable != null) {
            if (throwable.getMessage() != null && throwable.getMessage().contains(OVERLAP_CONTRAINT))
                return true;
            throwable = throwable.getCause();
        }
        return false;
    }
}
