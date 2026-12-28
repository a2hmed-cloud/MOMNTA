import { NextRequest, NextResponse } from "next/server";
import { fetchPublicMomentMedia } from "@/lib/firebase-admin";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";

type RouteContext = {
  params: Promise<{ momentId: string; mediaId: string }>;
};

/**
 * Serves Spark-free Firestore-backed compressed Moment images ONLY when the parent
 * Moment is PUBLIC. Non-public Moments fail closed with HTTP 403 and zero image bytes.
 */
export async function GET(_request: NextRequest, context: RouteContext) {
  const { momentId, mediaId } = await context.params;
  const result = await fetchPublicMomentMedia(momentId, mediaId);

  if (result.status === "restricted") {
    return new NextResponse(null, { status: 403, headers: { "Cache-Control": "no-store" } });
  }
  if (result.status !== "ok") {
    return new NextResponse(null, {
      status: result.status === "unconfigured" ? 503 : 404,
      headers: { "Cache-Control": "no-store" },
    });
  }

  return new NextResponse(new Uint8Array(result.bytes), {
    status: 200,
    headers: {
      "Content-Type": result.contentType,
      "Content-Length": String(result.bytes.byteLength),
      "Cache-Control": "public, max-age=3600, s-maxage=3600",
      "X-Content-Type-Options": "nosniff",
    },
  });
}
