package com.booking.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.util.UUID;

import static com.booking.api.TestData.BERLIN;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ApiFlowIntegrationTest {

    @Autowired private WebApplicationContext context;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void fullBookingFlow() throws Exception {
        LocalDate date = LocalDate.now(BERLIN).plusDays(7);
        String startTime = date.atTime(10, 0).atZone(BERLIN).toInstant().toString();

        // Provider registers, sets working hours, creates a service
        MvcResult providerResult = register("PROVIDER");
        String providerToken = token(providerResult);
        long providerId = longAt(providerResult, "$.userId");

        mvc.perform(put("/api/working-hours")
                        .header("Authorization", "Bearer " + providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"dayOfWeek":"%s","startTime":"09:00","endTime":"17:00"}]
                                """.formatted(date.getDayOfWeek())))
                .andExpect(status().isOk());

        MvcResult serviceResult = mvc.perform(post("/api/services")
                        .header("Authorization", "Bearer " + providerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Haircut","durationMinutes":30,"price":25.00}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        long serviceId = longAt(serviceResult, "$.id");

        // Anyone can see free slots without logging in
        mvc.perform(get("/api/providers/{id}/availability", providerId)
                        .param("serviceId", String.valueOf(serviceId))
                        .param("date", date.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].start").exists());

        // Customer books 10:00
        String customerToken = token(register("CUSTOMER"));
        MvcResult bookingResult = mvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(serviceId, startTime)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();
        long bookingId = longAt(bookingResult, "$.id");

        // A second customer trying the same slot gets 409
        String secondCustomerToken = token(register("CUSTOMER"));
        mvc.perform(post("/api/bookings")
                        .header("Authorization", "Bearer " + secondCustomerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bookingJson(serviceId, startTime)))
                .andExpect(status().isConflict());

        // A customer can't confirm; the provider can
        mvc.perform(patch("/api/bookings/{id}/confirm", bookingId)
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mvc.perform(patch("/api/bookings/{id}/confirm", bookingId)
                        .header("Authorization", "Bearer " + providerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMED"));

        // The customer sees it in their list
        mvc.perform(get("/api/bookings/me").header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(bookingId));
    }

    @Test
    void protectedEndpointsRequireToken() throws Exception {
        mvc.perform(get("/api/bookings/me"))
                .andExpect(status().isUnauthorized());

        mvc.perform(get("/api/bookings/me").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotCreateServices() throws Exception {
        String customerToken = token(register("CUSTOMER"));

        mvc.perform(post("/api/services")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Haircut","durationMinutes":30,"price":25.00}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void loginWithWrongPasswordFails() throws Exception {
        String email = uniqueEmail();
        registerWith(email, "CUSTOMER");

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","password":"wrong-password"}
                                """.formatted(email)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        String email = uniqueEmail();
        registerWith(email, "CUSTOMER");

        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, "CUSTOMER")))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidRequestBodyGives400() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"not-an-email","password":"short","fullName":"","role":"CUSTOMER"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminCannotSelfRegister() throws Exception {
        mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(uniqueEmail(), "ADMIN")))
                .andExpect(status().is(422));
    }

    // ---------------------------------------------------------------- helpers

    private MvcResult register(String role) throws Exception {
        return registerWith(uniqueEmail(), role);
    }

    private MvcResult registerWith(String email, String role) throws Exception {
        return mvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson(email, role)))
                .andExpect(status().isCreated())
                .andReturn();
    }

    private static String registerJson(String email, String role) {
        return """
                {"email":"%s","password":"secret123","fullName":"Test User","role":"%s"}
                """.formatted(email, role);
    }

    private static String bookingJson(long serviceId, String startTime) {
        return """
                {"serviceId":%d,"startTime":"%s"}
                """.formatted(serviceId, startTime);
    }

    private static String token(MvcResult result) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private static long longAt(MvcResult result, String path) throws Exception {
        Number value = JsonPath.read(result.getResponse().getContentAsString(), path);
        return value.longValue();
    }

    private static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@test.de";
    }
}
