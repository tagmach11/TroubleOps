import { FormEvent, useEffect, useMemo, useRef, useState } from "react";
import {
  api,
  type ChatMessage,
  type ChatSessionSummary,
} from "../api/client";
import { useAuth } from "../auth/AuthContext";

type NavKey = "chat" | "documents" | "approvals" | "devices" | "admin";

export default function ChatPage() {
  const { user, logout } = useAuth();
  const [nav, setNav] = useState<NavKey>("chat");
  const [sessions, setSessions] = useState<ChatSessionSummary[]>([]);
  const [sessionId, setSessionId] = useState<string | undefined>();
  const [messages, setMessages] = useState<ChatMessage[]>([]);
  const [input, setInput] = useState("");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [llmOk, setLlmOk] = useState<boolean | null>(null);
  const [sidebarOpen, setSidebarOpen] = useState(false);
  const bottomRef = useRef<HTMLDivElement>(null);

  const roleLabel = useMemo(
    () => user?.roles.map((r) => r.name).join(", ") ?? "",
    [user]
  );

  async function refreshSessions() {
    const list = await api.sessions();
    setSessions(list);
  }

  useEffect(() => {
    void refreshSessions().catch(() => undefined);
    void api
      .health()
      .then((h) => setLlmOk(h.llm_reachable))
      .catch(() => setLlmOk(false));
  }, []);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth" });
  }, [messages, busy]);

  async function openSession(id: string) {
    setError(null);
    setSessionId(id);
    setSidebarOpen(false);
    const session = await api.session(id);
    setMessages(session.messages);
  }

  function newChat() {
    setSessionId(undefined);
    setMessages([]);
    setError(null);
    setSidebarOpen(false);
  }

  async function onSend(e: FormEvent) {
    e.preventDefault();
    const text = input.trim();
    if (!text || busy) return;
    setInput("");
    setBusy(true);
    setError(null);

    const optimistic: ChatMessage = {
      id: `tmp-${Date.now()}`,
      role: "user",
      content: text,
      created_at: new Date().toISOString(),
    };
    setMessages((prev) => [...prev, optimistic]);

    try {
      const resp = await api.chat(text, sessionId);
      setSessionId(resp.session_id);
      setLlmOk(resp.llm_available);
      setMessages((prev) => [
        ...prev.filter((m) => m.id !== optimistic.id),
        resp.message,
        resp.assistant_message,
      ]);
      await refreshSessions();
    } catch (err) {
      setMessages((prev) => prev.filter((m) => m.id !== optimistic.id));
      setError(err instanceof Error ? err.message : "전송 실패");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="flex h-full overflow-hidden">
      {/* Mobile overlay */}
      {sidebarOpen && (
        <button
          className="fixed inset-0 z-20 bg-ink-950/40 md:hidden"
          aria-label="사이드바 닫기"
          onClick={() => setSidebarOpen(false)}
        />
      )}

      <aside
        className={[
          "fixed inset-y-0 left-0 z-30 flex w-[280px] flex-col border-r border-ink-700/10 bg-ink-950 text-sand-50 transition-transform md:static md:translate-x-0",
          sidebarOpen ? "translate-x-0" : "-translate-x-full",
        ].join(" ")}
      >
        <div className="border-b border-white/10 px-4 py-4">
          <p className="font-display text-xl font-semibold">SecureOffice AI</p>
          <p className="mt-1 text-xs text-white/60">PHASE 1 · Local First</p>
        </div>

        <nav className="space-y-1 px-2 py-3 text-sm">
          {(
            [
              ["chat", "Chat"],
              ["documents", "Documents"],
              ["approvals", "Approvals"],
              ["devices", "Devices"],
              ["admin", "Admin"],
            ] as const
          ).map(([key, label]) => (
            <button
              key={key}
              onClick={() => {
                setNav(key);
                if (key === "chat") setSidebarOpen(false);
              }}
              className={[
                "w-full rounded-lg px-3 py-2 text-left transition",
                nav === key
                  ? "bg-accent text-white"
                  : "text-white/75 hover:bg-white/10",
              ].join(" ")}
            >
              {label}
            </button>
          ))}
        </nav>

        <div className="mt-2 flex-1 overflow-y-auto px-2 pb-3">
          <button
            onClick={newChat}
            className="mb-2 w-full rounded-lg border border-white/15 px-3 py-2 text-left text-sm text-white/90 hover:bg-white/10"
          >
            + New Chat
          </button>
          <p className="mb-1 px-2 text-[11px] uppercase tracking-wider text-white/40">
            Chats
          </p>
          <ul className="space-y-0.5">
            {sessions.map((s) => (
              <li key={s.id}>
                <button
                  onClick={() => void openSession(s.id)}
                  className={[
                    "w-full truncate rounded-lg px-3 py-2 text-left text-sm",
                    sessionId === s.id
                      ? "bg-white/15 text-white"
                      : "text-white/70 hover:bg-white/10",
                  ].join(" ")}
                >
                  {s.title}
                </button>
              </li>
            ))}
          </ul>
        </div>

        <div className="border-t border-white/10 px-4 py-3 text-xs text-white/70">
          <p className="font-medium text-white">{user?.full_name}</p>
          <p className="mt-0.5">{roleLabel}</p>
          <p className="mt-0.5 text-white/50">
            {user?.department?.name ?? "부서 없음"}
          </p>
          <button
            onClick={() => void logout()}
            className="mt-3 text-accent-light hover:underline"
          >
            로그아웃
          </button>
        </div>
      </aside>

      <main className="flex min-w-0 flex-1 flex-col">
        <header className="flex items-center gap-3 border-b border-ink-700/10 bg-white/60 px-4 py-3 backdrop-blur">
          <button
            className="rounded-lg border border-ink-700/15 px-2.5 py-1.5 text-sm md:hidden"
            onClick={() => setSidebarOpen(true)}
          >
            메뉴
          </button>
          <div className="min-w-0 flex-1">
            <h1 className="truncate font-display text-lg font-semibold text-ink-950">
              {nav === "chat" ? "AI Chat" : nav}
            </h1>
            <p className="text-xs text-ink-700">
              LLM:{" "}
              {llmOk === null
                ? "확인 중…"
                : llmOk
                  ? "Ollama 연결됨"
                  : "Ollama 미연결 (스텁 응답)"}
            </p>
          </div>
        </header>

        {nav !== "chat" ? (
          <div className="flex flex-1 items-center justify-center p-8 text-center">
            <div>
              <p className="font-display text-2xl text-ink-950">{nav}</p>
              <p className="mt-2 max-w-sm text-sm text-ink-700">
                이 메뉴는 이후 Phase에서 활성화됩니다. 지금은 Chat과 인증/RBAC이
                동작합니다.
              </p>
            </div>
          </div>
        ) : (
          <>
            <div className="flex-1 overflow-y-auto px-4 py-6">
              <div className="mx-auto flex max-w-3xl flex-col gap-4">
                {messages.length === 0 && (
                  <div className="rounded-2xl border border-dashed border-ink-700/20 bg-white/50 px-6 py-10 text-center">
                    <p className="font-display text-2xl text-ink-950">
                      무엇을 도와드릴까요?
                    </p>
                    <p className="mt-2 text-sm text-ink-700">
                      로그인된 계정 권한 안에서만 동작합니다. 외부 API로 데이터가
                      나가지 않습니다.
                    </p>
                  </div>
                )}

                {messages.map((m) => (
                  <div
                    key={m.id}
                    className={[
                      "max-w-[92%] rounded-2xl px-4 py-3 text-sm leading-relaxed whitespace-pre-wrap",
                      m.role === "user"
                        ? "ml-auto bg-ink-950 text-white"
                        : "mr-auto border border-ink-700/10 bg-white text-ink-900 shadow-soft",
                    ].join(" ")}
                  >
                    {m.content}
                  </div>
                ))}

                {busy && (
                  <div className="mr-auto rounded-2xl border border-ink-700/10 bg-white px-4 py-3 text-sm text-ink-700">
                    응답 생성 중…
                  </div>
                )}
                {error && (
                  <p className="text-center text-sm text-red-700">{error}</p>
                )}
                <div ref={bottomRef} />
              </div>
            </div>

            <form
              onSubmit={onSend}
              className="border-t border-ink-700/10 bg-white/80 px-4 py-3 backdrop-blur"
            >
              <div className="mx-auto flex max-w-3xl gap-2">
                <input
                  value={input}
                  onChange={(e) => setInput(e.target.value)}
                  placeholder="메시지 입력…"
                  className="min-w-0 flex-1 rounded-xl border border-ink-700/15 bg-sand-50 px-4 py-3 text-sm outline-none ring-accent focus:ring-2"
                  disabled={busy}
                />
                <button
                  type="submit"
                  disabled={busy || !input.trim()}
                  className="rounded-xl bg-accent px-4 py-3 text-sm font-semibold text-white hover:bg-accent-light disabled:opacity-50"
                >
                  전송
                </button>
              </div>
            </form>
          </>
        )}
      </main>
    </div>
  );
}
