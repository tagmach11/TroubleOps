"""Auth routes."""

from fastapi import APIRouter, Depends, Request
from sqlalchemy.ext.asyncio import AsyncSession

from app.api.deps import get_client_ip, get_db
from app.schemas import LoginRequest, RefreshRequest, TokenResponse
from app.services.audit import AuditService
from app.services.auth import AuthService

router = APIRouter(prefix="/auth", tags=["auth"])


@router.post("/login", response_model=TokenResponse)
async def login(
    body: LoginRequest,
    request: Request,
    db: AsyncSession = Depends(get_db),
):
    auth = AuthService(db)
    user = await auth.authenticate(body.username, body.password)
    access, refresh = await auth.issue_tokens(user)
    await AuditService(db).log(
        action="LOGIN",
        user_id=user.id,
        source_ip=await get_client_ip(request),
        risk_level="LOW",
        result="SUCCESS",
    )
    return TokenResponse(access_token=access, refresh_token=refresh)


@router.post("/refresh", response_model=TokenResponse)
async def refresh(
    body: RefreshRequest,
    db: AsyncSession = Depends(get_db),
):
    auth = AuthService(db)
    access, refresh_token = await auth.refresh(body.refresh_token)
    return TokenResponse(access_token=access, refresh_token=refresh_token)


@router.post("/logout")
async def logout(
    body: RefreshRequest,
    request: Request,
    db: AsyncSession = Depends(get_db),
):
    auth = AuthService(db)
    await auth.logout(body.refresh_token)
    await AuditService(db).log(
        action="LOGOUT",
        source_ip=await get_client_ip(request),
        risk_level="LOW",
        result="SUCCESS",
    )
    return {"ok": True}
