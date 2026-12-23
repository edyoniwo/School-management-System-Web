-- CampusCore Enterprise School Management System
-- Engineered by EDWARD TSEMI YONIWO
-- Migration V1: Full 3NF Relational Schema (PostgreSQL 16 / Cloud SQL)

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- Automatic updated_at trigger function
CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- ============================================================================
-- 1. INSTITUTIONAL REFERENCE TABLES (3NF Lookup Entities)
-- ============================================================================
CREATE TABLE departments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(16) NOT NULL UNIQUE,
    name        VARCHAR(120) NOT NULL UNIQUE,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE academic_terms (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(24) NOT NULL UNIQUE, -- e.g., 2026-FALL
    name        VARCHAR(100) NOT NULL,
    start_date  DATE NOT NULL,
    end_date    DATE NOT NULL,
    is_current  BOOLEAN NOT NULL DEFAULT FALSE,
    CHECK (end_date > start_date)
);

-- ============================================================================
-- 2. USER MANAGEMENT & RBAC
-- ============================================================================
CREATE TABLE roles (
    id          SMALLSERIAL PRIMARY KEY,
    name        VARCHAR(32) NOT NULL UNIQUE CHECK (name IN ('ADMIN', 'TEACHER', 'STUDENT')),
    description VARCHAR(255) NOT NULL
);

CREATE TABLE permissions (
    id          SMALLSERIAL PRIMARY KEY,
    code        VARCHAR(64) NOT NULL UNIQUE, -- e.g., users:write, grades:write
    description VARCHAR(255) NOT NULL
);

