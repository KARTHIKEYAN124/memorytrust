import { describe, expect, it, vi } from "vitest";
import { AxiosError, type AxiosAdapter, type AxiosResponse, type InternalAxiosRequestConfig } from "axios";
import { MemoryTrust } from "../src/client.js";
import { APIError } from "../src/api.js";

const now = "2026-12-30T12:00:00";
const memory = { id: 11, externalId: "external-11", workspaceId: 7, agentId: "agent-1",
  content: "coffee", status: "ACTIVE", trustScore: 0.8, trustLevel: "HIGH", tags: ["preference"],
  createdAt: now, updatedAt: now };
type Handler = (config: InternalAxiosRequestConfig) => AxiosResponse | Promise<AxiosResponse>;

function make(handler: Handler, options: { demo?: boolean; sessionToken?: string } = {}) {
  const mock = vi.fn(handler);
  const adapter: AxiosAdapter = async (config) => {
    const result = { ...await mock(config), config };
    if (result.status >= 400) throw new AxiosError(`Status ${result.status}`, String(result.status), config, null, result);
    return result;
  };
  return { client: new MemoryTrust({ baseUrl: "http://core", workspaceId: 7,
    callsPerMinute: 1000000, adapter, ...options }), handler: mock };
}

const response = (data: unknown, status = 200): AxiosResponse =>
  ({ data, status, statusText: "OK", headers: {}, config: {} as InternalAxiosRequestConfig });

function url(config: InternalAxiosRequestConfig): string {
  const query = new URLSearchParams(Object.entries(config.params ?? {}).filter(([, value]) => value !== undefined)
    .map(([key, value]) => [key, String(value)])).toString();
  return `${config.url}${query ? `?${query}` : ""}`;
}

describe("Spring HTTP integration", () => {
  it("adds, gets, updates and validates memories with actual routes and DTO fields", async () => {
    const { client, handler } = make((config) => {
      if (config.method === "post" && config.url === "/api/v1/memories") {
        const body = JSON.parse(config.data);
        expect(body.agentId).toBe("agent-1");
        expect(body.workspaceId).toBe(7);
        expect(body.externalId).toBeTruthy();
        expect(body.agent_id).toBeUndefined();
        return response(memory, 201);
      }
      if (config.method === "put") {
        expect(url(config)).toBe("/api/v1/memories/11?workspaceId=7");
        expect(JSON.parse(config.data)).toEqual({ content: "tea", tags: ["drink"] });
        return response({ ...memory, content: "tea" });
      }
      if (config.method === "post") {
        expect(url(config)).toBe("/api/v1/memories/11/validate?approved=true&workspaceId=7");
        return response(null);
      }
      expect(url(config)).toBe("/api/v1/memories/11?workspaceId=7");
      return response(memory);
    });
    const added = await client.addMemory("agent-1", "coffee", { tags: ["preference"] });
    expect(added.id).toBe("11");
    expect(added.trustScore).toBe(0.8);
    expect(added.createdAt).toBeInstanceOf(Date);
    expect((await client.getMemory("11")).externalId).toBe("external-11");
    expect((await client.updateMemory("11", { content: "tea", tags: ["drink"] })).content).toBe("tea");
    expect((await client.verifyMemory("11")).isValid).toBe(true);
    expect(handler).toHaveBeenCalledTimes(4);
  });

  it("lists, searches, resolves conflicts and requests repairs with real Spring endpoints", async () => {
    const { client } = make((config) => {
      if (config.url === "/api/v1/memories/workspace/7") {
        expect(config.params).toMatchObject({ page: 0 });
        return response({ content: [memory, { ...memory, id: 12, content: "tea" }], totalElements: 2,
          number: 0, size: 20, totalPages: 1 });
      }
      if (config.url === "/api/v1/conflicts/workspace/7") {
        expect(config.params).toMatchObject({ status: "UNRESOLVED", page: 0, size: 20 });
        return response({ content: [{ id: 4, primaryMemoryId: 11, conflictingMemoryId: 12,
          conflictType: "INCONSISTENT_FACTS", status: "UNRESOLVED", detectedAt: now }], totalElements: 1 });
      }
      if (config.url === "/api/v1/conflicts/4/resolve") {
        expect(config.method).toBe("post");
        expect(JSON.parse(config.data)).toEqual({ conflictId: "4", strategy: "RETAIN_PRIMARY", rationale: "source" });
        return response({ conflictId: 4, status: "RESOLVED", strategy: "RETAIN_PRIMARY",
          retainedMemoryId: 11, supersededMemoryId: 12, resolvedAt: now });
      }
      expect(config.url).toBe("/api/v1/repairs");
      expect(config.params).toEqual({ userId: "agent-1" });
      expect(JSON.parse(config.data)).toMatchObject({ memoryId: "11", reason: "check", strategy: "VALIDATION" });
      return response({ id: 5, jobId: "job-5", memoryId: 11, workspaceId: 7, status: "PENDING",
        strategy: "VALIDATION", reasoning: "check", createdAt: now }, 201);
    });
    expect((await client.listMemories()).memories[0].trustLevel).toBe("HIGH");
    const search = await client.searchMemories({ query: "coffee" });
    expect(search.totalCount).toBe(1);
    expect(search.memories[0].id).toBe("11");
    const conflict = (await client.listConflicts())[0];
    expect(conflict.id).toBe("4");
    expect(conflict.memoryIds).toEqual(["11", "12"]);
    expect((await client.resolveConflict("4", "RETAIN_PRIMARY", "source")).retainedMemoryId).toBe("11");
    const repair = await client.requestRepair("11", "agent-1", "VALIDATION", "check");
    expect(repair.jobId).toBe("job-5");
    expect(repair.requestedAt).toBeInstanceOf(Date);
  });

  it("does not retry 400 responses", async () => {
    const { client, handler } = make(() => response({ message: "bad fields" }, 400));
    await expect(client.getMemory("11")).rejects.toMatchObject<APIError>({ statusCode: 400 });
    expect(handler).toHaveBeenCalledTimes(1);
  });
});

