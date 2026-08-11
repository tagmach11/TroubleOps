"""Audit log writer — append-only."""

from typing import Optional
from uuid import UUID

from sqlalchemy.ext.asyncio import AsyncSession

from app.models import AuditLog


class AuditService:
    def __init__(self, db: AsyncSession):
        self.db = db

    async def log(
        self,
        *,
        action: str,
        user_id: Optional[UUID] = None,
        resource: Optional[str] = None,
        source_ip: Optional[str] = None,
        risk_level: str = "LOW",
        result: str = "SUCCESS",
        details: Optional[str] = None,
    ) -> AuditLog:
        entry = AuditLog(
            user_id=user_id,
            action=action,
            resource=resource,
            source_ip=source_ip,
            risk_level=risk_level,
            result=result,
            details=details,
        )
        self.db.add(entry)
        await self.db.flush()
        return entry