CREATE TABLE role_permissions (
    role_id       SMALLINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission_id SMALLINT NOT NULL REFERENCES permissions(id) ON DELETE CASCADE,
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    first_name    VARCHAR(100) NOT NULL,
    last_name     VARCHAR(100) NOT NULL,
    is_active     BOOLEAN NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_users_email_lower ON users (LOWER(email));
CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE user_roles (
    user_id     UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role_id     SMALLINT NOT NULL REFERENCES roles(id) ON DELETE RESTRICT,
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    assigned_by UUID REFERENCES users(id) ON DELETE SET NULL,
    PRIMARY KEY (user_id, role_id)
);

-- Role-specific 1:1 profile tables (eliminates sparse NULL columns -> 3NF)
CREATE TABLE student_profiles (
    user_id           UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    student_number    VARCHAR(32) NOT NULL UNIQUE,
    enrollment_date   DATE NOT NULL DEFAULT CURRENT_DATE,
    grade_level       VARCHAR(32) NOT NULL,
    academic_standing VARCHAR(32) NOT NULL DEFAULT 'GOOD'
                      CHECK (academic_standing IN ('HONORS', 'GOOD', 'PROBATION', 'SUSPENDED'))
);

CREATE TABLE teacher_profiles (
    user_id         UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    employee_number VARCHAR(32) NOT NULL UNIQUE,
    department_id   UUID NOT NULL REFERENCES departments(id) ON DELETE RESTRICT,
    hire_date       DATE NOT NULL DEFAULT CURRENT_DATE,
    office_location VARCHAR(80)
);

CREATE TABLE admin_profiles (
    user_id         UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    employee_number VARCHAR(32) NOT NULL UNIQUE,
    admin_title     VARCHAR(100) NOT NULL,
    clearance_level SMALLINT NOT NULL DEFAULT 1 CHECK (clearance_level BETWEEN 1 AND 5)
);

-- ============================================================================
-- 3. COURSE MANAGEMENT (Catalog, Term Sections, Schedules & Rosters)
-- ============================================================================
CREATE TABLE courses (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    department_id UUID NOT NULL REFERENCES departments(id) ON DELETE RESTRICT,
    course_code   VARCHAR(20) NOT NULL UNIQUE, -- e.g., CS-101
    title         VARCHAR(150) NOT NULL,
    description   TEXT,
    credits       NUMERIC(3,1) NOT NULL CHECK (credits > 0 AND credits <= 12.0),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE course_sections (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id     UUID NOT NULL REFERENCES courses(id) ON DELETE RESTRICT,
    term_id       UUID NOT NULL REFERENCES academic_terms(id) ON DELETE RESTRICT,
    teacher_id    UUID NOT NULL REFERENCES teacher_profiles(user_id) ON DELETE RESTRICT,
    section_code  VARCHAR(16) NOT NULL, -- e.g., 01, 02
    room_number   VARCHAR(40),
    max_capacity  INTEGER NOT NULL CHECK (max_capacity > 0),
    UNIQUE (course_id, term_id, section_code)
);

CREATE TABLE section_schedules (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    section_id  UUID NOT NULL REFERENCES course_sections(id) ON DELETE CASCADE,
    day_of_week SMALLINT NOT NULL CHECK (day_of_week BETWEEN 1 AND 7), -- 1=Mon .. 7=Sun
    start_time  TIME NOT NULL,
    end_time    TIME NOT NULL,
    CHECK (end_time > start_time),
    UNIQUE (section_id, day_of_week, start_time)
);

CREATE TABLE enrollments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    student_id  UUID NOT NULL REFERENCES student_profiles(user_id) ON DELETE RESTRICT,
    section_id  UUID NOT NULL REFERENCES course_sections(id) ON DELETE RESTRICT,
    enrolled_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    status      VARCHAR(20) NOT NULL DEFAULT 'ENROLLED'
                CHECK (status IN ('ENROLLED', 'DROPPED', 'COMPLETED', 'WAITLISTED')),
    UNIQUE (student_id, section_id)
);

CREATE INDEX idx_enrollments_section ON enrollments (section_id);
CREATE INDEX idx_enrollments_student ON enrollments (student_id);

-- ============================================================================
-- 4. GRADING & ATTENDANCE SYSTEM
-- ============================================================================
CREATE TABLE assignments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    section_id  UUID NOT NULL REFERENCES course_sections(id) ON DELETE CASCADE,
    title       VARCHAR(150) NOT NULL,
    category    VARCHAR(32) NOT NULL CHECK (category IN ('HOMEWORK', 'QUIZ', 'EXAM', 'PROJECT', 'LAB')),
    max_points  NUMERIC(6,2) NOT NULL CHECK (max_points > 0),
    weight_pct  NUMERIC(5,2) NOT NULL CHECK (weight_pct > 0 AND weight_pct <= 100),
    due_at      TIMESTAMPTZ NOT NULL
);

CREATE TABLE grades (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    enrollment_id UUID NOT NULL REFERENCES enrollments(id) ON DELETE CASCADE,
    assignment_id UUID NOT NULL REFERENCES assignments(id) ON DELETE CASCADE,
    points_earned NUMERIC(6,2) NOT NULL CHECK (points_earned >= 0),
    graded_by     UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    graded_at     TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    feedback      TEXT,
    UNIQUE (enrollment_id, assignment_id)
);

CREATE TABLE attendance_sessions (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    section_id   UUID NOT NULL REFERENCES course_sections(id) ON DELETE CASCADE,
    session_date DATE NOT NULL,
    recorded_by  UUID NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (section_id, session_date)
);

CREATE TABLE attendance_records (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id    UUID NOT NULL REFERENCES attendance_sessions(id) ON DELETE CASCADE,
    enrollment_id UUID NOT NULL REFERENCES enrollments(id) ON DELETE CASCADE,
    status        VARCHAR(16) NOT NULL CHECK (status IN ('PRESENT', 'ABSENT', 'LATE', 'EXCUSED')),
    notes         VARCHAR(255),
    UNIQUE (session_id, enrollment_id)
);

-- Append-only security & institutional audit trail
CREATE TABLE audit_logs (
    id            BIGSERIAL PRIMARY KEY,
    actor_user_id UUID REFERENCES users(id) ON DELETE SET NULL,
    action        VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id   VARCHAR(64) NOT NULL,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);