import { Balance, categories } from "./Insights";
import { useSearchParams } from "react-router-dom";
import { Fragment, useState } from "react";
import { Link, useParams, useNavigate } from "react-router-dom";
import {
  amount,
  date,
  request,
  useData,
  usePermissions,
  type Run,
  type Upload,
  type Page,
  type Result,
  type Dispute,
  type Audit,
} from "./api";
import { Action, Data, Pager, Status, Table, useFilter } from "./ui";

function NewRun() {
  const query = useData<Upload[]>("/imports");
  const navigate = useNavigate();
  return (
    <section>
      <h2>Compare imports</h2>
      <Data query={query}>
        {(files) =>
          ["BANK", "GATEWAY"].every((source) =>
            files.some((f) => f.source === source),
          ) ? (
            <Action
              title="Run reconciliation"
              notice="Reconciliation completed"
              submit={async (form) => {
                const result = await request<{ runId: number }>(
                  "/reconciliation/run",
                  "POST",
                  {
                    bankImportId: Number(form.get("BANK")),
                    gatewayImportId: Number(form.get("GATEWAY")),
                  },
                );
                navigate("/reconcile/" + result.runId);
              }}
            >
              {["BANK", "GATEWAY"].map((s) => (
                <select key={s} aria-label={s} name={s} required>
                  <option value="">
                    {s === "BANK" ? "Bank file" : "Gateway file"}
                  </option>
                  {files
                    .filter((f) => f.source === s)
                    .map((f) => (
                      <option key={f.id} value={f.id}>
                        #{f.id} · {f.fileName}
                      </option>
                    ))}
                </select>
              ))}
            </Action>
          ) : (
            <p>
              <Link to="/imports">Upload a bank file and a gateway file</Link>{" "}
              to start.
            </p>
          )
        }
      </Data>
    </section>
  );
}
export function History() {
  const [page, setPage] = useState(0);
  const query = useData<Page<Run>>("/reconciliation/history?page=" + page);
  const { write } = usePermissions();
  return (
    <>
      <h1>Reconcile</h1>
      {write && <NewRun />}
      <section>
        <h2>Run history</h2>
        <Data query={query}>
          {(data) => (
            <>
              <Table
                empty={!data.content.length}
                headers={[
                  "Run",
                  "Executed",
                  "Bank file",
                  "Gateway file",
                  "References",
                  "Match rate",
                  "Difference",
                ]}
              >
                {data.content.map((r) => (
                  <tr key={r.runId}>
                    <td>
                      <Link to={"/reconcile/" + r.runId}>Run #{r.runId}</Link>
                    </td>
                    <td>{date(r.executedAt)}</td>
                    <td>#{r.bankImportId}</td>
                    <td>#{r.gatewayImportId}</td>
                    <td>{r.totalReferences}</td>
                    <td>{r.matchRate}%</td>
                    <td>{amount(r.netDifference)}</td>
                  </tr>
                ))}
              </Table>
              <Pager page={page} set={setPage} pages={data.totalPages} />
            </>
          )}
        </Data>
      </section>
    </>
  );
}
export function RunDetails() {
  const { id } = useParams();
  const path = "/reconciliation/history/" + encodeURIComponent(id!);
  const query = useData<Run>(path);
  return (
    <>
      <Link to="/reconcile">← Run history</Link>
      <Data query={query}>
        {(r) => (
          <>
            <div className="line">
              <h1>Reconcile · Run #{r.runId}</h1>
              <Link to={"/reports/" + r.runId}>Financial report →</Link>
            </div>
            <section>
              <p>
                {date(r.executedAt)} · Bank #{r.bankImportId} and gateway #
                {r.gatewayImportId}
              </p>
              <Balance run={r} />
              <Results key={id} path={path} run={r} />
            </section>
          </>
        )}
      </Data>
    </>
  );
}
function Results({ path, run }: { path: string; run: Run }) {
  const [params, setParams] = useSearchParams();
  const groups = categories(run);
  const status =
    groups.find((g) => g.status === params.get("status"))?.status ?? "";
  const requested = Number(params.get("page"));
  const page =
    Number.isSafeInteger(requested) && requested > 0 && requested <= 2147483647
      ? requested
      : 0;
  const change = (next: string, p = 0) => {
    setActive(undefined);
    setParams({
      ...(next ? { status: next } : {}),
      ...(p ? { page: String(p) } : {}),
    });
  };
  const query = useData<Page<Result>>(
    path + "/results?page=" + page + (status ? "&status=" + status : ""),
  );
  const { write } = usePermissions();
  const [active, setActive] = useState<number>();
  const navigate = useNavigate();
  return (
    <>
      <div className="segments" role="group" aria-label="Filter results">
        {[
          { status: "", name: "All", count: run.totalReferences },
          ...groups,
        ].map((g) => (
          <button
            key={g.status}
            aria-pressed={status === g.status}
            onClick={() => change(g.status)}
          >
            {g.name} <b>{g.count}</b>
          </button>
        ))}
      </div>
      <Data query={query}>
        {(data) => (
          <>
            <Table
              headers={[
                "Reference",
                "Bank",
                "Gateway",
                "Difference",
                "Status",
                "",
              ]}
              empty={!data.content.length}
            >
              {data.content.map((r) => (
                <Fragment key={r.id}>
                  <tr>
                    <td>{r.referenceId}</td>
                    <td>{amount(r.bankAmount)}</td>
                    <td>{amount(r.gatewayAmount)}</td>
                    <td>{amount(r.difference)}</td>
                    <td>
                      <Status value={r.status} />
                    </td>
                    <td>
                      {write && r.status !== "MATCHED" && (
                        <button onClick={() => setActive(r.id)}>
                          Raise dispute
                        </button>
                      )}
                    </td>
                  </tr>
                  {active === r.id && (
                    <tr className="editor">
                      <td colSpan={6}>
                        <Action
                          title="Submit dispute"
                          notice="Dispute opened"
                          after={() => navigate("/disputes")}
                          submit={(form) =>
                            request("/disputes", "POST", {
                              reconciliationResultId: r.id,
                              reason: form.get("reason"),
                            })
                          }
                        >
                          <input
                            name="reason"
                            placeholder="Reason"
                            aria-label="Reason"
                            required
                            maxLength={1000}
                          />
                          <button
                            type="button"
                            onClick={() => setActive(undefined)}
                          >
                            Cancel
                          </button>
                        </Action>
                      </td>
                    </tr>
                  )}
                </Fragment>
              ))}
            </Table>
            <Pager
              page={page}
              pages={data.totalPages}
              set={(n) => change(status, n)}
            />
          </>
        )}
      </Data>
    </>
  );
}
export function Disputes() {
  const f = useFilter();
  const { write, review } = usePermissions();
  const query = useData<Page<Dispute>>("/disputes" + f.params);
  return (
    <>
      <div className="line">
        <h1>Disputes</h1>
        {f.filter(["OPEN", "IN_PROGRESS", "RESOLVED", "REJECTED"])}
      </div>
      <section>
        <Data query={query}>
          {(data) => (
            <>
              {data.content.length === 0 && <p>No disputes found.</p>}
              {data.content.map((d) => (
                <article key={d.id}>
                  <div className="line">
                    <h2>
                      #{d.id} · {d.referenceId}
                    </h2>
                    <Status value={d.disputeStatus} />
                  </div>
                  <small>
                    <Link to={"/reconcile/" + d.reconciliationRunId}>
                      Run #{d.reconciliationRunId}
                    </Link>{" "}
                    · {d.raisedBy} · {date(d.createdAt)} · Difference{" "}
                    {amount(d.difference)}
                  </small>
                  <p>{d.reason}</p>
                  {d.resolutionRemarks && (
                    <p>
                      {d.resolvedBy} · {d.resolutionRemarks}
                    </p>
                  )}
                  {write && d.disputeStatus === "OPEN" && (
                    <Action
                      title="Investigate"
                      notice="Investigation started"
                      submit={() =>
                        request("/disputes/" + d.id + "/investigate", "PATCH")
                      }
                    />
                  )}
                  {review && d.disputeStatus === "IN_PROGRESS" && (
                    <Action
                      title="Submit decision"
                      notice="Decision recorded"
                      submit={(form) =>
                        request(
                          "/disputes/" + d.id + "/resolve",
                          "PATCH",
                          Object.fromEntries(form),
                        )
                      }
                    >
                      <select aria-label="Decision" name="status" required>
                        <option value="">Decision</option>
                        <option value="RESOLVED">Resolve</option>
                        <option value="REJECTED">Reject</option>
                      </select>
                      <input
                        aria-label="Remarks"
                        required
                        name="resolutionRemarks"
                        maxLength={1000}
                        placeholder="Resolution remarks"
                      />
                    </Action>
                  )}
                </article>
              ))}
              <Pager page={f.page} pages={data.totalPages} set={f.setPage} />
            </>
          )}
        </Data>
      </section>
    </>
  );
}
export function AuditLog() {
  const f = useFilter();
  const [user, setUser] = useState("");
  const query = useData<Page<Audit>>(
    "/audit-logs" +
      f.params +
      (user ? "&username=" + encodeURIComponent(user) : ""),
  );
  return (
    <>
      <h1>Audit log</h1>
      <section>
        <form
          onSubmit={(e) => {
            e.preventDefault();
            setUser(
              String(new FormData(e.currentTarget).get("username")).trim(),
            );
            f.setPage(0);
          }}
        >
          {f.filter(["SUCCESS", "FAILED"])}
          <input name="username" aria-label="Username" placeholder="Username" />
          <button>Search</button>
        </form>
        <Data query={query}>
          {(data) => (
            <>
              <Table
                empty={!data.content.length}
                headers={[
                  "Time",
                  "Actor",
                  "Action",
                  "Resource",
                  "Status",
                  "Failure",
                ]}
              >
                {data.content.map((a) => (
                  <tr key={a.id}>
                    <td>{date(a.occurredAt)}</td>
                    <td>{a.username || a.actor}</td>
                    <td>
                      {a.action.replaceAll("_", " ")}
                      {a.report && (
                        <small className="audit-report">{a.report}</small>
                      )}
                    </td>
                    <td>{a.resourceId ?? "—"}</td>
                    <td>
                      <Status value={a.status} />
                    </td>
                    <td>{a.failureType}</td>
                  </tr>
                ))}
              </Table>
              <Pager page={f.page} pages={data.totalPages} set={f.setPage} />
            </>
          )}
        </Data>
      </section>
    </>
  );
}
