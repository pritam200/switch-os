import createClient, { type Middleware } from "openapi-fetch";
import type { components, paths } from "./schema";

const UNSAFE = new Set(["POST", "PUT", "PATCH", "DELETE"]);

function readCookie(name: string): string | undefined {
  if (typeof document === "undefined") return undefined;
  const match = document.cookie.split("; ").find((c) => c.startsWith(`${name}=`));
  return match ? decodeURIComponent(match.slice(name.length + 1)) : undefined;
}

const csrf: Middleware = {
  async onRequest({ request }) {
    if (!UNSAFE.has(request.method)) return request;
    let token = readCookie("XSRF-TOKEN");
    if (!token) {
      await fetch("/api/v1/auth/csrf", { credentials: "same-origin" });
      token = readCookie("XSRF-TOKEN");
    }
    if (token) request.headers.set("X-XSRF-TOKEN", token);
    return request;
  },
};

export const api = createClient<paths>({ baseUrl: "", credentials: "same-origin" });
api.use(csrf);

export type SessionUser = components["schemas"]["SessionUser"];

export async function logout(): Promise<void> {
  let token = readCookie("XSRF-TOKEN");
  if (!token) {
    await fetch("/api/v1/auth/csrf", { credentials: "same-origin" });
    token = readCookie("XSRF-TOKEN");
  }
  await fetch("/api/v1/auth/logout", {
    method: "POST",
    credentials: "same-origin",
    headers: token ? { "X-XSRF-TOKEN": token } : {},
  });
}
