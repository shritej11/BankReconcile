import { useEffect, useState, type ReactNode } from "react";
import {
  useIsFetching,
  useMutation,
  type UseQueryResult,
} from "@tanstack/react-query";
import { CheckCircle2, X } from "lucide-react";
import { cache, label } from "./api";

export function Feedback() {
  const [notice, setNotice] = useState("");
  const fetching = useIsFetching();
  useEffect(() => {
    let timer: number;
    function display(event: Event) {
      window.clearTimeout(timer);
      setNotice((event as CustomEvent<string>).detail);
      timer = window.setTimeout(() => setNotice(""), 4500);
    }
    window.addEventListener("notice", display);
    return () => {
      window.clearTimeout(timer);
      window.removeEventListener("notice", display);
    };
  }, []);
  return (
    <>
      {fetching > 0 && <div className="loading-bar" />}
      {notice && (
        <div className="toast" role="status">
          <CheckCircle2 size={18} />
          {notice}
          <button aria-label="Dismiss" onClick={() => setNotice("")}>
            <X size={16} />
          </button>
        </div>
      )}
    </>
  );
}

export function Data<T>({
  query,
  children,
}: {
  query: UseQueryResult<T>;
  children: (data: T) => ReactNode;
}) {
  if (query.isError)
    return (
      <p role="alert">
        {query.error.message}{" "}
        <button onClick={() => query.refetch()}>Retry</button>
      </p>
    );
  if (query.isPending) return <p role="status">Loading…</p>;
  return children(query.data);
}
export function Action({
  submit,
  after,
  children,
  title,
  notice,
  kind = "primary",
}: {
  submit: (form: FormData) => Promise<unknown>;
  after?: () => void;
  children?: ReactNode;
  title: string;
  notice?: string;
  kind?: string;
}) {
  const mutation = useMutation({
    gcTime: 0,
    mutationFn: submit,
    onSuccess: (result) => {
      if (result === false) return;
      if (notice)
        window.dispatchEvent(new CustomEvent("notice", { detail: notice }));
      cache.invalidateQueries();
      after?.();
    },
  });
  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        if (!mutation.isPending) mutation.mutate(new FormData(e.currentTarget));
      }}
    >
      {children}
      <button className={kind} disabled={mutation.isPending}>
        {mutation.isPending ? "Working…" : title}
      </button>
      {mutation.error && <span role="alert">{mutation.error.message}</span>}
    </form>
  );
}
export function Status({ value }: { value: string }) {
  return <span className={"badge " + value}>{label(value)}</span>;
}
export function Pager({
  page,
  pages,
  set,
}: {
  page: number;
  pages: number;
  set: (n: number) => void;
}) {
  if (pages <= 1 && !page) return null;
  return (
    <div className="pager">
      <button disabled={!page} onClick={() => set(page - 1)}>
        Previous
      </button>{" "}
      Page {page + 1} of {pages}{" "}
      <button disabled={page + 1 >= pages} onClick={() => set(page + 1)}>
        Next
      </button>
    </div>
  );
}
export function Table({
  headers,
  children,
  empty,
}: {
  headers: string[];
  children: ReactNode;
  empty: boolean;
}) {
  return (
    <div className="scroll">
      <table>
        <thead>
          <tr>
            {headers.map((h) => (
              <th key={h}>{h}</th>
            ))}
          </tr>
        </thead>
        <tbody>
          {empty ? (
            <tr>
              <td colSpan={headers.length}>No records found.</td>
            </tr>
          ) : (
            children
          )}
        </tbody>
      </table>
    </div>
  );
}
export function useFilter() {
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState("");
  return {
    page,
    setPage,
    status,
    params: "?page=" + page + (status ? "&status=" + status : ""),
    filter: (choices: string[]) => (
      <select
        aria-label="Status"
        value={status}
        onChange={(e) => {
          setStatus(e.target.value);
          setPage(0);
        }}
      >
        <option value="">All statuses</option>
        {choices.map((c) => (
          <option key={c} value={c}>
            {label(c)}
          </option>
        ))}
      </select>
    ),
  };
}
export function Metrics({ items }: { items: [string, ReactNode][] }) {
  return (
    <div className="metrics">
      {items.map(([key, value]) => (
        <div key={key}>
          <small>{key}</small>
          <strong>{value}</strong>
        </div>
      ))}
    </div>
  );
}
