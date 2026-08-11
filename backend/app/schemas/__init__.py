"""Pydantic schemas."""

from datetime import datetime
from typing import List, Optional
from uuid import UUID

from pydantic import BaseModel, EmailStr, Field


class TokenResponse(BaseModel):
    access_token: str
    refresh_token: str
    token_type: str = "bearer"


class LoginRequest(BaseModel):
    username: str = Field(min_length=1, max_length=64)
    password: str = Field(min_length=1, max_length=128)


class RefreshRequest(BaseModel):
    refresh_token: str


class RoleOut(BaseModel):
    id: UUID
    name: str

    model_config = {"from_attributes": True}


class DepartmentOut(BaseModel):
    id: UUID
    name: str
    code: str

    model_config = {"from_attributes": True}


class UserOut(BaseModel):
    id: UUID
    username: str
    email: EmailStr
    full_name: str
    is_active: bool
    department: Optional[DepartmentOut] = None
    roles: List[RoleOut] = []

    model_config = {"from_attributes": True}


class ChatMessageOut(BaseModel):
    id: UUID
    role: str
    content: str
    created_at: datetime

    model_config = {"from_attributes": True}


class ChatSessionOut(BaseModel):
    id: UUID
    title: str
    created_at: datetime
    updated_at: datetime
    messages: List[ChatMessageOut] = []

    model_config = {"from_attributes": True}


class ChatSessionSummary(BaseModel):
    id: UUID
    title: str
    created_at: datetime
    updated_at: datetime

    model_config = {"from_attributes": True}


class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=8000)
    session_id: Optional[UUID] = None


class ChatResponse(BaseModel):
    session_id: UUID
    message: ChatMessageOut
    assistant_message: ChatMessageOut
    llm_available: bool
    sources: List[str] = []


class HealthResponse(BaseModel):
    status: str
    app: str
    phase: str
    llm_provider: str
    llm_reachable: bool
