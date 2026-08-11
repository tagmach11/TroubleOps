"""Role definitions and RBAC helpers."""

from enum import Enum
from typing import Iterable


class Role(str, Enum):
    ADMIN = "ADMIN"
    MANAGER = "MANAGER"
    EMPLOYEE = "EMPLOYEE"
    AI_SERVICE = "AI_SERVICE"


ROLE_HIERARCHY = {
    Role.ADMIN: 100,
    Role.MANAGER: 50,
    Role.EMPLOYEE: 10,
    Role.AI_SERVICE: 5,
}


def has_role(user_roles: Iterable[str], required: Role | str) -> bool:
    required_value = required.value if isinstance(required, Role) else required
    return required_value in set(user_roles)


def has_any_role(user_roles: Iterable[str], required: Iterable[Role | str]) -> bool:
    user_set = set(user_roles)
    for role in required:
        value = role.value if isinstance(role, Role) else role
        if value in user_set:
            return True
    return False


def is_admin(user_roles: Iterable[str]) -> bool:
    return has_role(user_roles, Role.ADMIN)
