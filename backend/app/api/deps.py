"""FastAPI dependencies: DB session, current user, RBAC."""

from typing import Annotated, List
from uuid import UUID

from fastapi import Depends, Request
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy.orm import selectinload

from app.core.exceptions import ForbiddenError, UnauthorizedError
from app.core.rbac import Role, has_any_role
from app.core.security import safe_decode, TokenError
from app.db.session import get_db
from app.models import User

bearer_scheme = HTTPBearer(auto_error=False)


async def get_current_user(
    credentials: Annotated[
        HTTPAuthorizationCredentials | None, Depends(bearer_scheme)
    ],
    db: Annotated[AsyncSession, Depends(get_db)],
) -> User:
    if credentials is None or not credentials.credentials:
        raise UnauthorizedError("Missing access token")

    try:
        payload = safe_decode(credentials.credentials, "access")
        user_id = UUID(payload["sub"])
    except (TokenError, ValueError, KeyError) as exc:
        raise UnauthorizedError("Invalid or expired access token") from exc

    result = await db.execute(
        select(User)
        .where(User.id == user_id)
        .options(
            selectinload(User.roles),
            selectinload(User.department),
        )
    )
    user = result.scalar_one_or_none()
    if user is None or not user.is_active:
        raise UnauthorizedError("User not found or inactive")

    # AI_SERVICE accounts cannot log in interactively
    role_names = [r.name.value for r in user.roles]
    if role_names == [Role.AI_SERVICE.value]:
        raise ForbiddenError("AI_SERVICE accounts cannot use interactive login")

    return user


def require_roles(*roles: Role):
    async def checker(
        user: Annotated[User, Depends(get_current_user)],
    ) -> User:
        user_roles = [r.name.value for r in user.roles]
        if not has_any_role(user_roles, roles):
            raise ForbiddenError("Insufficient role permissions")
        return user

    return checker


async def get_client_ip(request: Request) -> str:
    forwarded = request.headers.get("X-Forwarded-For")
    if forwarded:
        return forwarded.split(",")[0].strip()
    return request.client.host if request.client else "unknown"


CurrentUser = Annotated[User, Depends(get_current_user)]
DbSession = Annotated[AsyncSession, Depends(get_db)]
