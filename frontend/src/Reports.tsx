import { useState, type ReactNode } from "react";
import { useParams, useSearchParams } from "react-router-dom";
import { Download, FileSpreadsheet, FileText, Table2 } from "lucide-react";
import { useMutation } from "@tanstack/react-query";
import { useData, usePermissions, downloadReport, amount, label } from "./api";
import { Data, Table, Metrics } from "./ui";

const match = [
  "MATCHED",
  "AMOUNT_MISMATCH",
  "MISSING_IN_BANK",
  "MISSING_IN_GATEWAY",
];
const reports = {
  TRANSACTIONS: {
    name: "Transactions",
    date: "Import date",
    states: ["PENDING", ...match, "DUPLICATE"],
  },
  RECONCILIATION: { name: "Reconciliation", date: "Run date", states: match },
  DISPUTES: {
    name: "Disputes",
    date: "Date opened",
    states: ["OPEN", "IN_PROGRESS", "RESOLVED", "REJECTED"],
  },
  AUDIT: {
    name: "Audit history",
    date: "Event date",
    states: ["SUCCESS", "FAILED"],
  },
};
type Kind = keyof typeof reports;
type Preview = {
  columns: string[];
  rows: string[][];
  count: number;
  money: number[];
  totals: Record<string, string>;
  filters: string;
};
const formats = [
  ["XLSX", "Excel", FileSpreadsheet],
  ["CSV", "CSV", Table2],
  ["PDF", "PDF", FileText],
] as const;

export function Reports({ summary }: { summary: ReactNode }) {
  const { id } = useParams();
  const { review } = usePermissions();
  const [params, setParams] = useSearchParams();
  const types = (Object.keys(reports) as Kind[]).filter(
    (k) => k !== "AUDIT" || review,
  );
  const type = types.find((k) => k === params.get("type"));
  return (
    <>
      <div className="report-head">
        <h1>Reports</h1>
        <div className="report-tabs" role="group" aria-label="Report type">
          <button aria-pressed={!type} onClick={() => setParams({})}>
            Financial summary
          </button>
          {types.map((k) => (
            <button
              key={k}
              aria-pressed={type === k}
              onClick={() => setParams({ type: k })}
            >
              {reports[k].name}
            </button>
          ))}
        </div>
      </div>
      {type ? (
        <Export key={type + id} type={type} run={id} />
      ) : (
        <>
          <div className="report-shortcut">
            <button
              className="primary"
              onClick={() => setParams({ type: "RECONCILIATION" })}
            >
              <Download size={16} />
              Export reconciliation {id ? "#" + id : "results"}
            </button>
          </div>
          {summary}
        </>
      )}
    </>
  );
}

function Export({ type, run }: { type: Kind; run?: string }) {
  const config = reports[type];
  const byRun = type === "RECONCILIATION" || type === "DISPUTES";
  const initial =
    byRun && run ? new URLSearchParams({ runId: run }).toString() : "";
  const [filters, setFilters] = useState(initial);
  const [edited, setEdited] = useState(false);
  const base = "/reports/" + type;
  const query = useData<Preview>(base + "/preview?" + filters);
  const download = useMutation({
    mutationFn: (format: string) =>
      downloadReport(base + "/download/" + format + "?" + filters),
  });
  return (
    <section className="exports">
      <h2>{config.name}</h2>
      <p>
        {config.date} uses inclusive UTC days.
        {type === "TRANSACTIONS"
          ? " A date filter excludes manual entries without an import."
          : ""}
        {type === "RECONCILIATION"
          ? " Each run is counted separately. Select a run to avoid counting repeated comparisons."
          : ""}
      </p>
      <form
        onChange={() => {
          setEdited(true);
          download.reset();
        }}
        onSubmit={(e) => {
          e.preventDefault();
          const p = new URLSearchParams();
          new FormData(e.currentTarget).forEach((value, key) => {
            if (value) p.set(key, String(value));
          });
          if (p.toString() === filters) query.refetch();
          setFilters(p.toString());
          setEdited(false);
          download.reset();
        }}
      >
        <label>
          From
          <input type="date" name="from" />
        </label>
        <label>
          Through
          <input type="date" name="to" />
        </label>
        {byRun && (
          <label>
            Run ID
            <input
              name="runId"
              type="number"
              min="1"
              step="1"
              defaultValue={run}
              placeholder="All runs"
            />
          </label>
        )}
        {type === "TRANSACTIONS" && (
          <label>
            Source
            <select name="source">
              <option value="">All sources</option>
              <option value="BANK">Bank</option>
              <option value="GATEWAY">Gateway</option>
            </select>
          </label>
        )}
        <label>
          Status
          <select aria-label="Status" name="status">
            <option value="">All statuses</option>
            {config.states.map((state) => (
              <option key={state} value={state}>
                {label(state)}
              </option>
            ))}
          </select>
        </label>
        <button className="primary" disabled={query.isFetching}>
          Apply filters
        </button>
        <button
          type="reset"
          onClick={() => {
            setFilters(initial);
            setEdited(false);
            download.reset();
          }}
        >
          Reset
        </button>
      </form>
      {edited ? (
        <p role="status">
          Apply your filters to update the preview and downloads.
        </p>
      ) : (
        <Data query={query}>
          {(report) => (
            <>
              <Metrics
                items={[
                  ["Records", report.count],
                  ...Object.entries(report.totals).map(
                    ([k, v]): [string, string] => [k + " total", amount(v)],
                  ),
                ]}
              />
              <div className="line">
                <div>
                  <h2>Preview</h2>
                  <small>
                    Showing {report.rows.length} of {report.count} · Downloads
                    include every matching record
                  </small>
                </div>
                <div className="tools">
                  {formats.map(([format, name, Icon]) => (
                    <button
                      key={format}
                      disabled={
                        !report.count || download.isPending || query.isFetching
                      }
                      onClick={() => download.mutate(format)}
                    >
                      <Icon size={16} />
                      {download.isPending && download.variables === format
                        ? "Preparing…"
                        : name}
                    </button>
                  ))}
                </div>
              </div>
              {download.error && <p role="alert">{download.error.message}</p>}
              {download.data && (
                <p role="status">Download started for {download.data}</p>
              )}
              <Table headers={report.columns} empty={!report.count}>
                {report.rows.map((row, i) => (
                  <tr key={i}>
                    {row.map((cell, j) => (
                      <td
                        key={j}
                        className={report.money.includes(j) ? "numeric" : ""}
                      >
                        {!cell
                          ? "—"
                          : report.money.includes(j)
                            ? amount(cell)
                            : cell}
                      </td>
                    ))}
                  </tr>
                ))}
              </Table>
            </>
          )}
        </Data>
      )}
    </section>
  );
}
