package com.campuscore.users.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Table(name = "departments")
class DepartmentEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, unique = true, length = 16)
    private String code;
    @Column(nullable = false, unique = true, length = 120)
    private String name;

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
}

@Entity
@Table(name = "roles")
public class RoleEntity {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Short id;
    @Column(nullable = false, unique = true, length = 32)
    private String name;
    @Column(nullable = false)
    private String description;

    public Short getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
}

@Entity
@Table(name = "users")
public class UserEntity {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
        name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private Set<RoleEntity> roles = new HashSet<>();

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private StudentProfileEntity studentProfile;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private TeacherProfileEntity teacherProfile;

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private AdminProfileEntity adminProfile;

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public boolean isActive() { return isActive; }
    public void setActive(boolean active) { this.isActive = active; }
    public Instant getCreatedAt() { return createdAt; }
    public Set<RoleEntity> getRoles() { return roles; }
    public void setRoles(Set<RoleEntity> roles) { this.roles = roles; }
    public StudentProfileEntity getStudentProfile() { return studentProfile; }
    public void setStudentProfile(StudentProfileEntity p) { this.studentProfile = p; if (p != null) p.setUser(this); }
    public TeacherProfileEntity getTeacherProfile() { return teacherProfile; }
    public void setTeacherProfile(TeacherProfileEntity p) { this.teacherProfile = p; if (p != null) p.setUser(this); }
    public AdminProfileEntity getAdminProfile() { return adminProfile; }
    public void setAdminProfile(AdminProfileEntity p) { this.adminProfile = p; if (p != null) p.setUser(this); }
}

@Entity
@Table(name = "student_profiles")
public class StudentProfileEntity {
    @Id @Column(name = "user_id")
    private UUID userId;
    @OneToOne @MapsId @JoinColumn(name = "user_id")
    private UserEntity user;
    @Column(name = "student_number", nullable = false, unique = true, length = 32)
    private String studentNumber;
    @Column(name = "enrollment_date", nullable = false)
    private LocalDate enrollmentDate = LocalDate.now();
    @Column(name = "grade_level", nullable = false, length = 32)
    private String gradeLevel;
    @Column(name = "academic_standing", nullable = false, length = 32)
    private String academicStanding = "GOOD";

    public void setUser(UserEntity user) { this.user = user; }
    public String getStudentNumber() { return studentNumber; }
    public void setStudentNumber(String studentNumber) { this.studentNumber = studentNumber; }
    public LocalDate getEnrollmentDate() { return enrollmentDate; }
    public void setEnrollmentDate(LocalDate enrollmentDate) { this.enrollmentDate = enrollmentDate; }
    public String getGradeLevel() { return gradeLevel; }
    public void setGradeLevel(String gradeLevel) { this.gradeLevel = gradeLevel; }
    public String getAcademicStanding() { return academicStanding; }
}

@Entity
@Table(name = "teacher_profiles")
public class TeacherProfileEntity {
    @Id @Column(name = "user_id")
    private UUID userId;
    @OneToOne @MapsId @JoinColumn(name = "user_id")
    private UserEntity user;
    @Column(name = "employee_number", nullable = false, unique = true, length = 32)
    private String employeeNumber;
    @Column(name = "department_id", nullable = false)
    private UUID departmentId;
    @Column(name = "hire_date", nullable = false)
    private LocalDate hireDate = LocalDate.now();
    @Column(name = "office_location", length = 80)
    private String officeLocation;

    public void setUser(UserEntity user) { this.user = user; }
    public String getEmployeeNumber() { return employeeNumber; }
    public void setEmployeeNumber(String employeeNumber) { this.employeeNumber = employeeNumber; }
    public UUID getDepartmentId() { return departmentId; }
    public void setDepartmentId(UUID departmentId) { this.departmentId = departmentId; }
    public LocalDate getHireDate() { return hireDate; }
    public String getOfficeLocation() { return officeLocation; }
    public void setOfficeLocation(String officeLocation) { this.officeLocation = officeLocation; }
}

@Entity
@Table(name = "admin_profiles")
public class AdminProfileEntity {
    @Id @Column(name = "user_id")
    private UUID userId;
    @OneToOne @MapsId @JoinColumn(name = "user_id")
    private UserEntity user;
    @Column(name = "employee_number", nullable = false, unique = true, length = 32)
    private String employeeNumber;
    @Column(name = "admin_title", nullable = false, length = 100)
    private String adminTitle;
    @Column(name = "clearance_level", nullable = false)
    private short clearanceLevel = 1;

    public void setUser(UserEntity user) { this.user = user; }
    public String getEmployeeNumber() { return employeeNumber; }
    public void setEmployeeNumber(String employeeNumber) { this.employeeNumber = employeeNumber; }
    public String getAdminTitle() { return adminTitle; }
    public void setAdminTitle(String adminTitle) { this.adminTitle = adminTitle; }
    public short getClearanceLevel() { return clearanceLevel; }
    public void setClearanceLevel(short clearanceLevel) { this.clearanceLevel = clearanceLevel; }
}