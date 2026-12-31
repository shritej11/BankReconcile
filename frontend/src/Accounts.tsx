import { Fragment, useState } from "react";
import { label, request, useData, type Session } from "./api";
import { Action, Data, Metrics, Pager, Table } from "./ui";
import { SecuritySettings } from "./Recovery";

type Account = Pick<Session, "username" | "role"> & {
  id: number;
  active: boolean;
  version: number;
};
const roles = ["ANALYST", "MANAGER", "ADMIN"] as const;
function RoleOptions() {
  return roles.map((role) => (
    <option key={role} value={role}>
      {label(role)}
    </option>
  ));
}

function NewPassword({ confirm = false }: { confirm?: boolean }) {
  return (
    <label>
      {confirm ? "Confirm new password" : "New password"}
      <input
        required
        type="password"
        name={confirm ? "confirmPassword" : "newPassword"}
        minLength={15}
        maxLength={72}
        autoComplete="new-password"
      />
    </label>
  );
}

export function AccountSettings({
  username,
  done,
}: {
  username: string;
  done: () => void;
}) {
  return (
    <>
      <h1>My account</h1>
      <section className="account-panel">
        <h2>Change password</h2>
        <p>
          Changing your password signs you out on all devices. Use at least 15
          characters and at most 72 bytes.
        </p>
        <Action
          title="Change password"
          after={done}
          submit={(form) => {
            const currentPassword = form.get("currentPassword");
            const newPassword = form.get("newPassword");
            if (newPassword !== form.get("confirmPassword"))
              throw new Error("The new passwords do not match.");
            return request("/auth/password", "PUT", {
              currentPassword,
              newPassword,
            });
          }}
        >
          <label>
            Username
            <input value={username} readOnly autoComplete="username" />
          </label>
          <label>
            Current password
            <input
              name="currentPassword"
              type="password"
              required
              autoComplete="current-password"
            />
          </label>
          <NewPassword />
          <NewPassword confirm />
        </Action>
      </section>
      <SecuritySettings />
    </>
  );
}

export function AdminDashboard({ username }: { username: string }) {
  const query = useData<Account[]>("/admin/users");
  const [edit, setEdit] = useState<Account>();
  const [create, setCreate] = useState(false);
  const [search, setSearch] = useState("");
  const [role, setRole] = useState("");
  const [page, setPage] = useState(0);
  const [message, setMessage] = useState("");
  function close() {
    setCreate(false);
    setEdit(undefined);
    setMessage("");
  }
  return (
    <>
      <div className="line">
        <h1>User management</h1>
        <button
          className="primary"
          onClick={() => {
            close();
            setCreate(true);
          }}
        >
          Add user
        </button>
      </div>
      {message && <p role="status">{message}</p>}
      {create && (
        <section>
          <h2>Create user</h2>
          <Action
            title="Create user"
            submit={async (form) => {
              const user = await request<Account>("/admin/users", "POST", {
                username: form.get("username"),
                password: form.get("newPassword"),
                role: form.get("role"),
              });
              close();
              setSearch("");
              setRole("");
              setPage(0);
              setMessage(
                "Created " + user.username + " as " + label(user.role) + ".",
              );
            }}
          >
            <label>
              Username
              <input
                required
                name="username"
                minLength={3}
                maxLength={100}
                autoComplete="off"
              />
            </label>
            <NewPassword />
            <label>
              Role
              <select name="role">
                <RoleOptions />
              </select>
            </label>
            <button type="button" onClick={close}>
              Cancel
            </button>
          </Action>
        </section>
      )}
      <Data query={query}>
        {(users) => {
          const active = users.filter((u) => u.active);
          const filtered = users
            .filter(
              (u) =>
                (!role || role === u.role) &&
                u.username.toLowerCase().includes(search.trim().toLowerCase()),
            )
            .sort((a, b) => a.username.localeCompare(b.username));
          const pages = Math.ceil(filtered.length / 15);
          const current = Math.max(0, Math.min(page, pages - 1));
          return (
            <>
              <section>
                <h2>Account overview</h2>
                <Metrics
                  items={[
                    ["Total users", users.length],
                    ["Active users", active.length],
                    [
                      "Active admins",
                      active.filter((u) => u.role === "ADMIN").length,
                    ],
                    ["Inactive users", users.length - active.length],
                  ]}
                />
              </section>
              <section>
                <div className="tools">
                  <input
                    type="search"
                    aria-label="Search users"
                    placeholder="Search users"
                    value={search}
                    onChange={(e) => {
                      setSearch(e.target.value);
                      setPage(0);
                    }}
                  />
                  <select
                    aria-label="Filter by role"
                    value={role}
                    onChange={(e) => {
                      setRole(e.target.value);
                      setPage(0);
                    }}
                  >
                    <option value="">All roles</option>
                    <RoleOptions />
                  </select>
                </div>
                <Table
                  empty={!filtered.length}
                  headers={["Username", "Role", "Status", "Access"]}
                >
                  {filtered
                    .slice(current * 15, current * 15 + 15)
                    .map((user) => (
                      <Fragment key={user.id}>
                        <tr>
                          <td>{user.username}</td>
                          <td>{label(user.role)}</td>
                          <td>
                            <span
                              className={
                                user.active ? "badge SUCCESS" : "badge"
                              }
                            >
                              {user.active ? "Active" : "Inactive"}
                            </span>
                          </td>
                          <td>
                            {user.username === username ? (
                              <small>Your account</small>
                            ) : (
                              <button
                                onClick={() => {
                                  close();
                                  setEdit(user);
                                }}
                              >
                                Manage
                              </button>
                            )}
                          </td>
                        </tr>
                        {edit?.id === user.id && (
                          <tr className="editor">
                            <td colSpan={4}>
                              <p>
                                Access changes sign this user out on all
                                devices.
                              </p>
                              <Action
                                title="Save changes"
                                submit={async (form) => {
                                  const role = form.get("role");
                                  const enabled =
                                    form.get("status") === "active";
                                  if (
                                    role === edit.role &&
                                    enabled === edit.active
                                  )
                                    throw new Error(
                                      "Select a different role or status.",
                                    );
                                  if (
                                    (role === "ADMIN" || !enabled) &&
                                    !window.confirm(
                                      "Save " +
                                        edit.username +
                                        " as " +
                                        (enabled ? "active" : "inactive") +
                                        " " +
                                        String(role) +
                                        "?",
                                    )
                                  )
                                    return;
                                  await request(
                                    "/admin/users/" + edit.id,
                                    "PUT",
                                    {
                                      role,
                                      active: enabled,
                                      version: edit.version,
                                    },
                                  );
                                  close();
                                  setMessage(
                                    "Updated access for " + edit.username + ".",
                                  );
                                }}
                              >
                                <label>
                                  Role
                                  <select
                                    aria-label="Role"
                                    name="role"
                                    defaultValue={edit.role}
                                  >
                                    <RoleOptions />
                                  </select>
                                </label>
                                <label>
                                  Status
                                  <select
                                    aria-label="Status"
                                    name="status"
                                    defaultValue={
                                      edit.active ? "active" : "inactive"
                                    }
                                  >
                                    <option value="active">Active</option>
                                    <option value="inactive">Inactive</option>
                                  </select>
                                </label>
                                <button type="button" onClick={close}>
                                  Cancel
                                </button>
                              </Action>
                            </td>
                          </tr>
                        )}
                      </Fragment>
                    ))}
                </Table>
                <Pager page={current} pages={pages} set={setPage} />
              </section>
            </>
          );
        }}
      </Data>
    </>
  );
}
