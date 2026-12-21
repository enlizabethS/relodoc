import { NextRequest, NextResponse } from "next/server";
import { backendFetch } from "@/lib/server/backend-client";
const privateHeaders = {
  "Cache-Control": "no-store, private",
  "Referrer-Policy": "no-referrer",
  "X-Robots-Tag": "noindex, nofollow, noarchive",
  "X-Content-Type-Options": "nosniff",
};
export async function GET(
  request: NextRequest,
  { params }: { params: Promise<{ token: string; path?: string[] }> },
) {
  const { token, path = [] } = await params;
  let target = "/api/v1/shared/case";
  if (!/^[A-Za-z0-9_-]{43}$/.test(token))
    return new NextResponse(null, { status: 404, headers: privateHeaders });
  if (path.length) {
    if (
      path.length !== 3 ||
      path[0] !== "documents" ||
      path[2] !== "content" ||
      !path[1] ||
      !/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(
        path[1],
      )
    )
      return new NextResponse(null, { status: 404, headers: privateHeaders });
    target = `/api/v1/shared/documents/${path[1]}/content?download=${request.nextUrl.searchParams.get("download") === "true"}`;
  }
  try {
    const upstream = await backendFetch(target, {
      headers: { "X-Share-Token": token },
      signal: request.signal,
    });
    const headers = new Headers(privateHeaders);
    for (const key of [
      "content-type",
      "content-length",
      "content-disposition",
      "content-security-policy",
    ]) {
      const value = upstream.headers.get(key);
      if (value) headers.set(key, value);
    }
    return new NextResponse(upstream.body, {
      status: upstream.status,
      headers,
    });
  } catch {
    return new NextResponse(null, { status: 502, headers: privateHeaders });
  }
}
