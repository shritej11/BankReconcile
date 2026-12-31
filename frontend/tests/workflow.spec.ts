import { test, expect, type Page } from "@playwright/test";
import { randomUUID } from "node:crypto";

async function login(page: Page, username: string, password: string) {
  await page.goto("/");
  await page.getByLabel("Username").fill(username);
  await page.getByLabel("Password").fill(password);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page.getByRole("heading", { name: "Overview" })).toBeVisible();
}
test("manager can review a dispute but cannot edit transactions", async ({
  page,
}) => {
  await page.route("**/api/**", (route) => {
    const path = new URL(route.request().url()).pathname;
    if (path.endsWith("/login"))
      return route.fulfill({
        json: { username: "reviewer", role: "MANAGER", token: "demo" },
      });
    if (route.request().headers().authorization !== "Bearer demo")
      return route.fulfill({ status: 401 });
    if (path === "/api/disputes")
      return route.fulfill({
        json: {
          content: [
            {
              id: 5,
              referenceId: "ABC",
              disputeStatus: "IN_PROGRESS",
              difference: 5,
              createdAt: new Date(),
            },
          ],
          totalPages: 1,
        },
      });
    if (path.endsWith("/resolve")) return route.fulfill({ json: {} });
    if (path.endsWith("/transactions"))
      return route.fulfill({
        json: {
          content: [],
          totalPages: 0,
          totalElements: 0,
          unfilteredCount: 0,
        },
      });
    return route.fulfill({ json: { transactions: {}, disputes: {} } });
  });
  await login(page, "reviewer", "test");
  await page.getByRole("link", { name: "Transactions", exact: true }).click();
  await expect(page.getByText("No records found.")).toBeVisible();
  await expect(page.getByText("Add transaction")).toHaveCount(0);
  await expect(page.getByText("Audit log")).toBeVisible();
  await page.getByRole("link", { name: "Disputes", exact: true }).click();
  await page.getByLabel("Decision").selectOption("RESOLVED");
  await page.getByLabel("Remarks").fill("Verified");
  const sent = page.waitForRequest("**/disputes/5/resolve");
  await page.getByText("Submit decision").click();
  expect((await sent).postDataJSON()).toEqual({
    status: "RESOLVED",
    resolutionRemarks: "Verified",
  });
  await page.getByText("Sign out").click();
  await expect(page.getByLabel("Password")).toBeVisible();
});

test("expired sessions return to login on mobile", async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 });
  await page.route("**/api/auth/login", (route) =>
    route.fulfill({
      json: { username: "analyst", role: "ANALYST", token: "demo" },
    }),
  );
  await page.route("**/api/analytics/dashboard", (route) =>
    route.fulfill({ status: 401 }),
  );
  await page.goto("/");
  await page.getByLabel("Username").fill("analyst");
  await page.getByLabel("Password").fill("test");
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page.getByText(/session expired/)).toBeVisible();
});

