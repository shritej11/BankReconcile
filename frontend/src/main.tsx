import { Breakdown } from "./Insights";
import { useState, useEffect } from "react";
import { createRoot } from "react-dom/client";
import {
  BrowserRouter,
  Link,
  NavLink,
  Routes,
  Route,
  Navigate,
  useNavigate,
  useParams,
} from "react-router-dom";
import { QueryClientProvider } from "@tanstack/react-query";
import {
  ArrowLeftRight,
  ChartColumn,
  FileUp,
  History as Clock,
  LayoutDashboard,
  LogOut,
  MessagesSquare,
  Scale,
  RefreshCw,
  Users,
  UserRound,
} from "lucide-react";
import {
  cache,
  request,
  useData,
  Role,
  date,
  amount,
  type Session,
  type Dashboard,
} from "./api";
import { Data, Action, Metrics, Feedback } from "./ui";
import { Transactions, Imports } from "./Transactions";
import { Disputes, AuditLog, History, RunDetails } from "./Reconcile";
import { AdminDashboard, AccountSettings } from "./Accounts";

import "./style.css";
import { Reports } from "./Reports";
import { Recovery, readRecoveryLink } from "./Recovery";

function Overview({ report = false }: { report?: boolean }) {
  const { id } = useParams();
  const query = useData<Dashboard>(
    "/analytics/dashboard" + (id ? "?runId=" + encodeURIComponent(id) : ""),
  );
  return (
    <>
      <div className="line">
        <h1>{report ? "Financial report" : "Overview"}</h1>
        {report ? (
          <button onClick={() => window.print()}>Print report</button>
        ) : (
          <Link className="primary" to="/reconcile">
            Reconcile →
          </Link>
        )}
      </div>
      <Data query={query}>
        {({
          transactions: t,
          reconciliation: r,
          disputes: d,
          financial: f,
          totalImports,
          totalReconciliationRuns,
        }) => (
          <>
            {!report && (
              <section>
                <h2>Workspace totals</h2>
                <Metrics
                  items={[
                    ["Transactions", t.totalTransactions],
                    ["Imports", totalImports],
                    ["Reconciliation runs", totalReconciliationRuns],
                    ["Open disputes", d.openDisputes],
                  ]}
                />
              </section>
            )}
            <section>
              <div className="line">
                <h2>
                  {id ? "Selected run" : "Latest reconciliation"}{" "}
                  {r && "#" + r.runId}
                </h2>
                <Link to="/reconcile">Run history</Link>
              </div>
              {r && f ? (
                <>
                  <p>
                    {date(r.executedAt)} · {r.totalReferences} references
                  </p>
                  <Metrics
                    items={[
                      ["Bank total", amount(r.totalBankAmount)],
                      ["Gateway total", amount(r.totalGatewayAmount)],
                      ["Net difference", amount(r.netDifference)],
                    ]}
                  />
                  <Breakdown run={r} />
                  <Metrics
                    items={[
                      ["Gross discrepancy", amount(f.grossDiscrepancyAmount)],
                      ["Resolved amount", amount(f.resolvedDiscrepancyAmount)],
                      [
                        "Outstanding amount",
                        amount(f.outstandingDiscrepancyAmount),
                      ],
                    ]}
                  />
                  <Link to={"/reconcile/" + r.runId}>View results →</Link>
                </>
              ) : (
                <p>
                  No reconciliation runs yet.{" "}
                  <Link to="/imports">View imports</Link>
                </p>
              )}
            </section>
            {!report && (
              <div className="columns">
                <section>
                  <h2>Transactions by source</h2>
                  <div className="row">
                    Bank ({t.bankTransactions})
                    <b>{amount(t.totalBankAmount)}</b>
                  </div>
                  <div className="row">
                    Gateway ({t.gatewayTransactions})
                    <b>{amount(t.totalGatewayAmount)}</b>
                  </div>
                  <div className="row">
                    Net difference<b>{amount(t.netDifference)}</b>
                  </div>
                  <Link to="/transactions">View transactions →</Link>
                </section>
                <section>
                  <h2>Disputes · {d.totalDisputes}</h2>
                  <div className="row">
                    In progress<b>{d.inProgressDisputes}</b>
                  </div>
                  <div className="row">
                    Resolved ({d.resolutionRate}%)<b>{d.resolvedDisputes}</b>
                  </div>
                  <div className="row">
                    Rejected<b>{d.rejectedDisputes}</b>
                  </div>
                  <Link to="/disputes">View disputes →</Link>
                </section>
              </div>
            )}
          </>
        )}
      </Data>
    </>
  );
}

