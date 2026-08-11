"""API v1 router."""

from fastapi import APIRouter

from app.api.v1 import auth, chat, users

api_router = APIRouter(prefix="/api")
api_router.include_router(auth.router)
api_router.include_router(users.router)
api_router.include_router(chat.router)
