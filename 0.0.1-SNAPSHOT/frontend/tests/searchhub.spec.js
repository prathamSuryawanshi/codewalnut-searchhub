import { expect, test } from "@playwright/test";

const alphaProducts = [
  { id: "FIX-001", name: "Alpha Drill", category: "TOOLS", priceCents: 10000 },
  { id: "FIX-002", name: "Alpha Drill", category: "TOOLS", priceCents: 12000 },
];

async function mockLogin(page, role = "VIEWER", status = 200) {
  await page.route("**/api/auth/login", async (route) => {
    if (status !== 200) {
      await route.fulfill({ status, json: { message: "Invalid username or password" } });
      return;
    }
    await route.fulfill({ status, json: { accessToken: "test-token", role } });
  });
}

async function signIn(page, username = "viewer") {
  await page.getByLabel("Username").fill(username);
  await page.getByLabel("Password").fill("demo-password");
  await page.getByRole("button", { name: "Sign in" }).click();
}

test("viewer can search and page through server results", async ({ page }) => {
  await mockLogin(page);
  const searchRequests = [];
  await page.route("**/api/products/search?**", async (route) => {
    const url = new URL(route.request().url());
    searchRequests.push({ q: url.searchParams.get("q"), category: url.searchParams.get("category"), page: Number(url.searchParams.get("page")) });
    const pageNumber = Number(url.searchParams.get("page"));
    await route.fulfill({
      status: 200,
      json: {
        items: pageNumber === 0 ? alphaProducts : [{ ...alphaProducts[1], id: "FIX-003", name: "Alpha Driver", priceCents: 8500 }],
        page: pageNumber,
        size: 2,
        total: 3,
        totalPages: 2,
      },
    });
  });
  await page.goto("/");
  await signIn(page);
  await expect(page.getByText("3 matching products")).toBeVisible();
  await page.getByLabel("Product name starts with").fill("alpha");
  await page.getByLabel("Category").selectOption("TOOLS");
  await expect(page.getByText("Alpha Drill").first()).toBeVisible();
  await expect(page.getByText("$100.00")).toBeVisible();
  await page.getByRole("button", { name: "Next" }).click();
  await expect(page.getByText("Alpha Driver")).toBeVisible();
  await expect(page.getByText("$85.00")).toBeVisible();
  expect(searchRequests.some((request) => request.q === "alpha" && request.category === "TOOLS" && request.page === 0)).toBeTruthy();
  expect(searchRequests.at(-1).page).toBe(1);
});

test("invalid credentials are shown without entering the catalog", async ({ page }) => {
  await mockLogin(page, "VIEWER", 401);
  await page.goto("/");
  await signIn(page);
  await expect(page.getByRole("alert")).toHaveText("Invalid username or password.");
  await expect(page.getByRole("heading", { name: "Sign in to SearchHub" })).toBeVisible();
});

test("admin can hide products while viewer has no visibility control", async ({ page }) => {
  let loginRole = "ADMIN";
  await page.route("**/api/auth/login", async (route) => {
    await route.fulfill({ status: 200, json: { accessToken: "test-token", role: loginRole } });
  });
  await page.route("**/api/products/search?**", async (route) => {
    await route.fulfill({ status: 200, json: { items: alphaProducts.slice(0, 1), page: 0, size: 20, total: 1, totalPages: 1 } });
  });
  let hidden = false;
  await page.route("**/api/products/FIX-001/visibility", async (route) => {
    hidden = route.request().method() === "PATCH";
    await route.fulfill({ status: 204 });
  });
  await page.goto("/");
  await signIn(page, "admin");
  await page.getByRole("button", { name: "Hide" }).click();
  await expect.poll(() => hidden).toBeTruthy();
  await page.getByRole("button", { name: "Sign out" }).click();
  loginRole = "VIEWER";
  await signIn(page);
  await expect(page.getByText("Alpha Drill")).toBeVisible();
  await expect(page.getByRole("button", { name: "Hide" })).toHaveCount(0);
});

test("rapid typing keeps only the newest response", async ({ page }) => {
  await mockLogin(page);
  await page.route("**/api/products/search?**", async (route) => {
    const url = new URL(route.request().url());
    const term = url.searchParams.get("q");
    await new Promise((resolve) => setTimeout(resolve, term === "a" ? 600 : 20));
    await route.fulfill({
      status: 200,
      json: { items: [{ id: term, name: term === "a" ? "Old result" : "Latest result", category: "TOOLS", priceCents: 100 }], page: 0, size: 20, total: 1, totalPages: 1 },
    });
  });
  await page.goto("/");
  await signIn(page);
  await page.getByLabel("Product name starts with").fill("a");
  await page.waitForTimeout(350);
  await page.getByLabel("Product name starts with").fill("alpha");
  await expect(page.getByText("Latest result")).toBeVisible();
  await expect(page.getByText("Old result")).toHaveCount(0);
});

test("empty results are clear and a 401 search clears the session", async ({ page }) => {
  await mockLogin(page);
  await page.route("**/api/products/search?**", async (route) => {
    const query = new URL(route.request().url()).searchParams.get("q");
    if (query === "broken") {
      await route.fulfill({ status: 403, json: { message: "Forbidden" } });
    } else if (query === "expired") {
      await route.fulfill({ status: 401, json: { message: "Unauthorized" } });
    } else {
      await route.fulfill({ status: 200, json: { items: [], page: 0, size: 20, total: 0, totalPages: 0 } });
    }
  });
  await page.goto("/");
  await signIn(page);
  await expect(page.getByText("No products found")).toBeVisible();
  await page.getByLabel("Product name starts with").fill("broken");
  await expect(page.getByRole("alert")).toHaveText("You are not allowed to search the catalog.");
  await page.getByLabel("Product name starts with").fill("expired");
  await expect(page.getByRole("heading", { name: "Sign in to SearchHub" })).toBeVisible();
  await expect(page.getByRole("alert")).toHaveText("Your session expired. Please sign in again.");
});