const brand = (
  <div className="brand">
    <Scale size={22} />
    BankReconcile
  </div>
);
const links = [
  ["/", LayoutDashboard, "Overview"],
  ["/transactions", ArrowLeftRight, "Transactions"],
  ["/imports", FileUp, "Imports"],
  ["/reconcile", Scale, "Reconcile"],
  ["/disputes", MessagesSquare, "Disputes"],
  ["/reports", ChartColumn, "Reports"],
  ["/audit", Clock, "Audit log"],
  ["/admin", Users, "User management"],
  ["/account", UserRound, "My account"],
] as const;
function App() {
  const navigate = useNavigate();
  const [session, setSession] = useState<Omit<Session, "token"> | null>(() =>
    sessionStorage.getItem("token")
      ? JSON.parse(sessionStorage.getItem("profile") || "null")
      : null,
  );
  const [expired, setExpired] = useState(false);
  const [register, setRegister] = useState(false);
  const [created, setCreated] = useState("");
  const [changed, setChanged] = useState(false);
  const [recovery, setRecovery] = useState(readRecoveryLink);
  useEffect(() => {
    const open = () => {
      const link = readRecoveryLink();
      if (link) setRecovery(link);
    };
    window.addEventListener("hashchange", open);
    return () => window.removeEventListener("hashchange", open);
  }, []);
  const [logoutError, setLogoutError] = useState("");
  function logout() {
    sessionStorage.removeItem("profile");
    sessionStorage.removeItem("token");
    sessionStorage.removeItem("sessionId");
    setLogoutError("");
    cache.clear();
    setSession(null);
    navigate("/", { replace: true });
  }
  useEffect(() => {
    const expire = () => {
      setExpired(true);
      logout();
    };
    window.addEventListener("expired", expire);
    return () => window.removeEventListener("expired", expire);
  });
  if (recovery)
    return (
      <main className="login">
        <section>
          {brand}
          <Recovery
            key={recovery.type}
            mode={recovery}
            close={(reset) => {
              setRecovery(null);
              if (reset) {
                logout();
                setChanged(true);
              }
            }}
          />
        </section>
      </main>
    );
  if (!session)
    return (
      <main className="login">
        <section>
          {brand}
          <h1>{register ? "Create account" : "Sign in"}</h1>
          {register && (
            <p>
              New accounts have the Analyst role. Choose a username with 3–100
              characters and a passphrase of at least 15 characters (maximum 72
              UTF-8 bytes).
            </p>
          )}
          {created && (
            <p role="status">
              Account created. Sign in with your new password.
            </p>
          )}
          {expired && !register && <p>Your session expired. Sign in again.</p>}
          {changed && !register && (
            <p role="status">Password changed. Sign in again.</p>
          )}
          <Action
            key={register ? "register" : "login"}
            title={register ? "Create account" : "Sign in"}
            submit={async (form) => {
              if (register) {
                const account = await request<{ username: string }>(
                  "/auth/register",
                  "POST",
                  Object.fromEntries(form),
                );
                setCreated(account.username);
                setExpired(false);
                setRegister(false);
                return;
              }
              const user = await request<Session>(
                "/auth/login",
                "POST",
                Object.fromEntries(form),
              );
              if (
                !user.token ||
                !["ANALYST", "ADMIN", "MANAGER"].includes(user.role)
              )
                throw new Error("Invalid login response.");
              sessionStorage.setItem("token", user.token);
              if (user.sessionId)
                sessionStorage.setItem("sessionId", user.sessionId);
              const profile = { role: user.role, username: user.username };
              sessionStorage.setItem("profile", JSON.stringify(profile));
              setExpired(false);
              setChanged(false);
              setCreated("");
              setSession(profile);
            }}
          >
            <label>
              Username
              <input
                name="username"
                required
                autoComplete="username"
                defaultValue={created}
                minLength={register ? 3 : undefined}
                maxLength={100}
              />
            </label>
            <label>
              Password
              <input
                name="password"
                type="password"
                required
                minLength={register ? 15 : undefined}
                maxLength={register ? 72 : undefined}
                autoComplete={register ? "new-password" : "current-password"}
              />
            </label>
          </Action>
          <button
            type="button"
            onClick={() => {
              setCreated("");
              setRegister(!register);
            }}
          >
            {register ? "Back to sign in" : "Create account"}
          </button>
          {!register && (
            <button
              className="forgot"
              onClick={() => setRecovery({ type: "forgot", token: "" })}
            >
              Forgot password?
            </button>
          )}
        </section>
      </main>
    );
  const audit = session.role !== "ANALYST";
  const admin = session.role === "ADMIN";
  return (
    <Role.Provider value={session.role}>
      <aside>
        {brand}
        <nav>
          {links
            .filter(([path]) => path !== "/audit" || audit)
            .filter(([path]) => path !== "/admin" || admin)
            .map(([path, Icon, name]) => (
              <NavLink key={path} to={path}>
                <Icon size={18} />
                {name}
              </NavLink>
            ))}
        </nav>
      </aside>
      <div className="workspace">
        <Feedback />
        <header>
          <button
            aria-label="Refresh data"
            onClick={() => cache.invalidateQueries()}
          >
            <RefreshCw size={16} />
          </button>
          <b>{session.username}</b>
          <small>{session.role}</small>
          {logoutError && <span role="alert">{logoutError}</span>}
          <button
            onClick={async () => {
              try {
                if (sessionStorage.getItem("sessionId"))
                  await request("/auth/logout", "POST");
              } catch {
                setLogoutError("Unable to sign out. Retry.");
                return;
              }
              logout();
              setExpired(false);
            }}
          >
            <LogOut size={15} /> Sign out
          </button>
        </header>
        <main>
          <Routes>
            <Route path="/" element={<Overview />} />
            <Route path="/transactions" element={<Transactions />} />
            <Route path="/imports" element={<Imports />} />
            <Route path="/reconcile" element={<History />} />
            <Route path="/reconcile/:id" element={<RunDetails />} />
            <Route
              path="/reports/:id?"
              element={<Reports summary={<Overview report />} />}
            />
            <Route path="/disputes" element={<Disputes />} />
            {audit && <Route path="/audit" element={<AuditLog />} />}
            {admin && (
              <Route
                path="/admin"
                element={<AdminDashboard username={session.username} />}
              />
            )}
            <Route
              path="/account"
              element={
                <AccountSettings
                  username={session.username}
                  done={() => {
                    logout();
                    setChanged(true);
                  }}
                />
              }
            />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </main>
      </div>
    </Role.Provider>
  );
}
createRoot(document.getElementById("root")!).render(
  <QueryClientProvider client={cache}>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </QueryClientProvider>,
);
