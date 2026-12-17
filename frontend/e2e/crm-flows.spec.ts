import {
  expect,
  test,
  type Page,
  type APIRequestContext,
} from "@playwright/test";

const apiBase = process.env.API_URL ?? "http://127.0.0.1:8080";
const password = "DemoPassw0rd!";

test("shows the tenant sign-in form", async ({ page }) => {
  await page.goto("/login");
  await expect(
    page.getByRole("heading", { name: "Sign in to Tenantly" }),
  ).toBeVisible();
  await expect(page.getByLabel("Workspace slug")).toBeVisible();
  await expect(page.getByLabel("Email address")).toBeVisible();
});

async function createWorkspace(request: APIRequestContext) {
  const suffix = `${Date.now()}-${Math.floor(Math.random() * 10000)}`;
  const tenantSlug = `e2e-${suffix}`;
  const email = `admin-${suffix}@example.test`;
  const response = await request.post(
    `${apiBase}/api/v1/auth/register-tenant`,
    {
      data: {
        tenantName: `E2E Workspace ${suffix}`,
        tenantSlug,
        adminFullName: "E2E Admin",
        adminEmail: email,
        password,
        planTier: "PRO",
      },
    },
  );
  expect(response.ok(), await response.text()).toBeTruthy();
  return { tenantSlug, email };
}

async function signIn(
  page: Page,
  credentials: { tenantSlug: string; email: string },
) {
  await page.goto("/login");
  await page.getByLabel("Workspace slug").fill(credentials.tenantSlug);
  await page.getByLabel("Email address").fill(credentials.email);
  await page.getByLabel("Password").fill(password);
  await page.getByRole("button", { name: "Sign in" }).click();
  await expect(page).toHaveURL(/\/$/);
}

test("tenant admin can sign in to the dashboard", async ({ page, request }) => {
  const credentials = await createWorkspace(request);
  await signIn(page, credentials);
  await expect(
    page.getByRole("heading", { name: "Good morning" }),
  ).toBeVisible();
  await expect(
    page.getByText(
      `${credentials.tenantSlug[0].toUpperCase()}${credentials.tenantSlug.slice(1)}`,
    ),
  ).toBeVisible();
});

test("sales team can create and convert a lead", async ({ page, request }) => {
  const credentials = await createWorkspace(request);
  await signIn(page, credentials);
  await page.getByRole("link", { name: "Leads" }).click();
  await page.getByRole("button", { name: "Add lead" }).click();
  await page.getByLabel("First name").fill("Jordan");
  await page.getByLabel("Last name").fill("Miller");
  await page.getByLabel("Company").fill("Northstar Labs");
  await page.getByLabel("Email").fill("jordan@northstar.example");
  await page.getByRole("button", { name: "Create lead" }).click();
  await expect(
    page.getByRole("heading", { name: "Jordan Miller" }),
  ).toBeVisible();
  await page.getByRole("button", { name: "Convert lead" }).click();
  await expect(
    page.getByRole("heading", { name: "Northstar Labs opportunity" }),
  ).toBeVisible();
});

test("team can move an opportunity to another pipeline stage", async ({
  page,
  request,
}) => {
  const credentials = await createWorkspace(request);
  const login = await request.post(`${apiBase}/api/v1/auth/login`, {
    data: {
      tenantSlug: credentials.tenantSlug,
      email: credentials.email,
      password,
    },
  });
  const auth = await login.json();
  const headers = { Authorization: `Bearer ${auth.accessToken}` };
  const account = await request.post(`${apiBase}/api/v1/accounts`, {
    headers,
    data: { name: "Stage Test Account" },
  });
  expect(account.ok(), await account.text()).toBeTruthy();
  const accountData = await account.json();
  const opportunity = await request.post(`${apiBase}/api/v1/opportunities`, {
    headers,
    data: {
      accountId: accountData.id,
      name: "Stage Test Deal",
      stage: "PROSPECTING",
      amount: 12000,
    },
  });
  expect(opportunity.ok(), await opportunity.text()).toBeTruthy();
  await signIn(page, credentials);
  await page.getByRole("link", { name: "Opportunities" }).click();
  await page
    .getByLabel("Move Stage Test Deal to stage")
    .selectOption("PROPOSAL");
  await expect(
    page.getByRole("link", { name: "Stage Test Deal" }),
  ).toBeVisible();
});