describe("Next demo sessions and envelopes", () => {
  it("registers, logs in, sends cookie tokens, unwraps lists, resolves and logs out", async () => {
    const { client } = make((config) => {
      expect(config.headers?.Cookie).toBe("memorytrust_token=session.abc");
      if (config.url === "/api/v1/auth/register") {
        const body = JSON.parse(config.data);
        expect(body.name).toBe("Demo User");
        expect(body.confirmPassword).toBe("password1");
        return { ...response({ success: true, data: { user: { id: "u1", email: "demo@example.com", name: "Demo User" }, expiresIn: 86400 } }),
          headers: { "set-cookie": ["memorytrust_token=session.abc; Path=/"] } };
      }
      if (config.url === "/api/v1/auth/login") {
        return { ...response({ success: true, data: { user: { id: "u1", email: "demo@example.com", name: "Demo User" }, expiresIn: 86400 } }),
          headers: { "set-cookie": ["memorytrust_token=session.abc; Path=/"] } };
      }
      if (config.url === "/api/v1/memories") {
        expect(config.params).toEqual({ page: 1, limit: 20 });
        return response({ success: true, data: { data: [{ ...memory, id: "demo-memory" }], total: 1 } });
      }
      if (config.url === "/api/v1/conflicts/c1/resolve") {
        expect(JSON.parse(config.data)).toEqual({ resolution: "keep_primary" });
        return response({ success: true, data: { id: "c1", status: "resolved", resolvedAt: now } });
      }
      expect(config.url).toBe("/api/v1/auth/logout");
      return response({ success: true, data: true });
    }, { demo: true, sessionToken: "session.abc" });
    const registered = await client.register("Demo User", "demo@example.com", "password1");
    expect(registered.userId).toBe("u1");
    expect((await client.login("demo@example.com", "password1")).username).toBe("Demo User");
    expect((await client.listMemories()).memories[0].id).toBe("demo-memory");
    expect((await client.resolveConflict("c1", "RETAIN_PRIMARY")).conflictId).toBe("c1");
    await client.logout();
  });
});
