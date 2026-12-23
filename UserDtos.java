package com.campuscore.users.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class UserDtos {
    private UserDtos() {}

    public record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
    public record TokenResponse(String accessToken, String tokenType, UserResponse user) {}

    public record StudentProfileIn(@NotBlank String studentNumber, @NotBlank String gradeLevel, LocalDate enrollmentDate) {}
    public record StudentProfileOut(String studentNumber, String gradeLevel, LocalDate enrollmentDate, String academicStanding) {}

    public record TeacherProfileIn(@NotBlank String employeeNumber, @NotNull UUID departmentId, String officeLocation) {}
    public record TeacherProfileOut(String employeeNumber, UUID departmentId, LocalDate hireDate, String officeLocation) {}

    public record AdminProfileIn(@NotBlank String employeeNumber, @NotBlank String adminTitle, @Min(1) @Max(5) short clearanceLevel) {}
    public record AdminProfileOut(String employeeNumber, String adminTitle, short clearanceLevel) {}

    public record CreateUserRequest(
        @Email @NotBlank String email,
        @NotBlank @Size(min = 10, max = 128) String password,
        @NotBlank String firstName,
        @NotBlank String lastName,
        @NotEmpty List<String> roles,
        @Valid StudentProfileIn studentProfile,
        @Valid TeacherProfileIn teacherProfile,
        @Valid AdminProfileIn adminProfile
    ) {}

    public record UpdateUserStatusRequest(@NotNull Boolean isActive) {}
    public record UpdateUserRolesRequest(@NotEmpty List<String> roles) {}

    public record UserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        boolean isActive,
        List<String> roles,
        StudentProfileOut studentProfile,
        TeacherProfileOut teacherProfile,
        AdminProfileOut adminProfile,
        Instant createdAt
    ) {}
}