/**
 * End-to-end tests for MemoryTrust using Playwright.
 * Tests complete user workflows including login, memory creation, search, and conflict resolution.
 */

import { test, expect, Page } from "@playwright/test";

const BASE_URL = process.env.APP_URL || "http://localhost:3000";
const API_URL = process.env.API_URL || "http://localhost:8081/api";

test.describe("MemoryTrust E2E Tests", () => {
  let page: Page;

  test.beforeEach(async ({ browser }) => {
    page = await browser.newPage();
  });

  test.afterEach(async () => {
    await page.close();
  });

  test.describe("Authentication", () => {
    test("should display login page", async () => {
      await page.goto(`${BASE_URL}/login`);
      await expect(page.locator("text=MemoryTrust Login")).toBeVisible();
      await expect(page.locator('input[type="email"]')).toBeVisible();
      await expect(page.locator('input[type="password"]')).toBeVisible();
    });

    test("should login with valid credentials", async () => {
      await page.goto(`${BASE_URL}/login`);

      await page.fill('input[type="email"]', "test@memorytrust.local");
      await page.fill('input[type="password"]', "testpassword123");
      await page.click("button:has-text('Sign In')");

      await page.waitForURL(`${BASE_URL}/dashboard`);
      await expect(page.locator("text=Dashboard")).toBeVisible();
    });

    test("should reject invalid credentials", async () => {
      await page.goto(`${BASE_URL}/login`);

      await page.fill('input[type="email"]', "test@memorytrust.local");
      await page.fill('input[type="password"]', "wrongpassword");
      await page.click("button:has-text('Sign In')");

      await expect(page.locator("text=Invalid credentials")).toBeVisible();
    });

    test("should logout successfully", async () => {
      await loginAs(page, "test@memorytrust.local", "testpassword123");

      await page.click("button:has-text('Profile')");
      await page.click("text=Sign Out");

      await page.waitForURL(`${BASE_URL}/login`);
    });
  });

  test.describe("Memory Management", () => {
    test.beforeEach(async () => {
      await loginAs(page, "test@memorytrust.local", "testpassword123");
    });

    test("should create a new memory", async () => {
      await page.goto(`${BASE_URL}/memories/new`);

      await page.fill('textarea[name="content"]', "The capital of France is Paris");
      await page.fill('input[name="source"]', "knowledge_base");
      await page.selectOption('select[name="confidence"]', "0.95");
      await page.fill('input[name="tags"]', "geography facts");

      await page.click("button:has-text('Create Memory')");

      await expect(page.locator("text=Memory created successfully")).toBeVisible();
      await page.waitForURL(/\/memories\/[a-f0-9-]+/);
    });

    test("should display memory details", async () => {
      // Create a memory first
      const memoryId = await createMemory(page, {
        content: "Python is a programming language",
        source: "documentation",
        confidence: "0.98",
        tags: "programming python",
      });

      await page.goto(`${BASE_URL}/memories/${memoryId}`);

      await expect(page.locator("text=Python is a programming language")).toBeVisible();
      await expect(page.locator("text=documentation")).toBeVisible();
      await expect(page.locator("text=98%")).toBeVisible();
    });

    test("should edit a memory", async () => {
      const memoryId = await createMemory(page, {
        content: "Original content",
        source: "test",
        confidence: "0.9",
      });

      await page.goto(`${BASE_URL}/memories/${memoryId}`);
      await page.click("button:has-text('Edit')");

      await page.fill('textarea[name="content"]', "Updated content");
      await page.click("button:has-text('Save Changes')");

      await expect(page.locator("text=Memory updated successfully")).toBeVisible();
      await expect(page.locator("text=Updated content")).toBeVisible();
    });

    test("should delete a memory", async () => {
      const memoryId = await createMemory(page, {
        content: "To be deleted",
        source: "test",
        confidence: "0.9",
      });

      await page.goto(`${BASE_URL}/memories/${memoryId}`);
      await page.click("button:has-text('Delete')");
      await page.click("button:has-text('Confirm Delete')");

      await expect(page.locator("text=Memory deleted successfully")).toBeVisible();
      await page.waitForURL(`${BASE_URL}/memories`);
    });

    test("should view memory history", async () => {
      const memoryId = await createMemory(page, {
        content: "Initial content",
        source: "test",
        confidence: "0.9",
      });

      // Update memory
      await page.goto(`${BASE_URL}/memories/${memoryId}`);
      await page.click("button:has-text('Edit')");
      await page.fill('textarea[name="content"]', "Updated content");
      await page.click("button:has-text('Save Changes')");

      // View history
      await page.click("button:has-text('View History')");
      await expect(page.locator("text=Version 1")).toBeVisible();
      await expect(page.locator("text=Version 2")).toBeVisible();
      await expect(page.locator("text=Initial content")).toBeVisible();
      await expect(page.locator("text=Updated content")).toBeVisible();
    });
  });

  test.describe("Memory Search", () => {
    test.beforeEach(async () => {
      await loginAs(page, "test@memorytrust.local", "testpassword123");

      // Create test memories
      await createMemory(page, {
        content: "The Earth orbits the Sun",
        source: "astronomy",
        confidence: "0.99",
        tags: "solar-system astronomy",
      });

      await createMemory(page, {
        content: "Mars is the red planet",
        source: "astronomy",
        confidence: "0.99",
        tags: "solar-system astronomy",
      });

      await createMemory(page, {
        content: "Python is a programming language",
        source: "documentation",
        confidence: "0.98",
        tags: "programming python",
      });
    });

    test("should search memories by keyword", async () => {
      await page.goto(`${BASE_URL}/memories`);

      await page.fill('input[placeholder="Search memories..."]', "solar system");
      await page.press('input[placeholder="Search memories..."]', "Enter");

      await page.waitForSelector("text=Search Results");
      const results = await page.locator(".memory-card").count();
      expect(results).toBeGreaterThanOrEqual(2);
    });

    test("should search memories by tag", async () => {
      await page.goto(`${BASE_URL}/memories`);
      await page.click("text=Tags");
      await page.click("text=astronomy");

      const results = await page.locator(".memory-card").count();
      expect(results).toBe(2);
    });

    test("should search memories by source", async () => {
      await page.goto(`${BASE_URL}/memories`);
      await page.click("text=Filter by Source");
      await page.click("text=astronomy");

      const results = await page.locator(".memory-card").count();
      expect(results).toBe(2);
    });

    test("should display semantic search results", async () => {
      await page.goto(`${BASE_URL}/memories`);

      await page.fill(
        'input[placeholder="Search memories..."]',
        "What is the solar system?"
      );
      await page.press('input[placeholder="Search memories..."]', "Enter");

      await page.waitForSelector("text=Similarity");
      const cards = await page.locator(".memory-card");
      expect(await cards.count()).toBeGreaterThanOrEqual(2);
    });
  });

  test.describe("Memory Conflicts", () => {
    test.beforeEach(async () => {
      await loginAs(page, "test@memorytrust.local", "testpassword123");
    });

    test("should detect and display conflicting memories", async () => {
      const memoryId = await createMemory(page, {
        content: "The capital of France is Paris",
        source: "source1",
        confidence: "0.95",
        tags: "facts geography",
      });

      // Simulate a conflicting memory (would normally come from another update)
      await fetch(`${API_URL}/memories/${memoryId}/conflicts`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: "Bearer test-token",
        },
        body: JSON.stringify({
          conflicting_content: "The capital of France is Lyon",
          source: "source2",
          confidence: 0.80,
        }),
      });

      await page.goto(`${BASE_URL}/memories/${memoryId}`);
      await expect(page.locator("text=Conflict Detected")).toBeVisible();
      await expect(page.locator("text=Resolve Conflict")).toBeVisible();
    });

    test("should resolve conflicts in favor of higher confidence", async () => {
      const memoryId = await createMemory(page, {
        content: "Initial content",
        source: "source1",
        confidence: "0.95",
      });

      // Create conflict
      await fetch(`${API_URL}/memories/${memoryId}/conflicts`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: "Bearer test-token",
        },
        body: JSON.stringify({
          conflicting_content: "Conflicting content",
          source: "source2",
          confidence: 0.70,
        }),
      });

      await page.goto(`${BASE_URL}/memories/${memoryId}`);
      await page.click("button:has-text('Resolve Conflict')");
      await page.click("text=Keep Higher Confidence");

      await expect(page.locator("text=Conflict resolved")).toBeVisible();
      await expect(page.locator("text=Initial content")).toBeVisible();
    });

    test("should allow manual conflict resolution", async () => {
      const memoryId = await createMemory(page, {
        content: "Memory A content",
        source: "source1",
        confidence: "0.9",
      });

      // Create conflict
      await fetch(`${API_URL}/memories/${memoryId}/conflicts`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: "Bearer test-token",
        },
        body: JSON.stringify({
          conflicting_content: "Memory B content",
          source: "source2",
          confidence: 0.85,
        }),
      });

      await page.goto(`${BASE_URL}/memories/${memoryId}`);
      await page.click("button:has-text('Resolve Conflict')");
      await page.click("text=Manual Resolution");

      await page.fill('textarea[name="resolved_content"]', "Merged content");
      await page.click("button:has-text('Apply Resolution')");

      await expect(page.locator("text=Merged content")).toBeVisible();
    });
  });

  test.describe("Graph Exploration", () => {
    test.beforeEach(async () => {
      await loginAs(page, "test@memorytrust.local", "testpassword123");

      // Create related memories
      await createMemory(page, {
        content: "France is in Europe",
        source: "geography",
        confidence: "0.99",
        tags: "geography france europe",
      });

      await createMemory(page, {
        content: "Europe is a continent",
        source: "geography",
        confidence: "0.99",
        tags: "geography europe continent",
      });

      await createMemory(page, {
        content: "Paris is the capital of France",
        source: "geography",
        confidence: "0.99",
        tags: "geography france paris",
      });
    });

    test("should display memory relationships graph", async () => {
      await page.goto(`${BASE_URL}/graph`);

      await expect(page.locator("canvas")).toBeVisible();
      const nodes = await page.locator(".graph-node").count();
      expect(nodes).toBeGreaterThanOrEqual(3);
    });

    test("should navigate graph relationships", async () => {
      await page.goto(`${BASE_URL}/graph`);

      // Click on a node
      await page.click(".graph-node:first-child");

      // Should show related memories
      await expect(page.locator(".related-memories")).toBeVisible();
      const relatedItems = await page.locator(".related-memory").count();
      expect(relatedItems).toBeGreaterThan(0);
    });

    test("should zoom and pan graph", async () => {
      await page.goto(`${BASE_URL}/graph`);

      const canvas = page.locator("canvas");
      await canvas.hover();

      // Zoom in
      await page.mouse.wheel(0, -5);
      await page.waitForTimeout(200);

      // Pan
      await page.mouse.move(100, 100);
      await page.mouse.down();
      await page.mouse.move(200, 200);
      await page.mouse.up();

      await expect(canvas).toBeVisible();
    });
  });

  test.describe("Settings and Privacy", () => {
    test.beforeEach(async () => {
      await loginAs(page, "test@memorytrust.local", "testpassword123");
    });

    test("should display privacy settings", async () => {
      await page.goto(`${BASE_URL}/settings/privacy`);

      await expect(page.locator("text=Data Retention")).toBeVisible();
      await expect(page.locator("text=Memory Sharing")).toBeVisible();
      await expect(page.locator("text=Encryption")).toBeVisible();
    });

    test("should update privacy preferences", async () => {
      await page.goto(`${BASE_URL}/settings/privacy`);

      await page.check('input[name="encryption-enabled"]');
      await page.click("button:has-text('Save Settings')");

      await expect(page.locator("text=Settings saved successfully")).toBeVisible();
    });

    test("should export memory data", async () => {
      await page.goto(`${BASE_URL}/settings/data`);

      const downloadPromise = page.waitForEvent("download");
      await page.click("button:has-text('Export Data')");
      const download = await downloadPromise;

      expect(download.suggestedFilename()).toContain("memorytrust-export");
    });

    test("should request data deletion", async () => {
      await page.goto(`${BASE_URL}/settings/account`);

      await page.click("button:has-text('Delete Account')");
      await page.fill('input[name="confirmation"]', "DELETE");
      await page.click("button:has-text('Confirm Deletion')");

      await expect(
        page.locator("text=Deletion request submitted")
      ).toBeVisible();
    });
  });

  test.describe("Error Handling", () => {
    test("should handle network errors gracefully", async () => {
      await page.context().setOffline(true);

      await page.goto(`${BASE_URL}/memories`);
      await expect(page.locator("text=Connection Error")).toBeVisible();

      await page.context().setOffline(false);
      await page.click("button:has-text('Retry')");
      await expect(page.locator("text=Connection Error")).not.toBeVisible();
    });

    test("should display validation errors", async () => {
      await loginAs(page, "test@memorytrust.local", "testpassword123");
      await page.goto(`${BASE_URL}/memories/new`);

      await page.click("button:has-text('Create Memory')");

      await expect(page.locator("text=Content is required")).toBeVisible();
      await expect(page.locator("text=Source is required")).toBeVisible();
    });

    test("should handle server errors", async () => {
      // Simulate server error by using invalid API endpoint
      await loginAs(page, "test@memorytrust.local", "testpassword123");

      await page.goto(`${BASE_URL}/memories`);
      await page.evaluate(() => {
        // Inject error response
        (window as any).__API_ERROR__ = {
          status: 500,
          message: "Internal Server Error",
        };
      });

      await expect(page.locator("text=Something went wrong")).toBeVisible();
    });
  });
});

// Helper functions

async function loginAs(
  page: Page,
  email: string,
  password: string
): Promise<void> {
  await page.goto(`${BASE_URL}/login`);
  await page.fill('input[type="email"]', email);
  await page.fill('input[type="password"]', password);
  await page.click("button:has-text('Sign In')");
  await page.waitForURL(`${BASE_URL}/dashboard`);
}

async function createMemory(
  page: Page,
  options: {
    content: string;
    source: string;
    confidence: string;
    tags?: string;
  }
): Promise<string> {
  await page.goto(`${BASE_URL}/memories/new`);

  await page.fill('textarea[name="content"]', options.content);
  await page.fill('input[name="source"]', options.source);
  await page.selectOption('select[name="confidence"]', options.confidence);

  if (options.tags) {
    await page.fill('input[name="tags"]', options.tags);
  }

  await page.click("button:has-text('Create Memory')");

  const urlRegex = /\/memories\/([a-f0-9-]+)/;
  await page.waitForURL(urlRegex);

  const url = page.url();
  const match = url.match(urlRegex);
  return match ? match[1] : "";
}
