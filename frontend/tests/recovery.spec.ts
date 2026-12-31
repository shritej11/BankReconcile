import { test, expect } from "@playwright/test";
import { createServer } from "node:net";
import { randomUUID } from "node:crypto";
import { once } from "node:events";

// Local-only capture server for the opt-in integration test. Never forwards mail.
test("verify an address, renew access, revoke another device and reset once", async ({
  page,
  browser,
  request,
}) => {
  test.skip(
    process.env.LIVE_TEST !== "1" ||
      !process.env.API_TARGET ||
      !process.env.LIVE_SMTP_PORT,
    "Requires isolated API configured for the local test inbox",
  );
  test.setTimeout(60000);
  page.setDefaultTimeout(9000);
  const inbox: string[] = [];
  const smtp = createServer((socket) => {
    socket.setEncoding("utf8");
    socket.write("220 localhost ready\r\n");
    let pending = "",
      data = false,
      body = "";
    socket.on("data", (chunk) => {
      pending += chunk;
      let end;
      while ((end = pending.indexOf("\r\n")) !== -1) {
        const line = pending.slice(0, end);
        pending = pending.slice(end + 2);
        if (data) {
          if (line !== ".") {
            body += line + "\n";
            continue;
          }
          inbox.push(body);
          data = false;
          body = "";
        } else if (line === "DATA") {
          data = true;
          socket.write("354 mail data\r\n");
          continue;
        } else if (line === "QUIT") {
          socket.end("221 bye\r\n");
          return;
        }
        socket.write("250 OK\r\n");
      }
    });
  });
  smtp.listen(Number(process.env.LIVE_SMTP_PORT), "127.0.0.1");
  await once(smtp, "listening");
  const username = "recovery" + Date.now(),
    password = randomUUID(),
    changed = randomUUID();
  const other = await browser.newPage();
  try {
    const response = await request.post("/api/auth/register", {
      data: { username, password },
    });
    expect(response.ok()).toBeTruthy();
    for (const tab of [other, page]) {
      await tab.goto("/");
      await tab.getByLabel("Username").fill(username);
      await tab.getByLabel("Password", { exact: true }).fill(password);
      await tab.getByRole("button", { name: "Sign in" }).click();
      await expect(tab.getByText("Workspace totals")).toBeVisible();
    }
    // Simulate an expired access token without changing the real refresh cookie.
    await page.evaluate(() => sessionStorage.setItem("token", "expired"));
    const renewed = page.waitForResponse("**/auth/refresh");
    await page.getByRole("navigation").getByText("My account").click();
    expect((await renewed).status()).toBe(200);
    await page.getByText("Sign out device").click();
    await expect(page.getByText("Session revoked")).toBeVisible();
    await other.reload();
    await expect(other.getByText(/session expired/)).toBeVisible();
    await page.getByLabel("Recovery address").fill(username + "@example.test");
    await page.getByLabel("Confirm account password").fill(password);
    await page.getByText("Send verification link").click();
    await expect.poll(() => inbox.length).toBe(1);
    const link = (i: number) =>
      inbox[i].match(
        /http:\/\/127\.0\.0\.1:5194\/#(?:reset|verify)=[a-zA-Z0-9_-]+/,
      )![0];
    await page.goto(link(0));
    await page.getByRole("button", { name: "Verify recovery email" }).click();
    await expect(
      page.getByText("Your recovery email is verified."),
    ).toBeVisible();
    await other.getByText("Forgot password?").click();
    await other.getByLabel("Username").fill(username);
    await other.getByText("Send reset link").click();
    await expect.poll(() => inbox.length).toBe(2);
    const reset = link(1);
    await page.goto(reset);
    await page.getByLabel("New password", { exact: true }).fill(changed);
    await page.getByLabel("Confirm new password").fill(changed);
    await page.getByRole("button", { name: "Reset password" }).click();
    await expect(page.getByText(/Password changed/)).toBeVisible();
    const replay = await request.post("/api/auth/reset", {
      data: { token: reset.split("=")[1], newPassword: randomUUID() },
    });
    expect(replay.status()).toBe(400);
    expect(
      (
        await request.post("/api/auth/login", {
          data: { username, password: changed },
        })
      ).ok(),
    ).toBeTruthy();
  } finally {
    smtp.close();
    await other.close();
  }
});
