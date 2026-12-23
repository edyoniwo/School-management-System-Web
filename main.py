"""CampusCore User Management API — FastAPI Service (Engineered by EDWARD TSEMI YONIWO)."""
import uuid
from datetime import date
from fastapi import Depends, FastAPI, HTTPException, Query, status
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy import func, or_, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.ext.asyncio import AsyncSession

from app.config import settings
from app.database import get_db
from app.models import AdminProfile, Department, Role, StudentProfile, TeacherProfile, User
from app.schemas import (
    CreateUserRequest,
    DepartmentOut,
    LoginRequest,
    TokenResponse,
    UpdateUserRolesRequest,
    UpdateUserStatusRequest,
    UserResponse,
)
from app.security import create_access_token, get_current_user, hash_password, require_roles, verify_password

app = FastAPI(title="CampusCore User Management Service", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=[o.strip() for o in settings.cors_origins.split(",") if o.strip()],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


def to_user_response(user: User) -> UserResponse:
    return UserResponse(
        id=user.id,
        email=user.email,
        first_name=user.first_name,
        last_name=user.last_name,
        is_active=user.is_active,
        roles=sorted(r.name for r in user.roles),
        student_profile=user.student_profile,
        teacher_profile=user.teacher_profile,
        admin_profile=user.admin_profile,
        created_at=user.created_at,
    )


@app.get("/healthz")
async def health_check() -> dict[str, str]:
    return {"status": "ok", "service": "campuscore-users-fastapi"}


@app.post("/api/v1/auth/login", response_model=TokenResponse)
async def login(payload: LoginRequest, db: AsyncSession = Depends(get_db)) -> TokenResponse:
    stmt = select(User).where(func.lower(User.email) == payload.email.lower())
    user = (await db.execute(stmt)).scalar_one_or_none()
    if not user or not verify_password(payload.password, user.password_hash):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid email or password.")
    if not user.is_active:
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="User account is deactivated.")

    return TokenResponse(access_token=create_access_token(user), user=to_user_response(user))


@app.get("/api/v1/users/me", response_model=UserResponse)
async def get_me(current_user: User = Depends(get_current_user)) -> UserResponse:
    return to_user_response(current_user)


@app.get("/api/v1/departments", response_model=list[DepartmentOut])
async def list_departments(
    _: User = Depends(get_current_user),
    db: AsyncSession = Depends(get_db),
) -> list[DepartmentOut]:
    rows = (await db.execute(select(Department).order_by(Department.name))).scalars().all()
    return [DepartmentOut.model_validate(d) for d in rows]


@app.get("/api/v1/users", response_model=list[UserResponse])
async def list_users(
    role: str | None = Query(default=None),
    search: str | None = Query(default=None),
    _: User = Depends(require_roles("ADMIN", "TEACHER")),
    db: AsyncSession = Depends(get_db),
) -> list[UserResponse]:
    stmt = select(User).order_by(User.created_at.desc())
    if role:
        stmt = stmt.join(User.roles).where(Role.name == role.upper())
    if search:
        pattern = f"%{search.strip()}%"
        stmt = stmt.where(
            or_(
                User.email.ilike(pattern),
                User.first_name.ilike(pattern),
                User.last_name.ilike(pattern),
            )
        )
    users = (await db.execute(stmt)).scalars().unique().all()
    return [to_user_response(u) for u in users]


@app.post("/api/v1/users", response_model=UserResponse, status_code=status.HTTP_201_CREATED)
async def create_user(
    payload: CreateUserRequest,
    _: User = Depends(require_roles("ADMIN")),
    db: AsyncSession = Depends(get_db),
) -> UserResponse:
    role_rows = (await db.execute(select(Role).where(Role.name.in_(payload.roles)))).scalars().all()
    if len(role_rows) != len(set(payload.roles)):
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="One or more roles are invalid.")

    if "STUDENT" in payload.roles and not payload.student_profile:
        raise HTTPException(status_code=400, detail="studentProfile is required for STUDENT role.")
    if "TEACHER" in payload.roles and not payload.teacher_profile:
        raise HTTPException(status_code=400, detail="teacherProfile is required for TEACHER role.")
    if "ADMIN" in payload.roles and not payload.admin_profile:
        raise HTTPException(status_code=400, detail="adminProfile is required for ADMIN role.")

    user = User(
        email=payload.email.lower(),
        password_hash=hash_password(payload.password),
        first_name=payload.first_name.strip(),
        last_name=payload.last_name.strip(),
        roles=list(role_rows),
    )

    if payload.student_profile:
        user.student_profile = StudentProfile(
            student_number=payload.student_profile.student_number.strip(),
            grade_level=payload.student_profile.grade_level.strip(),
            enrollment_date=payload.student_profile.enrollment_date or date.today(),
        )
    if payload.teacher_profile:
        user.teacher_profile = TeacherProfile(
            employee_number=payload.teacher_profile.employee_number.strip(),
            department_id=payload.teacher_profile.department_id,
            office_location=payload.teacher_profile.office_location,
        )
    if payload.admin_profile:
        user.admin_profile = AdminProfile(
            employee_number=payload.admin_profile.employee_number.strip(),
            admin_title=payload.admin_profile.admin_title.strip(),
            clearance_level=payload.admin_profile.clearance_level,
        )

    db.add(user)
    try:
        await db.commit()
    except IntegrityError:
        await db.rollback()
        raise HTTPException(
            status_code=status.HTTP_409_CONFLICT,
            detail="Email, student number, employee number, or department reference conflict.",
        )

    await db.refresh(user)
    return to_user_response(user)


@app.patch("/api/v1/users/{user_id}/status", response_model=UserResponse)
async def update_user_status(
    user_id: uuid.UUID,
    payload: UpdateUserStatusRequest,
    current_admin: User = Depends(require_roles("ADMIN")),
    db: AsyncSession = Depends(get_db),
) -> UserResponse:
    if user_id == current_admin.id and not payload.is_active:
        raise HTTPException(status_code=400, detail="Administrators cannot deactivate their own account.")

    user = (await db.execute(select(User).where(User.id == user_id))).scalar_one_or_none()
    if not user:
        raise HTTPException(status_code=404, detail="User not found.")

    user.is_active = payload.is_active
    await db.commit()
    await db.refresh(user)
    return to_user_response(user)


@app.put("/api/v1/users/{user_id}/roles", response_model=UserResponse)
async def replace_user_roles(
    user_id: uuid.UUID,
    payload: UpdateUserRolesRequest,
    _: User = Depends(require_roles("ADMIN")),
    db: AsyncSession = Depends(get_db),
) -> UserResponse:
    user = (await db.execute(select(User).where(User.id == user_id))).scalar_one_or_none()
    if not user:
        raise HTTPException(status_code=404, detail="User not found.")

    role_rows = (await db.execute(select(Role).where(Role.name.in_(payload.roles)))).scalars().all()
    if len(role_rows) != len(set(payload.roles)):
        raise HTTPException(status_code=400, detail="Invalid role supplied.")

    user.roles = list(role_rows)
    await db.commit()
    await db.refresh(user)
    return to_user_response(user)