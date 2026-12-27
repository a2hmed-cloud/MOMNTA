import { NextRequest, NextResponse } from "next/server";
import {
  downloadAndExtractLatestApk,
  getLatestDebugApkMetadata,
} from "@/lib/github-apk";
import { checkRateLimit, extractClientIp } from "@/lib/rate-limit";

export const runtime = "nodejs";
export const dynamic = "force-dynamic";
export const maxDuration = 60;

/**
 * Secure server-side proxy for downloading the latest verified MOMENTA Debug APK
 * artifact from GitHub Actions without exposing any GitHub token to browsers.
 *
 * - `GET /api/apk/latest?meta=1` returns non-secret build status JSON.
 * - `GET /api/apk/latest` safely extracts and streams the `.apk` binary.
 */
export async function GET(request: NextRequest) {
  const isMetaOnly = request.nextUrl.searchParams.get("meta") === "1";
  const ip = extractClientIp(request.headers);

  // Separate generous budget for status checks vs heavier binary extraction
  const limit = isMetaOnly
    ? checkRateLimit(`apk-meta:${ip}`, 30, 60_000)
    : checkRateLimit(`apk-dl:${ip}`, 6, 5 * 60_000);

  if (!limit.allowed) {
    return NextResponse.json(
      {
        available: false,
        reason: "rate_limited",
        message: "Too many requests. Please wait before trying again.",
      },
      {
        status: 429,
        headers: {
          "Retry-After": String(limit.retryAfterSeconds),
          "Cache-Control": "no-store",
        },
      }
    );
  }

  const meta = await getLatestDebugApkMetadata(false);

  if (isMetaOnly) {
    if (!meta.available) {
      return NextResponse.json(meta, {
        status: meta.reason === "not_configured" ? 503 : 404,
        headers: { "Cache-Control": "no-store" },
      });
    }
    // Strip internal GitHub archive download URL from public JSON response
    const { downloadUrl: _omit, ...publicMeta } = meta;
    void _omit;
    return NextResponse.json(publicMeta, {
      status: 200,
      headers: { "Cache-Control": "public, max-age=60" },
    });
  }

  if (!meta.available) {
    return NextResponse.json(meta, {
      status: meta.reason === "not_configured" ? 503 : 404,
      headers: { "Cache-Control": "no-store" },
    });
  }

  try {
    const { bytes, filename } = await downloadAndExtractLatestApk(meta);
    return new NextResponse(new Uint8Array(bytes), {
      status: 200,
      headers: {
        "Content-Type": "application/vnd.android.package-archive",
        "Content-Disposition": `attachment; filename="${filename}"`,
        "Content-Length": String(bytes.byteLength),
        "X-Momenta-Build-Number": String(meta.runNumber),
        "X-Momenta-Channel": "debug",
        "Cache-Control": "no-store",
      },
    });
  } catch (err) {
    console.error(
      "[momenta-gateway] APK extraction failed:",
      err instanceof Error ? err.message : "UnknownError"
    );
    return NextResponse.json(
      {
        available: false,
        reason: "extraction_failed",
        message: "Failed to verify or extract the latest APK artifact.",
      },
      {
        status: 502,
        headers: { "Cache-Control": "no-store" },
      }
    );
  }
}