test("live analyst imports, reconciles and investigates", async ({
  page,
  request,
}) => {
  test.skip(
    process.env.LIVE_TEST !== "1" || !process.env.API_TARGET,
    "Requires an isolated API",
  );
  test.setTimeout(60000);
  const username = "analyst" + Date.now();
  const password = randomUUID();
  const response = await request.post("/api/auth/register", {
    data: { username, password },
  });
  expect(response.ok()).toBeTruthy();
  await login(page, username, password);
  await expect(page.getByText("Workspace totals")).toBeVisible();
  await expect(page.getByText("Audit log")).toHaveCount(0);
  const nav = (name: string) =>
    page.getByRole("navigation").getByText(name).click();
  await nav("Imports");
  for (const source of ["BANK", "GATEWAY"]) {
    await page.getByLabel("Source").selectOption(source);
    await page.getByLabel("File", { exact: true }).setInputFiles({
      name: source + username + ".csv",
      mimeType: "text/csv",
      buffer: Buffer.from(
        "referenceId,amount\n" +
          username +
          "," +
          (source === "BANK" ? "50.00" : "37.50") +
          "\n",
      ),
    });
    await page.getByRole("button", { name: "Upload", exact: true }).click();
    await expect(
      page.getByText(source + username + ".csv", { exact: true }),
    ).toBeVisible();
  }
  await nav("Reconcile");
  for (const source of ["BANK", "GATEWAY"]) {
    const select = page.getByLabel(source, { exact: true });
    const value = await select
      .locator("option")
      .filter({ hasText: username })
      .getAttribute("value");
    await select.selectOption(value!);
  }
  await page.getByText("Run reconciliation").click();
  await expect(page.getByText("Reconciliation completed")).toBeVisible();
  await expect(page.getByText("12.50").first()).toBeVisible();
  await page.getByText("Raise dispute").click();
  await page.getByLabel("Reason").fill("Amount mismatch");
  await page.getByText("Submit dispute").click();
  await expect(page.getByText("Dispute opened")).toBeVisible();
  const card = page.locator("article").filter({ hasText: username });
  await card.getByText("Investigate").click();
  await expect(card.getByText("In progress")).toBeVisible();
  await nav("Reports");
  await expect(page.getByText("Outstanding amount")).toBeVisible();
  const tabs = page.getByRole("group", { name: "Report type" });
  await expect(tabs.getByText("Audit history")).toHaveCount(0);
  await tabs.getByText("Reconciliation").click();
  await page
    .getByLabel("Status", { exact: true })
    .selectOption("AMOUNT_MISMATCH");
  await page.getByRole("button", { name: "Apply filters" }).click();
  await expect(
    page.getByRole("cell", { name: username, exact: true }),
  ).toBeVisible();
  for (const [button, suffix] of [
    ["CSV", ".csv"],
    ["Excel", ".xlsx"],
    ["PDF", ".pdf"],
  ]) {
    const saving = page.waitForEvent("download", { timeout: 10000 });
    await page.getByRole("button", { name: button, exact: true }).click();
    const file = await saving;
    expect(file.suggestedFilename()).toContain("bankreconcile-reconciliation-");
    expect(file.suggestedFilename().endsWith(suffix)).toBe(true);
    expect(await file.failure()).toBeNull();
  }
  await nav("Transactions");
  await page.getByText("Add transaction").click();
  await page.getByLabel("Reference", { exact: true }).fill("extra" + username);
  await page.getByLabel("Amount", { exact: true }).fill("14.35");
  await page.getByText("Save", { exact: true }).click();
  await expect(page.getByText("extra" + username)).toBeVisible();
});

test("admin reviews audit history and confirms a deletion", async ({
  page,
}) => {
  let deleted = false;
  await page.route("**/api/**", (route) => {
    const path = new URL(route.request().url()).pathname;
    if (path.endsWith("/login"))
      return route.fulfill({
        json: { role: "ADMIN", username: "admin", token: "demo" },
      });
    if (path.endsWith("/audit-logs"))
      return route.fulfill({
        json: {
          totalPages: 1,
          content: [
            {
              id: 4,
              occurredAt: new Date(),
              username: "admin",
              action: "DELETE_TRANSACTION",
              resourceId: 41,
              status: "SUCCESS",
            },
          ],
        },
      });
    if (
      path.endsWith("/transactions/41") &&
      route.request().method() === "DELETE"
    ) {
      deleted = true;
      return route.fulfill({ status: 204 });
    }
    if (path.endsWith("/transactions"))
      return route.fulfill({
        json: {
          totalPages: 1,
          totalElements: deleted ? 0 : 1,
          unfilteredCount: deleted ? 0 : 1,
          content: deleted
            ? []
            : [
                {
                  id: 41,
                  referenceId: "R41",
                  amount: 11,
                  source: "BANK",
                  status: "PENDING",
                },
              ],
        },
      });
    return route.fulfill({ json: { transactions: {}, disputes: {} } });
  });
  await login(page, "admin", "test");
  await page.getByRole("navigation").getByText("Transactions").click();
  page.once("dialog", (dialog) => dialog.accept());
  await page.getByText("Delete", { exact: true }).click();
  await expect(page.getByText("No records found.")).toBeVisible();
  await page.getByText("Audit log").click();
  await expect(page.getByText("DELETE TRANSACTION")).toBeVisible();
});

