package com.university.registration.controller;

import com.university.registration.dto.CreateRegistrationRequest;
import com.university.registration.dto.RegistrationResponse;
import com.university.registration.service.DuplicateRegistrationException;
import com.university.registration.service.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RegistrationController.class)
class RegistrationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RegistrationService registrationService;

    @Test
    void register_returns201Created() throws Exception {
        RegistrationResponse response = new RegistrationResponse(
                1L, "notif-001", "SV001", "INT3306", 3, Instant.parse("2026-12-17T00:00:00Z"));
        when(registrationService.register(any(CreateRegistrationRequest.class))).thenReturn(response);

        mockMvc.perform(post("/api/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studentId": "SV001",
                                  "courseId": "INT3306",
                                  "credits": 3
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationId").value("notif-001"))
                .andExpect(jsonPath("$.studentId").value("SV001"))
                .andExpect(jsonPath("$.courseId").value("INT3306"))
                .andExpect(jsonPath("$.credits").value(3));
    }

    @Test
    void register_returns400OnInvalidPayload() throws Exception {
        mockMvc.perform(post("/api/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studentId": "",
                                  "courseId": "INT3306",
                                  "credits": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid Registration Request"));
    }

    @Test
    void register_returns409OnDuplicateRegistration() throws Exception {
        when(registrationService.register(any(CreateRegistrationRequest.class)))
                .thenThrow(new DuplicateRegistrationException("SV001", "INT3306"));

        mockMvc.perform(post("/api/registrations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "studentId": "SV001",
                                  "courseId": "INT3306",
                                  "credits": 3
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Duplicate Course Registration"));
    }

    @Test
    void getRegistrations_returns200WithRecords() throws Exception {
        RegistrationResponse response = new RegistrationResponse(
                1L, "notif-001", "SV001", "INT3306", 3, Instant.parse("2026-12-17T00:00:00Z"));
        when(registrationService.getRegistrations(null)).thenReturn(List.of(response));

        mockMvc.perform(get("/api/registrations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].studentId").value("SV001"))
                .andExpect(jsonPath("$[0].courseId").value("INT3306"));
    }
}
