import { useState, Fragment } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  request,
  useData,
  usePermissions,
  amount,
  date,
  label,
  type Entry,
  type Upload,
} from "./api";
import { Action, Data, Pager, Status, Table } from "./ui";

function cents(value: string) {
  const [units, fraction = ""] = value.split(".");
  return BigInt(units) * 100n + BigInt(fraction.padEnd(2, "0").slice(0, 2));
}

function Source({ value }: { value?: string }) {
  return (
    <select name="source" aria-label="Source" defaultValue={value}>
      <option value="BANK">Bank</option>
      <option value="GATEWAY">Gateway</option>
    </select>
  );
}
function Editor({ entry, close }: { entry?: Entry; close: () => void }) {
  return (
    <Action
      title="Save"
      notice={entry ? "Transaction updated" : "Transaction added"}
      after={close}
      submit={(form) =>
        request(
          entry ? "/transactions/" + entry.id : "/transactions",
          entry ? "PUT" : "POST",
          Object.fromEntries(form),
        )
      }
    >
      <input
        aria-label="Reference"
        name="referenceId"
        defaultValue={entry?.referenceId}
        maxLength={100}
        placeholder="Reference"
        required
      />
      <input
        aria-label="Amount"
        type="number"
        name="amount"
        placeholder="Amount"
        min="0.01"
        step="0.01"
        defaultValue={entry?.amount}
        required
      />
      <Source value={entry?.source} />
      <button type="button" onClick={close}>
        Cancel
      </button>
    </Action>
  );
}
export function Transactions() {
  const [params] = useSearchParams();
  const id = params.get("import");
  const query = useData<Entry[]>(
    id
      ? "/imports/" + encodeURIComponent(id) + "/transactions"
      : "/transactions",
  );
  const { write, admin } = usePermissions();
  const [edit, setEdit] = useState<number>();
  const [search, setSearch] = useState("");
  const [source, setSource] = useState("");
  const [status, setStatus] = useState("");
  const [minimum, setMinimum] = useState("");
  const [maximum, setMaximum] = useState("");
  const [sort, setSort] = useState("");
  const valid = [minimum, maximum].every(
    (value) => !value || /^\d{1,17}(\.\d{0,2})?$/.test(value),
  );
  const invalid =
    !valid || Boolean(minimum && maximum && cents(minimum) > cents(maximum));
  const [page, setPage] = useState(0);
  const rows =
    query.data?.filter(
      (t) =>
        !invalid &&
        (!status || t.status === status) &&
        (!minimum || cents(t.amount) >= cents(minimum)) &&
        (!maximum || cents(t.amount) <= cents(maximum)) &&
        (!source || t.source === source) &&
        t.referenceId.toLowerCase().includes(search.trim().toLowerCase()),
    ) ?? [];
  if (sort)
    rows.sort((a, b) =>
      sort === "reference"
        ? a.referenceId.localeCompare(b.referenceId)
        : Math.sign(Number(cents(a.amount) - cents(b.amount))) *
          (sort === "low" ? 1 : -1),
    );
  const pages = Math.ceil(rows.length / 20);
  const current = Math.min(page, Math.max(0, pages - 1));
  const close = () => setEdit(undefined);
  return (
    <>
      <div className="line">
        <h1>Transactions {id && "#" + id}</h1>
        {id ? (
          <Link to="/transactions">All transactions</Link>
        ) : (
          write && (
            <button className="primary" onClick={() => setEdit(0)}>
              Add transaction
            </button>
          )
        )}
      </div>
      {edit === 0 && (
        <section>
          <Editor close={close} />
        </section>
      )}
      <section>
        <div className="tools filters" onChange={() => setPage(0)}>
          <input
            type="search"
            aria-label="Search references"
            placeholder="Search references"
            value={search}
            onChange={(e) => {
              setSearch(e.target.value);
              setPage(0);
            }}
          />
          <select
            aria-label="Filter source"
            value={source}
            onChange={(e) => {
              setSource(e.target.value);
              setPage(0);
            }}
          >
            <option value="">All sources</option>
            <option value="BANK">Bank</option>
            <option value="GATEWAY">Gateway</option>
          </select>
          <select
            aria-label="Filter status"
            value={status}
            onChange={(e) => setStatus(e.target.value)}
          >
            <option value="">All statuses</option>
            {[
              "PENDING",
              "MATCHED",
              "AMOUNT_MISMATCH",
              "MISSING_IN_BANK",
              "MISSING_IN_GATEWAY",
              "DUPLICATE",
            ].map((s) => (
              <option key={s} value={s}>
                {label(s)}
              </option>
            ))}
          </select>
          <input
            inputMode="decimal"
            aria-label="Minimum amount"
            placeholder="Min amount"
            value={minimum}
            onChange={(e) => setMinimum(e.target.value)}
          />
          <input
            inputMode="decimal"
            aria-label="Maximum amount"
            placeholder="Max amount"
            value={maximum}
            onChange={(e) => setMaximum(e.target.value)}
          />
          <select
            aria-label="Sort transactions"
            value={sort}
            onChange={(e) => setSort(e.target.value)}
          >
            <option value="">Default order</option>
            <option value="high">Highest amount</option>
            <option value="low">Lowest amount</option>
            <option value="reference">Reference A–Z</option>
          </select>
          <button
            onClick={() => {
              setMinimum("");
              setMaximum("");
              setSearch("");
              setSource("");
              setStatus("");
              setSort("");
              setPage(0);
            }}
          >
            Clear filters
          </button>
        </div>
        {invalid ? (
          <p role="alert">
            {valid
              ? "Minimum exceeds maximum."
              : "Enter positive amounts with up to two decimal places."}
          </p>
        ) : (
          query.data && (
            <small>
              {rows.length} of {query.data.length} transactions
            </small>
          )
        )}
        <Data query={query}>
          {() => (
            <>
              <Table
                empty={!rows.length}
                headers={["ID", "Reference", "Source", "Amount", "Status", ""]}
              >
                {rows.slice(current * 20, current * 20 + 20).map((t) => (
                  <Fragment key={t.id}>
                    <tr>
                      <td>{t.id}</td>
                      <td>{t.referenceId}</td>
                      <td>{t.source}</td>
                      <td>{amount(t.amount)}</td>
                      <td>
                        <Status value={t.status} />
                      </td>
                      <td>
                        {write && (
                          <div className="actions">
                            <button onClick={() => setEdit(t.id)}>Edit</button>
                            {admin && (
                              <Action
                                title="Delete"
                                notice="Transaction deleted"
                                kind="danger"
                                submit={async () => {
                                  if (
                                    confirm(
                                      "Delete transaction " +
                                        t.referenceId +
                                        "?",
                                    )
                                  )
                                    await request(
                                      "/transactions/" + t.id,
                                      "DELETE",
                                    );
                                  else return false;
                                }}
                              />
                            )}
                          </div>
                        )}
                      </td>
                    </tr>
                    {edit === t.id && (
                      <tr className="editor">
                        <td colSpan={6}>
                          <Editor entry={t} close={close} />
                        </td>
                      </tr>
                    )}
                  </Fragment>
                ))}
              </Table>
              <Pager page={current} pages={pages} set={setPage} />
            </>
          )}
        </Data>
      </section>
    </>
  );
}
export function Imports() {
  const query = useData<Upload[]>("/imports");
  const { write } = usePermissions();
  const [message, setMessage] = useState("");
  return (
    <>
      <h1>Imports</h1>
      {write && (
        <section>
          <h2>Upload transactions</h2>
          <p>
            Use a CSV or XLSX file with two columns in order,{" "}
            <code>referenceId</code> and <code>amount</code>.
          </p>
          <Action
            title="Upload"
            submit={async (form) => {
              setMessage("");
              const result = await request<{
                importedRecords: number;
                importId: number;
              }>("/files/upload", "POST", form);
              setMessage(
                "Import #" +
                  result.importId +
                  " added " +
                  result.importedRecords +
                  " records.",
              );
            }}
          >
            <Source />
            <input
              name="file"
              aria-label="File"
              required
              type="file"
              accept=".csv,.xlsx"
              onChange={() => setMessage("")}
            />
          </Action>
          {message && <p role="status">{message}</p>}
        </section>
      )}
      <section>
        <div className="line">
          <h2>Import history</h2>
          <Link to="/reconcile">Reconcile files →</Link>
        </div>
        <Data query={query}>
          {(rows) => (
            <Table
              headers={["ID", "File", "Source", "Imported", "Records", "Total"]}
              empty={!rows.length}
            >
              {rows.map((r) => (
                <tr key={r.id}>
                  <td>{r.id}</td>
                  <td>
                    <Link to={"/transactions?import=" + r.id}>
                      {r.fileName}
                    </Link>
                  </td>
                  <td>{r.source}</td>
                  <td>{date(r.importedAt)}</td>
                  <td>{r.importedRecords}</td>
                  <td>{amount(r.totalAmount)}</td>
                </tr>
              ))}
            </Table>
          )}
        </Data>
      </section>
    </>
  );
}
