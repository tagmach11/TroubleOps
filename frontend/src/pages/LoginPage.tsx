import { FormEvent, useState } from "react";
import { Navigate } from "react-router-dom";
import { useAuth } from "../auth/AuthContext";

export default function LoginPage() {
  const { user, login } = useAuth();
  const [username, setUsername] = useState("admin");
  const [password, setPassword] = useState("Admin123!");
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  if (user) return <Navigate to="/" replace />;

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await login(username, password);
    } catch (err) {
      setError(err instanceof Error ? err.message : "로그인 실패");
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="min-h-full px-4 py-10">
      <div className="mx-auto flex min-h-[calc(100vh-5rem)] max-w-md flex-col justify-center">
        <div className="mb-8">
          <p className="font-display text-3xl font-semibold tracking-tight text-ink-950">
            SecureOffice AI
          </p>
          <p className="mt-2 text-sm leading-relaxed text-ink-700">
            회사 내부망용 AI 업무지원. 문서와 질문은 외부 LLM으로 전송되지 않습니다.
          </p>
        </div>

        <form
          onSubmit={onSubmit}
          className="rounded-2xl border border-ink-700/10 bg-white/80 p-6 shadow-soft backdrop-blur"
        >
          <label className="block text-sm font-medium text-ink-800">
            사용자명
            <input
              className="mt-1.5 w-full rounded-xl border border-ink-700/15 bg-sand-50 px-3 py-2.5 outline-none ring-accent focus:ring-2"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              autoComplete="username"
              required
            />
          </label>
          <label className="mt-4 block text-sm font-medium text-ink-800">
            비밀번호
            <input
              type="password"
              className="mt-1.5 w-full rounded-xl border border-ink-700/15 bg-sand-50 px-3 py-2.5 outline-none ring-accent focus:ring-2"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              autoComplete="current-password"
              required
            />
          </label>

          {error && (
            <p className="mt-3 text-sm text-red-700" role="alert">
              {error}
            </p>
          )}

          <button
            type="submit"
            disabled={busy}
            className="mt-6 w-full rounded-xl bg-ink-950 px-4 py-3 text-sm font-semibold text-white transition hover:bg-ink-800 disabled:opacity-60"
          >
            {busy ? "로그인 중…" : "로그인"}
          </button>

          <p className="mt-4 text-xs leading-relaxed text-ink-700/80">
            데모 계정: admin / Admin123! · employee01 / Employee123!
          </p>
        </form>
      </div>
    </div>
  );
}
