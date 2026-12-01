import { test, expect } from "@playwright/test";

for (const mode of ["device", "account"] as const) {
  test(`${mode} flow builder rejects short saves and deletes saved flows without losing history`, async ({
    page,
  }, info) => {
    await page.goto("/");
    if (mode === "device")
      await page.getByRole("button", { name: "Use this device", exact: true }).click();
    else {
      await page.goto("/#register");
      await page.getByLabel("Your name").fill("Flow management QA");
      await page.getByLabel("Email address").fill(`flows-${Date.now()}@example.test`);
      await page
        .getByLabel("Password", { exact: true })
        .fill("Flow management test passphrase 2026");
      await page.getByLabel("Confirm password").fill("Flow management test passphrase 2026");
      await page
        .locator(".auth-form")
        .getByRole("button", { name: "Create account", exact: true })
        .click();
      await expect(page).toHaveURL(/#dashboard$/);
    }
    await page.getByRole("button", { name: "Flow Builder", exact: true }).click();
    await page.setViewportSize({ width: 375, height: 812 });
    const firstTitle = "Biology recall to delete";
    await page.getByLabel("Flow name", { exact: true }).fill(firstTitle);
    await page.getByLabel("Subject", { exact: true }).fill("Biology");
    await page.getByLabel("Minutes", { exact: true }).fill("4");
    await expect(page.getByRole("button", { name: "Save flow", exact: true })).toBeDisabled();
    await expect(
      page.getByText("A flow must total at least 5 minutes before you can save it.", {
        exact: true,
      })
    ).toBeVisible();
    await page.getByLabel("Minutes", { exact: true }).press("Enter");
    await expect(page.locator(".library-item").filter({ hasText: firstTitle })).toHaveCount(0);
    const headers = { Origin: new URL(page.url()).origin };
    const tooShort = {
      title: firstTitle,
      tag: "Biology",
      totalMinutes: 999,
      blocks: [{ title: "Practice", type: "focus", durationMinutes: 4 }],
    };
    if (mode === "account")
      expect((await page.request.post("/api/flows", { data: tooShort, headers })).status()).toBe(
        400
      );
    await page.getByLabel("Minutes", { exact: true }).fill("5");
    await page.getByRole("button", { name: "Save flow", exact: true }).click();
    await expect(page.getByText("Flow saved. It is ready in your study timer.")).toBeVisible();
    const workspace =
      mode === "account"
        ? await (await page.request.get("/api/workspace")).json()
        : await page.evaluate(
            () => JSON.parse(localStorage.getItem("methodica-device-workspace-v1")!).workspace
          );
    const first = workspace.flows.find((flow: { title: string }) => flow.title === firstTitle);
    expect(first.totalMinutes).toBe(5);
    if (mode === "account")
      expect(
        (await page.request.put(`/api/flows/${first.id}`, { data: tooShort, headers })).status()
      ).toBe(400);
    await page.getByLabel("Minutes", { exact: true }).fill("4");
    await expect(page.getByRole("button", { name: "Save flow", exact: true })).toBeDisabled();
    await page.getByLabel("Minutes", { exact: true }).fill("5");
    await page.getByRole("button", { name: "Save flow", exact: true }).click();
    await expect(page.getByText("Flow saved. It is ready in your study timer.")).toBeVisible();
    await page.getByRole("button", { name: "+ New flow", exact: true }).click();
    await page.getByLabel("Flow name", { exact: true }).fill("Keep this chemistry flow");
    await page.getByLabel("Subject", { exact: true }).fill("Chemistry");
    await page.getByRole("button", { name: "Save flow", exact: true }).click();
    await expect(page.getByText("Flow saved. It is ready in your study timer.")).toBeVisible();
    const session = {
      id: `history-${mode}`,
      flowId: first.id,
      flowTitle: first.title,
      flowTag: first.tag,
      subject: first.tag,
      startedAt: new Date(Date.now() - 360000).toISOString(),
      durationMinutes: 5,
      focusMinutes: 5,
      status: "completed",
      blocks: first.blocks,
      hasReflection: false,
    };
    if (mode === "account")
      expect((await page.request.post("/api/sessions", { data: session, headers })).status()).toBe(
        201
      );
    else
      await page.evaluate((record) => {
        const key = "methodica-device-workspace-v1";
        const seed = JSON.parse(localStorage.getItem(key)!);
        seed.workspace.sessions.unshift(record);
        localStorage.setItem(key, JSON.stringify(seed));
      }, session);
    await page.reload();
    await page.getByRole("button", { name: `Delete ${firstTitle}`, exact: true }).click();
    await page.getByRole("button", { name: "Cancel", exact: true }).click();
    await expect(page.locator(".library-item").filter({ hasText: firstTitle })).toHaveCount(1);
    await page.getByRole("button", { name: `Delete ${firstTitle}`, exact: true }).click();
    if (mode === "account") {
      await page.route(`**/api/flows/${first.id}`, (route) =>
        route.request().method() === "DELETE"
          ? route.fulfill({ status: 503, json: { message: "Temporary delete failure" } })
          : route.continue()
      );
      await page.getByRole("button", { name: "Delete", exact: true }).click();
      await expect(page.getByRole("alert")).toBeVisible();
      await expect(page.locator(".library-item").filter({ hasText: firstTitle })).toHaveCount(1);
      await page.unroute(`**/api/flows/${first.id}`);
    }
    await page.getByRole("button", { name: "Delete", exact: true }).click();
    await expect(page.locator(".library-item").filter({ hasText: firstTitle })).toHaveCount(0);
    await page.reload();
    await expect(page.locator(".library-item").filter({ hasText: firstTitle })).toHaveCount(0);
    await page.getByRole("button", { name: "Session History", exact: true }).click();
    await expect(page.getByRole("heading", { name: firstTitle, exact: true })).toBeVisible();
    await page.getByRole("button", { name: "Flow Builder", exact: true }).click();
    while (await page.locator(".library-item").count()) {
      const count = await page.locator(".library-item").count();
      await page
        .locator(".library-item")
        .first()
        .getByRole("button", { name: /^Delete / })
        .click();
      await page.getByRole("button", { name: "Delete", exact: true }).click();
      await expect(page.locator(".library-item")).toHaveCount(count - 1);
      await expect(
        page.getByText("Flow deleted. Your session history is preserved.")
      ).toBeVisible();
    }
    await page.reload();
    await expect(page.locator(".library-item")).toHaveCount(0);
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(
      true
    );
    await page.screenshot({
      path: info.outputPath(`${mode}-empty-flow-library.png`),
      fullPage: true,
    });
  });
}
