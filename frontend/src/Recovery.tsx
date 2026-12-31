import { useState } from "react";
import { request, useData, date } from "./api";
import { Action, Data } from "./ui";

type Mode = { type: "forgot" | "reset" | "verify"; token: string };
type Device = {
  id: string;
  device: string;
  started: string;
  renewed: string;
  expires: string;
  current: boolean;
};
type Address = { email: string | null; available: boolean };

export function readRecoveryLink(): Mode | null {
  const match = location.hash.match(/^#(verify|reset)=([A-Za-z0-9_-]+)$/);
  if (!match) return null;
  history.replaceState(history.state, "", location.pathname + location.search);
  return { type: match[1] === "verify" ? "verify" : "reset", token: match[2] };
}

export function Recovery({
  mode,
  close,
}: {
  mode: Mode;
  close: (reset: boolean) => void;
}) {
  const [done, setDone] = useState(false);
  const { token, type } = mode;
  const title = {
    verify: "Verify recovery email",
    forgot: "Forgot password",
    reset: "Reset password",
  }[type];
  return (
    <>
      <h1>{title}</h1>
      {done ? (
        <p role="status">
          {type === "forgot"
            ? "If your account has a verified email, you’ll receive a reset link. It expires in 15 minutes."
            : "Your recovery email is verified."}
        </p>
      ) : (
        <Action
          title={type === "forgot" ? "Send reset link" : title}
          after={() => (type === "reset" ? close(true) : setDone(true))}
          submit={(form) => {
            if (type === "forgot")
              return request("/auth/forgot", "POST", {
                username: form.get("username"),
              });
            if (type === "verify")
              return request("/auth/verify-email", "POST", { token });
            const newPassword = form.get("newPassword");
            if (newPassword !== form.get("confirm"))
              throw new Error("Passwords do not match.");
            return request("/auth/reset", "POST", { token, newPassword });
          }}
        >
          {type === "forgot" && (
            <label>
              Username
              <input
                required
                autoComplete="username"
                maxLength={100}
                name="username"
              />
            </label>
          )}
          {type === "verify" && (
            <p>Confirm this address only if you requested it in My account.</p>
          )}
          {type === "reset" && (
            <>
              <p>
                Choose a new passphrase with at least 15 characters and at most
                72 UTF-8 bytes.
              </p>
              <label>
                New password
                <input
                  required
                  type="password"
                  minLength={15}
                  maxLength={72}
                  autoComplete="new-password"
                  name="newPassword"
                />
              </label>
              <label>
                Confirm new password
                <input
                  required
                  type="password"
                  minLength={15}
                  maxLength={72}
                  autoComplete="new-password"
                  name="confirm"
                />
              </label>
            </>
          )}
        </Action>
      )}
      <button onClick={() => close(false)}>Back</button>
    </>
  );
}

export function SecuritySettings() {
  const devices = useData<Device[]>("/auth/sessions");
  const address = useData<Address>("/auth/recovery");
  const [sent, setSent] = useState(false);
  return (
    <>
      <section className="account-panel">
        <h2>Recovery email</h2>
        <Data query={address}>
          {(a) =>
            !a.available ? (
              <p>Email recovery is not configured on this server.</p>
            ) : (
              <>
                <p>
                  {a.email
                    ? "Verified email · " + a.email
                    : "Add a recovery address so you can reset your password."}
                </p>
                {sent ? (
                  <p role="status">
                    Check your inbox and verify your email within 15 minutes.
                  </p>
                ) : (
                  <Action
                    title="Send verification link"
                    after={() => setSent(true)}
                    submit={(form) =>
                      request(
                        "/auth/recovery",
                        "POST",
                        Object.fromEntries(form),
                      )
                    }
                  >
                    <label>
                      Recovery address
                      <input
                        name="email"
                        type="email"
                        required
                        autoComplete="email"
                        maxLength={254}
                      />
                    </label>
                    <label>
                      Confirm account password
                      <input
                        name="password"
                        type="password"
                        autoComplete="current-password"
                        required
                        maxLength={72}
                      />
                    </label>
                  </Action>
                )}
              </>
            )
          }
        </Data>
      </section>
      <section>
        <h2>Active sessions</h2>
        <Data query={devices}>
          {(sessions) =>
            sessions.map((s) => (
              <article key={s.id}>
                <div className="line">
                  <b>{s.current ? "This session" : "Other session"}</b>
                  <small>Signed in {date(s.started)}</small>
                </div>
                <p>{s.device}</p>
                <small>
                  Last renewed {date(s.renewed)} · Expires {date(s.expires)}
                </small>
                {!s.current && (
                  <Action
                    title="Sign out device"
                    notice="Session revoked"
                    submit={() => request("/auth/sessions/" + s.id, "DELETE")}
                  />
                )}
              </article>
            ))
          }
        </Data>
      </section>
    </>
  );
}
