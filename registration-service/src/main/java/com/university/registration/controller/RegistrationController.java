package com.university.registration.controller;

import com.university.registration.dto.CreateRegistrationRequest;
import com.university.registration.dto.RegistrationResponse;
import com.university.registration.service.RegistrationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/registrations")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RegistrationResponse register(@Valid @RequestBody CreateRegistrationRequest request) {
        return registrationService.register(request);
    }

    @GetMapping
    public List<RegistrationResponse> getRegistrations(
            @RequestParam(name = "studentId", required = false) String studentId) {
        return registrationService.getRegistrations(studentId);
    }
}
