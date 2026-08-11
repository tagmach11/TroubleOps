"""Chat routes."""

from uuid import UUID

from fastapi import APIRouter, Depends, Request
from sqlalchemy.ext.asyncio import AsyncSession

from app.api.deps import CurrentUser, get_client_ip, get_db
from app.schemas import (
    ChatMessageOut,
    ChatRequest,
    ChatResponse,
    ChatSessionOut,
    ChatSessionSummary,
)
from app.services.audit import AuditService
from app.services.chat import ChatService

router = APIRouter(prefix="/chat", tags=["chat"])


@router.post("", response_model=ChatResponse)
async def chat(
    body: ChatRequest,
    request: Request,
    user: CurrentUser,
    db: AsyncSession = Depends(get_db),
):
    service = ChatService(db)
    session, user_msg, assistant_msg, llm_ok = await service.chat(
        user, body.message, body.session_id
    )
    await AuditService(db).log(
        action="CHAT",
        user_id=user.id,
        resource=str(session.id),
        source_ip=await get_client_ip(request),
        risk_level="LOW",
        result="SUCCESS",
        details=body.message[:200],
    )
    return ChatResponse(
        session_id=session.id,
        message=ChatMessageOut(
            id=user_msg.id,
            role=user_msg.role.value,
            content=user_msg.content,
            created_at=user_msg.created_at,
        ),
        assistant_message=ChatMessageOut(
            id=assistant_msg.id,
            role=assistant_msg.role.value,
            content=assistant_msg.content,
            created_at=assistant_msg.created_at,
        ),
        llm_available=llm_ok,
        sources=[],
    )


@router.get("/sessions", response_model=list[ChatSessionSummary])
async def list_sessions(user: CurrentUser, db: AsyncSession = Depends(get_db)):
    sessions = await ChatService(db).list_sessions(user)
    return sessions


@router.get("/sessions/{session_id}", response_model=ChatSessionOut)
async def get_session(
    session_id: UUID,
    user: CurrentUser,
    db: AsyncSession = Depends(get_db),
):
    session = await ChatService(db).get_session(user, session_id)
    return ChatSessionOut(
        id=session.id,
        title=session.title,
        created_at=session.created_at,
        updated_at=session.updated_at,
        messages=[
            ChatMessageOut(
                id=m.id,
                role=m.role.value,
                content=m.content,
                created_at=m.created_at,
            )
            for m in session.messages
        ],
    )
