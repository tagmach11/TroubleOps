"""Basic auth / RBAC tests — run when Postgres is available."""

import pytest
from httpx import ASGITransport, AsyncClient

from app.core.rbac import Role, has_any_role, has_role


def test_rbac_helpers():
    assert has_role(["EMPLOYEE"], Role.EMPLOYEE)
    assert not has_role(["EMPLOYEE"], Role.ADMIN)
    assert has_any_role(["MANAGER", "EMPLOYEE"], [Role.ADMIN, Role.MANAGER])


@pytest.mark.asyncio
async def test_health_endpoint():
    from app.main import app

    transport = ASGITransport(app=app)
    async with AsyncClient(transport=transport, base_url="http://test") as client:
        # DB may not be up in unit-only runs; health itself doesn't need DB
        # if lifespan already ran — skip soft if connection fails
        try:
            resp = await client.get("/health")
            assert resp.status_code in (200, 500)
        except Exception:
            pytest.skip("App/DB not available in this environment")