test("new analysts can register and then sign in", async ({ page }) => {
  await page.route("**/api/auth/register", (route) =>
    route.fulfill({
      status: 201,
      json: { username: "newanalyst", role: "ANALYST" },
    }),
  );
  await page.route("**/api/auth/login", (route) =>
    route.fulfill({
      json: { username: "newanalyst", role: "ANALYST", token: "demo" },
    }),
  );
  await page.route("**/api/analytics/dashboard", (route) =>
    route.fulfill({ json: { transactions: {}, disputes: {} } }),
  );
  await page.goto("/");
  const create = page.getByRole("button", { name: "Create account" });
  await create.click();
  await page.getByLabel("Username").fill("newanalyst");
  await page.getByLabel("Password").fill("test-only-password");
  await create.click();
  await expect(page.getByText(/Account created/)).toBeVisible();
  await expect(page.getByLabel("Username")).toHaveValue("newanalyst");
  await expect(page.getByLabel("Password")).toHaveValue("");
  await page.getByLabel("Password").fill("test-only-password");
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page.getByText("Workspace totals")).toBeVisible();
});

test("live admin manages access and a manager changes password", async ({
  page,
}) => {
  test.skip(
    process.env.LIVE_TEST !== "1" ||
      !process.env.API_TARGET ||
      !process.env.LIVE_ADMIN_USER ||
      !process.env.LIVE_ADMIN_PASSWORD,
    "Isolated admin account required",
  );
  test.setTimeout(60000);
  const username = "team" + Date.now();
  page.setDefaultTimeout(8000);
  const password = randomUUID();
  await login(
    page,
    process.env.LIVE_ADMIN_USER!,
    process.env.LIVE_ADMIN_PASSWORD!,
  );
  await page.getByRole("navigation").getByText("User management").click();
  await page.getByRole("button", { name: "Add user" }).click();
  await page.getByLabel("Username", { exact: true }).fill(username);
  await page.getByLabel("New password").fill(password);
  await page.getByRole("button", { name: "Create user" }).click();
  await page.getByLabel("Search users").fill(username);
  const row = page.getByRole("row").filter({ hasText: username });
  await expect(row).toContainText("Analyst");
  await row.getByRole("button", { name: "Manage" }).click();
  await page.getByLabel("Role", { exact: true }).selectOption("MANAGER");
  await page.getByLabel("Status", { exact: true }).selectOption("inactive");
  page.once("dialog", (d) => d.accept());
  await page.getByText("Save changes").click();
  await expect(row).toContainText("Inactive");
  await expect(row).toContainText("Manager");
  await row.getByRole("button", { name: "Manage" }).click();
  await page.getByLabel("Status", { exact: true }).selectOption("active");
  await page.getByText("Save changes").click();
  await expect(row.getByText("Active", { exact: true })).toBeVisible();
  await page.getByText("Sign out").click();
  await login(page, username, password);
  await expect(page.getByText("User management")).toHaveCount(0);
  await page.getByText("My account").click();
  const changed = randomUUID();
  await page.getByLabel("Current password").fill(password);
  await page.getByLabel("New password", { exact: true }).fill(changed);
  await page.getByLabel("Confirm new password").fill(changed);
  await page.getByRole("button", { name: "Change password" }).click();
  await expect(page.getByText(/Password changed/)).toBeVisible();
  await login(page, username, changed);
  await page.getByText("Audit log").click();
  await expect(page.getByText("CHANGE PASSWORD").first()).toBeVisible();
  await page.getByRole("navigation").getByText("Reports").click();
  await page.getByRole("button", { name: "Audit history" }).click();
  await expect(
    page.getByRole("cell", { name: "CHANGE_PASSWORD", exact: true }).first(),
  ).toBeVisible();
});

