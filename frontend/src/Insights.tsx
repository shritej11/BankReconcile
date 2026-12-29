import { useState } from "react";
import { Link } from "react-router-dom";
import {
  CircleCheck,
  CircleAlert,
  Minus,
  Equal,
  ChevronDown,
} from "lucide-react";
import { amount, type Run, type Dashboard } from "./api";

type Summary = NonNullable<Dashboard["reconciliation"]>;
export function categories(run: Summary) {
  return [
    {
      status: "MATCHED",
      name: "Matched",
      count: run.matched,
      color: "#087953",
    },
    {
      status: "AMOUNT_MISMATCH",
      name: "Amount mismatch",
      count: run.amountMismatch,
      color: "#c0730a",
    },
    {
      status: "MISSING_IN_BANK",
      name: "Missing in bank",
      count: run.missingInBank,
      color: "#3575be",
    },
    {
      status: "MISSING_IN_GATEWAY",
      name: "Missing in gateway",
      count: run.missingInGateway,
      color: "#8359ab",
    },
  ];
}
export function Breakdown({ run }: { run: Summary }) {
  const [hover, setHover] = useState("");
  const groups = categories(run);
  const selected = groups.find((g) => g.status === hover);
  const percent = (n: number) => (100 * n) / Math.max(run.totalReferences, 1);
  let end = 0;
  const stops = groups.map((g) => {
    const start = end;
    end += percent(g.count);
    return g.color + " " + start + "% " + end + "%";
  });
  return (
    <div className="breakdown">
      <div
        className="ring"
        style={{
          background: run.totalReferences
            ? "conic-gradient(" + stops.join(",") + ")"
            : "#dde3e4",
        }}
      >
        <strong>
          {selected
            ? Number(percent(selected.count).toFixed(2))
            : run.matchRate}
          %<small>{selected?.name ?? "Matched"}</small>
        </strong>
      </div>
      <div>
        {groups.map((g) => (
          <Link
            key={g.status}
            className="bar-link"
            to={"/reconcile/" + run.runId + "?status=" + g.status}
            onFocus={() => setHover(g.status)}
            onBlur={() => setHover("")}
            onMouseEnter={() => setHover(g.status)}
            onMouseLeave={() => setHover("")}
          >
            <span>{g.name}</span>
            <span className="track">
              <span
                style={{ width: percent(g.count) + "%", background: g.color }}
              />
            </span>
            <b>{g.count}</b>
          </Link>
        ))}
      </div>
    </div>
  );
}

export function Balance({ run }: { run: Run }) {
  const [expanded, setExpanded] = useState(true);
  const issues = run.totalReferences - run.matched;
  return (
    <div className="balance">
      <div className="equation">
        <div>
          <strong>{amount(run.totalBankAmount)}</strong>
          <small>Bank total</small>
        </div>
        <Minus size={17} />
        <div>
          <strong>{amount(run.totalGatewayAmount)}</strong>
          <small>Gateway total</small>
        </div>
        <Equal size={17} />
        <div>
          <strong>
            {issues ? (
              <CircleAlert color="#bb6700" />
            ) : (
              <CircleCheck color="#087953" />
            )}
            {amount(run.netDifference)}
          </strong>
          <small>Net difference</small>
        </div>
      </div>
      {expanded && (
        <div className="match-summary">
          <span>
            <b>{run.matched}</b> of {run.totalReferences} matched
          </span>
          <progress aria-label="Match rate" max={100} value={run.matchRate} />
          <b>{run.matchRate}%</b>
          <span>
            {issues} {issues === 1 ? "discrepancy" : "discrepancies"}
          </span>
        </div>
      )}
      <button
        aria-label="Match summary"
        aria-expanded={expanded}
        onClick={() => setExpanded(!expanded)}
      >
        <ChevronDown size={16} />
      </button>
    </div>
  );
}
