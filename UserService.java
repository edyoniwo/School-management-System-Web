package com.campuscore.users.service;

import com.campuscore.users.dto.UserDtos.*;
import com.campuscore.users.model.*;
import com.campuscore.users.repository.RoleRepository;
import com.campuscore.users.repository.UserRepository;
import com.campuscore.users.security.JwtService;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class UserService {
    private final UserRepository userRepo;
    private final RoleRepository roleRepo;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public UserService(
        UserRepository userRepo,
        RoleRepository roleRepo,
        PasswordEncoder passwordEncoder,
        JwtService jwtService
    ) {
        this.userRepo = userRepo;
        this.roleRepo = roleRepo;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public TokenResponse authenticate(LoginRequest req) {
        UserEntity user = userRepo.findByEmailIgnoreCase(req.email())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials."));
        if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials.");
        }
        if (!user.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User account is deactivated.");
        }
        return new TokenResponse(jwtService.generateToken(user), "Bearer", mapToResponse(user));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> searchUsers(String role, String search) {
        String normRole = (role == null || role.isBlank()) ? null : role.trim().toUpperCase();
        String normSearch = (search == null || search.isBlank()) ? null : search.trim();
        return userRepo.searchUsers(normRole, normSearch).stream().map(this::mapToResponse).toList();
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest req) {
        List<String> normRoles = req.roles().stream().map(String::toUpperCase).distinct().toList();
        Set<RoleEntity> roles = roleRepo.findByNameIn(normRoles);
        if (roles.size() != normRoles.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid role supplied.");
        }

        if (normRoles.contains("STUDENT") && req.studentProfile() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "studentProfile is required for STUDENT.");
        if (normRoles.contains("TEACHER") && req.teacherProfile() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "teacherProfile is required for TEACHER.");
        if (normRoles.contains("ADMIN") && req.adminProfile() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "adminProfile is required for ADMIN.");

        UserEntity user = new UserEntity();
        user.setEmail(req.email().trim().toLowerCase());
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setFirstName(req.firstName().trim());
        user.setLastName(req.lastName().trim());
        user.setRoles(roles);

        if (req.studentProfile() != null) {
            StudentProfileEntity sp = new StudentProfileEntity();
            sp.setStudentNumber(req.studentProfile().studentNumber().trim());
            sp.setGradeLevel(req.studentProfile().gradeLevel().trim());
            sp.setEnrollmentDate(req.studentProfile().enrollmentDate() != null
                ? req.studentProfile().enrollmentDate() : LocalDate.now());
            user.setStudentProfile(sp);
        }
        if (req.teacherProfile() != null) {
            TeacherProfileEntity tp = new TeacherProfileEntity();
            tp.setEmployeeNumber(req.teacherProfile().employeeNumber().trim());
            tp.setDepartmentId(req.teacherProfile().departmentId());
            tp.setOfficeLocation(req.teacherProfile().officeLocation());
            user.setTeacherProfile(tp);
        }
        if (req.adminProfile() != null) {
            AdminProfileEntity ap = new AdminProfileEntity();
            ap.setEmployeeNumber(req.adminProfile().employeeNumber().trim());
            ap.setAdminTitle(req.adminProfile().adminTitle().trim());
            ap.setClearanceLevel(req.adminProfile().clearanceLevel());
            user.setAdminProfile(ap);
        }

        try {
            return mapToResponse(userRepo.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate email, student number, or employee number.");
        }
    }

    @Transactional
    public UserResponse updateStatus(UUID targetUserId, boolean isActive, UUID actorId) {
        if (targetUserId.equals(actorId) && !isActive) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Administrators cannot deactivate themselves.");
        }
        UserEntity user = userRepo.findById(targetUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        user.setActive(isActive);
        return mapToResponse(userRepo.save(user));
    }

    @Transactional
    public UserResponse replaceRoles(UUID targetUserId, List<String> roleNames) {
        UserEntity user = userRepo.findById(targetUserId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
        List<String> norm = roleNames.stream().map(String::toUpperCase).distinct().toList();
        Set<RoleEntity> roles = roleRepo.findByNameIn(norm);
        if (roles.size() != norm.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid role supplied.");
        }
        user.setRoles(roles);
        return mapToResponse(userRepo.save(user));
    }

    public UserResponse mapToResponse(UserEntity u) {
        StudentProfileOut sp = u.getStudentProfile() == null ? null : new StudentProfileOut(
            u.getStudentProfile().getStudentNumber(),
            u.getStudentProfile().getGradeLevel(),
            u.getStudentProfile().getEnrollmentDate(),
            u.getStudentProfile().getAcademicStanding()
        );
        TeacherProfileOut tp = u.getTeacherProfile() == null ? null : new TeacherProfileOut(
            u.getTeacherProfile().getEmployeeNumber(),
            u.getTeacherProfile().getDepartmentId(),
            u.getTeacherProfile().getHireDate(),
            u.getTeacherProfile().getOfficeLocation()
        );
        AdminProfileOut ap = u.getAdminProfile() == null ? null : new AdminProfileOut(
            u.getAdminProfile().getEmployeeNumber(),
            u.getAdminProfile().getAdminTitle(),
            u.getAdminProfile().getClearanceLevel()
        );
        return new UserResponse(
            u.getId(), u.getEmail(), u.getFirstName(), u.getLastName(), u.isActive(),
            u.getRoles().stream().map(RoleEntity::getName).sorted().toList(),
            sp, tp, ap, u.getCreatedAt()
        );
    }
}