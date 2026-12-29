import { useQuery, QueryClient } from "@tanstack/react-query";
import { createContext, useContext } from "react";

export type Session = {
  username: string;
  role: "ADMIN" | "MANAGER" | "ANALYST";
  token: string;
};
export type Entry = {
  id: number;
  referenceId: string;
  source: string;
  amount: string;
  status: string;
};
export type Upload = {
  id: number;
  fileName: string;
  source: string;
  importedAt: string;
  importedRecords: number;
  totalAmount: string;
};
export type Run = {
  runId: number;
  executedAt: string;
  bankImportId: number;
  gatewayImportId: number;
  totalReferences: number;
  matched: number;
  amountMismatch: number;
  missingInBank: number;
  missingInGateway: number;
  totalBankAmount: string;
  totalGatewayAmount: string;
  netDifference: string;
  matchRate: number;
};
export type Result = {
  id: number;
  referenceId: string;
  bankAmount: string | null;
  gatewayAmount: string | null;
  difference: string;
  status: string;
};
export type Dispute = Omit<Result, "status"> & {
  disputeStatus: string;
  reason: string;
  raisedBy: string;
  resolvedBy: string;
  resolutionRemarks: string;
  reconciliationRunId: number;
  createdAt: string;
};
export type Audit = {
  id: number;
  occurredAt: string;
  username: string;
  actor: string;
  action: string;
  resourceId: number;
  status: string;
  failureType: string;
};
export type Dashboard = {
  totalImports: number;
  totalReconciliationRuns: number;
  transactions: {
    totalTransactions: number;
    bankTransactions: number;
    gatewayTransactions: number;
    totalBankAmount: string;
    totalGatewayAmount: string;
    netDifference: string;
  };
  reconciliation: Omit<Run, "bankImportId" | "gatewayImportId"> | null;
  financial: {
    grossDiscrepancyAmount: string;
    resolvedDiscrepancyAmount: string;
    outstandingDiscrepancyAmount: string;
  } | null;
  disputes: {
    openDisputes: number;
    inProgressDisputes: number;
    resolvedDisputes: number;
    rejectedDisputes: number;
    totalDisputes: number;
    resolutionRate: number;
  };
};
export type Page<T> = {
  content: T[];
  totalPages: number;
  totalElements: number;
};

export const cache = new QueryClient({
  defaultOptions: { queries: { retry: false, refetchOnWindowFocus: false } },
});
export const Role = createContext<Session["role"]>("MANAGER");
export function usePermissions() {
  const role = useContext(Role);
  return {
    write: role !== "MANAGER",
    review: role !== "ANALYST",
    admin: role === "ADMIN",
  };
}
export async function request<T>(
  path: string,
  method = "GET",
  body?: unknown,
  signal?: AbortSignal,
): Promise<T> {
  const token = sessionStorage.getItem("token");
  const headers = new Headers();
  if (token && path !== "/auth/login")
    headers.set("Authorization", "Bearer " + token);
  const form = body instanceof FormData;
  if (body && !form) headers.set("Content-Type", "application/json");
  const response = await fetch("/api" + path, {
    method,
    headers,
    body: form ? body : JSON.stringify(body),
    signal,
  });
  if (
    response.status === 401 &&
    token &&
    token === sessionStorage.getItem("token")
  )
    window.dispatchEvent(new Event("expired"));
  const raw = await response.text();
  // Keep monetary decimals as text, including amounts beyond JS safe integer precision.
  const data =
    raw && response.headers.get("content-type")?.includes("json")
      ? JSON.parse(raw, (key, value, context?: { source: string }) =>
          typeof value === "number" && /amount$|difference$/i.test(key)
            ? (context?.source ?? String(value))
            : value,
        )
      : null;
  if (!response.ok)
    throw new Error(
      data?.errors && Object.keys(data.errors).length
        ? Object.values(data.errors).join(" ")
        : data?.message ||
          "Request failed (" + response.status + "). Check the API connection.",
    );
  if (!data && response.status !== 204)
    throw new Error("Unexpected response from the server.");
  return data;
}
export function useData<T>(path: string) {
  return useQuery({
    queryKey: [path],
    queryFn: ({ signal }) => request<T>(path, "GET", undefined, signal),
  });
}
export function amount(value: string | null) {
  if (value == null) return "—";
  const [whole, part = ""] = value.split(".");
  return (
    whole.replace(/\B(?=(\d{3})+(?!\d))/g, ",") + "." + part.padEnd(2, "0")
  );
}
export const date = (value: string) =>
  new Date(value).toLocaleString(undefined, {
    dateStyle: "medium",
    timeStyle: "short",
  });
export const label = (text: string) =>
  text
    .replaceAll("_", " ")
    .toLowerCase()
    .replace(/^./, (c) => c.toUpperCase());
