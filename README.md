<<<<<<< HEAD
# TroubleOps
클라우드 트러블 슈팅의 예시를 연구할 목적으로 만들어졌습니다.
=======
# SecureOffice AI

회사 내부망(또는 개인 PC PoC)에서 동작하는 **보안 중심 사내 AI 업무지원 플랫폼**.

현재 구현: **PHASE 1 MVP**

- Docker Compose (PostgreSQL/pgvector + FastAPI + React)
- JWT Access / Refresh Token
- RBAC (ADMIN / MANAGER / EMPLOYEE / AI_SERVICE)
- 기본 Chat UI (모바일 친화)
- Ollama 연동 준비 (연결되면 실제 로컬 LLM 응답, 없으면 안전한 스텁)

이후 Phase: RAG → 권한/Policy → Approval/Audit 강화 → PC Agent → 문서 자동화 → 보안 강화

---

## PHASE 1 Architecture (개인 PC PoC)

```text
[핸드폰 브라우저]
       │  같은 Wi-Fi 또는 Tailscale VPN
       ▼
[개인 PC]
 ├─ Frontend (React)     :5173  ← 핸드폰은 여기로 접속
 │     └─ /api 프록시 ──────────┐
 ├─ Backend (FastAPI)    :8000  │
 ├─ PostgreSQL+pgvector  :5432  │
 └─ Ollama (선택, Phase2) :11434
```

외부 LLM(OpenAI/Claude/Gemini) API는 사용하지 않습니다.

---

## Directory Structure

```text
SecureOfficeAI/
├── docker-compose.yml
├── .env.example
├── documents/                 # 이후 RAG용 문서 폴더
├── scripts/init-db.sql
├── backend/
│   ├── Dockerfile
│   ├── requirements.txt
│   └── app/
│       ├── main.py
│       ├── api/v1/            # auth, users, chat
│       ├── core/              # config, security, rbac, logging
│       ├── db/                # session, seed
│       ├── models/
│       ├── schemas/
│       └── services/          # auth, chat, llm, audit
└── frontend/
    ├── Dockerfile
    ├── nginx.conf             # /api → backend 프록시 (핸드폰 단일 포트)
    └── src/
```

---

## 사전 준비

1. **Docker Desktop** 설치 및 실행
2. (선택) **Ollama** 설치 후 모델 pull  
   ```bash
   ollama pull qwen2.5:7b
   ollama serve
   ```
3. 이 폴더에서 `.env` 생성

```bash
cd SecureOfficeAI
cp .env.example .env
```

`.env`의 `JWT_SECRET_KEY`, `POSTGRES_PASSWORD`는 반드시 변경하세요.

---

## 실행 방법

```bash
cd SecureOfficeAI
docker compose up --build
```

| 서비스 | URL |
|--------|-----|
| Web UI | http://localhost:5173 |
| API Docs | http://localhost:8000/docs |
| Health | http://localhost:8000/health |

### 핸드폰에서 접속 (같은 Wi-Fi)

1. PC의 사설 IP 확인 (예: `192.168.0.15`)
2. 핸드폰 브라우저에서 접속:

```text
http://192.168.0.15:5173
```

프론트 nginx가 `/api`를 백엔드로 프록시하므로 **포트 하나**만 열면 됩니다.

### 집 밖 접속

포트포워딩으로 PC를 인터넷에 직접 공개하지 마세요.  
**Tailscale / WireGuard** 같은 VPN을 사용하세요.

---

## 데모 계정

| Username | Password | Role |
|----------|----------|------|
| admin | Admin123! | ADMIN |
| manager01 | Manager123! | MANAGER |
| employee01 | Employee123! | EMPLOYEE |
| employee02 | Employee123! | EMPLOYEE (RND) |

---

## PHASE 1 API

### Authentication
- `POST /api/auth/login`
- `POST /api/auth/refresh`
- `POST /api/auth/logout`

### User
- `GET /api/users/me`

### Chat
- `POST /api/chat`
- `GET /api/chat/sessions`
- `GET /api/chat/sessions/{id}`

### Health
- `GET /health`

---

## Database (Phase 1)

- `users`, `roles`, `user_roles`, `departments`
- `refresh_tokens`
- `chat_sessions`, `chat_messages`
- `audit_logs` (append-only 기반)

pgvector extension은 init 시 활성화됩니다 (RAG는 Phase 3).

---

## LLM Provider Abstraction

```text
LLMProvider
  ├── OllamaProvider   (현재)
  └── StubLLMProvider  (Ollama 미연결 시)
```

향후 `VLLMProvider`로 교체 가능하도록 `app/services/llm.py`에 인터페이스를 두었습니다.

---

## 개발 순서 (강제)

1. PHASE 1 — 구조 / Auth / RBAC / Chat UI  ← **현재**
2. PHASE 2 — Ollama 스트리밍 Chat
3. PHASE 3 — Document + Embedding + RAG
4. PHASE 4 — Permission + Policy Engine
5. PHASE 5 — Approval + Audit 강화
6. PHASE 6 — PC Agent + WebSocket Gateway
7. PHASE 7 — DOCX/XLSX/PDF 자동화
8. PHASE 8 — Security Hardening

다음 작업 지시 예: `PHASE 2 진행해`

---

## 로컬 개발 (Docker 없이 Backend만)

```bash
# Postgres가 localhost:5432 에서 떠 있어야 함
cd backend
python3 -m venv .venv
source .venv/bin/activate   # Windows: .venv\Scripts\activate
pip install -r requirements.txt
export POSTGRES_HOST=localhost
uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
```

Frontend:

```bash
cd frontend
npm install
npm run dev
```

---

## 보안 원칙 (요약)

1. 회사 문서를 외부 LLM API로 보내지 않음
2. 기본으로 OpenAI/Claude/Gemini API 사용 안 함
3. Shell 자유 실행 Tool 제공 안 함
4. 중요 작업은 승인 후 실행 (Phase 5+)
5. 시크릿/비밀번호 코드 하드코딩 금지 (환경변수 사용)
>>>>>>> 0a38ef9 (Initial TroubleOps repository: CloudOps lab simulator and SecureOffice stack.)
