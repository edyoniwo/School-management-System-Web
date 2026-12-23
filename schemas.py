"""Pydantic v2 Schemas using camelCase aliases for React & Spring Boot parity."""
import uuid
from datetime import date, datetime
from typing import Literal
from pydantic import BaseModel, ConfigDict, EmailStr, Field
from pydantic.alias_generators import to_camel

RoleName = Literal["ADMIN", "TEACHER", "STUDENT"]


class CamelModel(BaseModel):
    model_config = ConfigDict(
        alias_generator=to_camel,
        populate_by_name=True,
        from_attributes=True,
    )


class StudentProfileIn(CamelModel):
    student_number: str = Field(min_length=3, max_length=32)
    grade_level: str = Field(min_length=1, max_length=32)
    enrollment_date: date | None = None


class StudentProfileOut(CamelModel):
    student_number: str
    grade_level: str
    enrollment_date: date
    academic_standing: str


class TeacherProfileIn(CamelModel):
    employee_number: str = Field(min_length=3, max_length=32)
    department_id: uuid.UUID
    office_location: str | None = Field(default=None, max_length=80)


class TeacherProfileOut(CamelModel):
    employee_number: str
    department_id: uuid.UUID
    hire_date: date
    office_location: str | None


class AdminProfileIn(CamelModel):
    employee_number: str = Field(min_length=3, max_length=32)
    admin_title: str = Field(min_length=2, max_length=100)
    clearance_level: int = Field(default=1, ge=1, le=5)


class AdminProfileOut(CamelModel):
    employee_number: str
    admin_title: str
    clearance_level: int


class CreateUserRequest(CamelModel):
    email: EmailStr
    password: str = Field(min_length=10, max_length=128)
    first_name: str = Field(min_length=1, max_length=100)
    last_name: str = Field(min_length=1, max_length=100)
    roles: list[RoleName] = Field(min_length=1)
    student_profile: StudentProfileIn | None = None
    teacher_profile: TeacherProfileIn | None = None
    admin_profile: AdminProfileIn | None = None


class UpdateUserStatusRequest(CamelModel):
    is_active: bool


class UpdateUserRolesRequest(CamelModel):
    roles: list[RoleName] = Field(min_length=1)


class UserResponse(CamelModel):
    id: uuid.UUID
    email: EmailStr
    first_name: str
    last_name: str
    is_active: bool
    roles: list[str]
    student_profile: StudentProfileOut | None = None
    teacher_profile: TeacherProfileOut | None = None
    admin_profile: AdminProfileOut | None = None
    created_at: datetime


class LoginRequest(CamelModel):
    email: EmailStr
    password: str


class TokenResponse(CamelModel):
    access_token: str
    token_type: str = "Bearer"
    user: UserResponse


class DepartmentOut(CamelModel):
    id: uuid.UUID
    code: str
    name: str