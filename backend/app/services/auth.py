"""Authentication service."""

import hashlib
from datetime import datetime, timedelta, timezone
from typing import Tuple
from uuid import UUID

from sqlalchemy import select
from sqlalchemy.ext.asyncio import AsyncSession

from app.core.config import get_settings
from app.core.exceptions import ForbiddenError, UnauthorizedError
from app.core.rbac import Role
from app.core.security import (
    create_access_token,
    create_refresh_token,
    safe_decode,
    verify_password,
    TokenError,
)
from app.models import RefreshToken, User
from app.repositories.user import UserRepository


def _hash_token(token: str) -> str:
    return hashlib.sha256(token.encode("utf-8")).hexdigest()


class AuthService:
    def __init__(self, db: AsyncSession):
        self.db = db
        self.settings = get_settings()

    async def authenticate(self, username: str, password: str) -> User:
        user = await UserRepository(self.db).get_by_username(username)
        if user is None or not verify_password(password, user.hashed_password):
            raise UnauthorizedError("Invalid username or password")
        if not user.is_active:
            raise UnauthorizedError("User is inactive")

        role_names = [r.name.value for r in user.roles]
        if Role.AI_SERVICE.value in role_names and len(role_names) == 1:
            raise ForbiddenError("AI_SERVICE accounts cannot log in")

        return user

    async def issue_tokens(self, user: User) -> Tuple[str, str]:
        roles = [r.name.value for r in user.roles]
        dept = str(user.department_id) if user.department_id else None
        access = create_access_token(str(user.id), roles=roles, department_id=dept)
        refresh = create_refresh_token(str(user.id))

        token_row = RefreshToken(
            user_id=user.id,
            token_hash=_hash_token(refresh),
            expires_at=datetime.now(timezone.utc)
            + timedelta(days=self.settings.refresh_token_expire_days),
            revoked=False,
        )
        self.db.add(token_row)
        await self.db.flush()
        return access, refresh

    async def refresh(self, refresh_token: str) -> Tuple[str, str]:
        try:
            payload = safe_decode(refresh_token, "refresh")
            user_id = UUID(payload["sub"])
        except (TokenError, ValueError, KeyError) as exc:
            raise UnauthorizedError("Invalid refresh token") from exc

        token_hash = _hash_token(refresh_token)
        result = await self.db.execute(
            select(RefreshToken).where(RefreshToken.token_hash == token_hash)
        )
        stored = result.scalar_one_or_none()
        if stored is None or stored.revoked:
            raise UnauthorizedError("Refresh token revoked or unknown")
        if stored.expires_at.replace(tzinfo=timezone.utc) < datetime.now(timezone.utc):
            raise UnauthorizedError("Refresh token expired")

        user = await UserRepository(self.db).get_by_id(user_id)
        if user is None or not user.is_active:
            raise UnauthorizedError("User not found or inactive")

        stored.revoked = True
        return await self.issue_tokens(user)

    async def logout(self, refresh_token: str) -> None:
        token_hash = _hash_token(refresh_token)
        result = await self.db.execute(
            select(RefreshToken).where(RefreshToken.token_hash == token_hash)
        )
        stored = result.scalar_one_or_none()
        if stored:
            stored.revoked = True
            await self.db.flush()
