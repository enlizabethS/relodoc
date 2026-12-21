import { NextRequest, NextResponse } from "next/server";
// Cookie presence is an optimistic navigation check. requireUser and the API
// verify the account and role against Spring before protected data is returned.
export function proxy(request: NextRequest) {
  if (!request.cookies.get("relodoc_access")?.value) {
    const url = new URL(
      "/login",
      process.env.PUBLIC_APP_URL?.trim() || request.url,
    );
    url.searchParams.set(
      "next",
      request.nextUrl.pathname + request.nextUrl.search,
    );
    return NextResponse.redirect(url);
  }
  const headers = new Headers(request.headers);
  headers.set(
    "x-relodoc-return-to",
    request.nextUrl.pathname + request.nextUrl.search,
  );
  return NextResponse.next({ request: { headers } });
}
export const config = {
  matcher: [
    "/dashboard/:path*",
    "/cases/:path*",
    "/documents/:path*",
    "/notifications/:path*",
    "/admin/:path*",
  ],
};
