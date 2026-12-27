import { NextResponse } from "next/server";
import {
  getAndroidPackageName,
  getSiteUrl,
  isApkProxyConfigured,
  isFirebaseAdminConfigured,
} from "@/lib/config";

export const dynamic = "force-dynamic";

/**
 * Non-secret readiness check for Vercel deployments and monitoring.
 */
export async function GET() {
  return NextResponse.json(
    {
      status: "ok",
      service: "momenta-smart-link-gateway",
      siteUrl: getSiteUrl(),
      androidPackage: getAndroidPackageName(),
      firebaseAdminConfigured: isFirebaseAdminConfigured(),
      apkProxyConfigured: isApkProxyConfigured(),
      timestamp: new Date().toISOString(),
    },
    {
      status: 200,
      headers: { "Cache-Control": "no-store" },
    }
  );
}
