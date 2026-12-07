package com.booking.api.demo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.booking.api.repository.ServiceOfferingRepository;
import com.booking.api.repository.UserRepository;
import com.booking.api.repository.WorkingHoursRepository;
import com.booking.api.schedule.WorkingHours;
import com.booking.api.service.ServiceOffering;
import com.booking.api.user.Role;
import com.booking.api.user.User;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Seeds two providers and a customer so visitors of the live demo can try the API
 * right away. Runs only with the "demo" profile, and only if the data isn't there yet.
 *
 * Demo logins (password for all: demo1234):
 *   anna@example.com      provider: hair salon
 *   max@example.com       provider: math tutoring
 *   customer@example.com  customer
 */
@Component
@Profile("demo")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);

    static final String DEMO_PASSWORD = "demo1234";
    static final String ANNA_EMAIL = "anna@example.com";

    private final UserRepository users;
    private final ServiceOfferingRepository services;
    private final WorkingHoursRepository workingHours;
    private final PasswordEncoder passwordEncoder;

    public DemoDataLoader(UserRepository users,
                          ServiceOfferingRepository services,
                          WorkingHoursRepository workingHours,
                          PasswordEncoder passwordEncoder) {
        this.users = users;
        this.services = services;
        this.workingHours = workingHours;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByEmail(ANNA_EMAIL)) {
            log.info("Demo data already present, skipping");
            return;
        }

        String hash = passwordEncoder.encode(DEMO_PASSWORD);
        User anna = users.save(new User(ANNA_EMAIL, hash, "Anna's Hair Studio", Role.PROVIDER));
        User max = users.save(new User("max@example.com", hash, "Max Math Tutoring", Role.PROVIDER));
        users.save(new User("customer@example.com", hash, "Demo Customer", Role.CUSTOMER));

        services.saveAll(List.of(
                new ServiceOffering(anna, "Haircut", "Wash, cut and style", 30, new BigDecimal("25.00")),
                new ServiceOffering(anna, "Coloring", "Full color with consultation", 90, new BigDecimal("65.00")),
                new ServiceOffering(anna, "Beard trim", "Quick beard shape-up", 15, new BigDecimal("12.00")),
                new ServiceOffering(max, "Math lesson", "School math, grades 5-13", 60, new BigDecimal("40.00")),
                new ServiceOffering(max, "Exam preparation", "Abitur and final exam practice", 90, new BigDecimal("55.00"))));

        List<WorkingHours> hours = new ArrayList<>();
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
            hours.add(new WorkingHours(anna, day, LocalTime.of(9, 0), LocalTime.of(13, 0)));
            hours.add(new WorkingHours(anna, day, LocalTime.of(14, 0), LocalTime.of(18, 0)));
        }
        hours.add(new WorkingHours(anna, DayOfWeek.SATURDAY, LocalTime.of(10, 0), LocalTime.of(14, 0)));
        for (DayOfWeek day : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY)) {
            hours.add(new WorkingHours(max, day, LocalTime.of(15, 0), LocalTime.of(20, 0)));
        }
        workingHours.saveAll(hours);

        log.info("Demo data created: 2 providers, 1 customer, 5 services");
    }
}