test("dashboard opens filtered results and amount filters preserve cents", async ({
  page,
}, testInfo) => {
  page.setDefaultTimeout(7000);
  const run = {
    runId: 7,
    executedAt: "2026-12-29T10:00:00Z",
    bankImportId: 12,
    gatewayImportId: 13,
    totalBankAmount: 35200,
    totalGatewayAmount: 35000,
    netDifference: 200,
    totalReferences: 20,
    matched: 16,
    amountMismatch: 2,
    missingInBank: 1,
    missingInGateway: 1,
    matchRate: 80,
  };
  const results = [
    {
      id: 1,
      referenceId: "PAY-8271",
      bankAmount: 1200,
      gatewayAmount: 1100,
      difference: 100,
      status: "AMOUNT_MISMATCH",
    },
    {
      id: 2,
      referenceId: "PAY-8272",
      bankAmount: 560,
      gatewayAmount: 460,
      difference: 100,
      status: "AMOUNT_MISMATCH",
    },
  ];
  const entries = [
    {
      id: 1,
      referenceId: "TX-1",
      amount: 11.04,
      source: "BANK",
      status: "MATCHED",
    },
    {
      id: 2,
      referenceId: "TX-2",
      amount: 11.05,
      source: "BANK",
      status: "MATCHED",
    },
    {
      id: 3,
      referenceId: "TX-3",
      amount: 11.05,
      source: "GATEWAY",
      status: "PENDING",
    },
  ];
  await page.route("**/api/**", (route) => {
    const url = new URL(route.request().url());
    if (url.pathname.endsWith("/login"))
      return route.fulfill({
        json: { username: "analyst", role: "ANALYST", token: "test" },
      });
    if (url.pathname.endsWith("/dashboard"))
      return route.fulfill({
        json: {
          reconciliation: run,
          transactions: {},
          disputes: {},
          financial: {
            grossDiscrepancyAmount: 200,
            resolvedDiscrepancyAmount: 0,
            outstandingDiscrepancyAmount: 200,
          },
        },
      });
    if (url.pathname.endsWith("/results"))
      return route.fulfill({
        json: {
          content:
            url.searchParams.get("status") === "AMOUNT_MISMATCH" ? results : [],
          totalPages: 1,
        },
      });
    if (url.pathname.endsWith("/transactions")) {
      const q = url.searchParams;
      const rows = entries.filter(
        (t) =>
          (!q.get("status") || q.get("status") === t.status) &&
          t.amount >= Number(q.get("minimum")),
      );
      if (q.get("sort") === "high") rows.sort((a, b) => b.amount - a.amount);
      return route.fulfill({
        json: {
          content: rows,
          totalPages: 1,
          totalElements: rows.length,
          unfilteredCount: entries.length,
        },
      });
    }
    if (url.pathname.endsWith("/history/7"))
      return route.fulfill({ json: run });
    return route.fulfill({ status: 404 });
  });
  await login(page, "analyst", "test");
  const mismatch = page.getByRole("link", { name: /Amount mismatch/ });
  await mismatch.hover();
  await expect(page.locator(".ring")).toContainText("10%");
  await mismatch.click();
  await expect(page.getByText("PAY-8271")).toBeVisible();
  await page.screenshot({ path: testInfo.outputPath("reconcile.png") });
  await page.setViewportSize({ width: 390, height: 844 });
  expect(
    await page.locator("body").evaluate((e) => e.scrollWidth),
  ).toBeLessThanOrEqual(390);
  await page.getByRole("button", { name: /Matched 16/ }).click();
  await expect(page.getByText("No records found.")).toBeVisible();
  await page.getByRole("navigation").getByText("Transactions").click();
  await page.getByLabel("Filter status").selectOption("MATCHED");
  await page.getByLabel("Minimum amount").fill("11.05");
  await expect(page.getByText("TX-2")).toBeVisible();
  await expect(page.getByText("1 of 3 transactions")).toBeVisible();
  await page.getByLabel("Maximum amount").fill("11.04");
  await expect(page.getByRole("alert")).toContainText(
    "Minimum exceeds maximum",
  );
  await page.getByText("Clear filters").click();
  await page.getByLabel("Sort transactions").selectOption("high");
  await expect(page.locator("tbody tr").first()).toContainText("TX-2");
  await expect(page.getByText("3 of 3 transactions")).toBeVisible();
});
