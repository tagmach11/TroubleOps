"""Seed departments, roles, and demo users."""

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.core.config import get_settings
from app.core.logging import get_logger
from app.core.security import hash_password
from app.models import Department, Role, RoleName, User

logger = get_logger(__name__)


async def seed_data(db: AsyncSession) -> None:
    settings = get_settings()

    # Roles
    for role_name in RoleName:
        existing = await db.execute(select(Role).where(Role.name == role_name))
        if existing.scalar_one_or_none() is None:
            db.add(
                Role(
                    name=role_name,
                    description=f"{role_name.value} role",
                )
            )
    await db.flush()

    # Departments
    dept_specs = [
        ("경영지원", "HQ"),
        ("영업", "SALES"),
        ("연구개발", "RND"),
    ]
    departments: dict[str, Department] = {}
    for name, code in dept_specs:
        result = await db.execute(select(Department).where(Department.code == code))
        dept = result.scalar_one_or_none()
        if dept is None:
            dept = Department(name=name, code=code)
            db.add(dept)
            await db.flush()
        departments[code] = dept

    role_map: dict[RoleName, Role] = {}
    roles = await db.execute(select(Role))
    for role in roles.scalars().all():
        role_map[role.name] = role

    async def ensure_user(
        username: str,
        email: str,
        password: str,
        full_name: str,
        dept_code: str,
        role_names: list[RoleName],
    ) -> None:
        result = await db.execute(
            select(User)
            .where(User.username == username)
            .options(selectinload(User.roles))
        )
        user = result.scalar_one_or_none()
        if user:
            return
        user = User(
            username=username,
            email=email,
            hashed_password=hash_password(password),
            full_name=full_name,
            is_active=True,
            department_id=departments[dept_code].id,
        )
        user.roles = [role_map[r] for r in role_names]
        db.add(user)
        logger.info("seeded_user", username=username)

    await ensure_user(
        settings.seed_admin_username,
        settings.seed_admin_email,
        settings.seed_admin_password,
        "System Admin",
        "HQ",
        [RoleName.ADMIN],
    )
    await ensure_user(
        "manager01",
        "manager01@secureoffice.local",
        "Manager123!",
        "Sales Manager",
        "SALES",
        [RoleName.MANAGER],
    )
    await ensure_user(
        "employee01",
        "employee01@secureoffice.local",
        "Employee123!",
        "Sales Employee",
        "SALES",
        [RoleName.EMPLOYEE],
    )
    await ensure_user(
        "employee02",
        "employee02@secureoffice.local",
        "Employee123!",
        "R&D Employee",
        "RND",
        [RoleName.EMPLOYEE],
    )

    await db.flush()
    logger.info("seed_complete")
