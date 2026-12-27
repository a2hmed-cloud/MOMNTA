import { NextResponse } from "next/server";
import { getAndroidPackageName, getApprovedSha256Fingerprints } from "@/lib/config";

export const dynamic = "force-dynamic";

/**
 * Android Digital Asset Links endpoint required for HTTPS App Links verification.
 * Serves MOMENTA's real package name and approved SHA-256 certificate fingerprint(s).
 */
export async function GET() {
  const packageName = getAndroidPackageName();
  const fingerprints = getApprovedSha256Fingerprints();

  const payload = [
    {
      relation: ["delegate_permission/common.handle_all_urls"],
      target: {
        namespace: "android_app",
        package_name: packageName,
        sha256_cert_fingerprints: fingerprints,
      },
    },
  ];

  return NextResponse.json(payload, {
    status: 200,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "public, max-age=300",
    },
  });
}
