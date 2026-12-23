-- Migration V2: Baseline RBAC Roles, Permissions & Departments
-- Engineered by EDWARD TSEMI YONIWO

INSERT INTO roles (name, description) VALUES
    ('ADMIN',   'Central Administrator with full institutional control'),
    ('TEACHER', 'Faculty member managing assigned sections, rosters, grades, and attendance'),
    ('STUDENT', 'Enrolled student viewing personal schedules, grades, and attendance')
ON CONFLICT (name) DO NOTHING;

INSERT INTO permissions (code, description) VALUES
    ('users:read',       'View user directory and profiles'),
    ('users:write',      'Create, update, deactivate users and assign roles'),
    ('courses:read',     'View course catalog and schedules'),
    ('courses:write',    'Create and modify courses and sections'),
    ('grades:read',      'View grades'),
    ('grades:write',     'Record and modify student grades'),
    ('attendance:read',  'View attendance logs'),
    ('attendance:write', 'Record daily attendance sessions')
ON CONFLICT (code) DO NOTHING;

-- Map permissions to roles
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r CROSS JOIN permissions p WHERE r.name = 'ADMIN'
ON CONFLICT DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p
  ON p.code IN ('users:read', 'courses:read', 'grades:read', 'grades:write', 'attendance:read', 'attendance:write')
WHERE r.name = 'TEACHER'
ON CONFLICT DO NOTHING;

INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p
  ON p.code IN ('courses:read', 'grades:read', 'attendance:read')
WHERE r.name = 'STUDENT'
ON CONFLICT DO NOTHING;

INSERT INTO departments (code, name) VALUES
    ('CS',   'Computer Science & Engineering'),
    ('MATH', 'Mathematics'),
    ('SCI',  'Natural Sciences'),
    ('HUM',  'Humanities & Languages')
ON CONFLICT (code) DO NOTHING;