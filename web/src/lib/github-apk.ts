import JSZip from "jszip";
import { getGitHubApkConfig, isSafeZipEntryPath } from "./config";

/**
 * Server-only GitHub Actions Debug APK discovery & safe ZIP extraction proxy.
 *
 * - Never exposes `GITHUB_ACTIONS_TOKEN` to the client.
 * - Never fabricates download URLs or falls back to broken/placeholder links.
 * - Strictly rejects expired artifacts, zip-slip paths, non-.apk payloads,
 *   empty files, and oversized archives (>150 MB uncompressed).
 */

const GITHUB_API_BASE = "https://api.github.com";
const METADATA_CACHE_TTL_MS = 60_000;
const MAX_APK_BYTES = 150 * 1024 * 1024; // 150 MB hard cap

export interface LatestApkMetadata {
  available: true;
  channel: "debug";
  artifactId: number;
  artifactName: string;
  runId: number;
  runNumber: number;
  commitShaShort: string;
  sizeBytes: number;
  createdAt: string;
  expiresAt: string;
  downloadUrl: string;
}

export type LatestApkMetaResult =
  | LatestApkMetadata
  | {
      available: false;
      reason:
        | "not_configured"
        | "no_successful_run"
        | "artifact_missing"
        | "artifact_expired"
        | "github_error";
      message: string;
    };

let cachedMeta: { expiresAt: number; value: LatestApkMetaResult } | null = null;

function githubHeaders(token: string): HeadersInit {
  return {
    Authorization: `Bearer ${token}`,
    Accept: "application/vnd.github+json",
    "X-GitHub-Api-Version": "2022-11-28",
    "User-Agent": "momenta-smart-link-gateway/1.0",
  };
}

export async function getLatestDebugApkMetadata(forceRefresh = false): Promise<LatestApkMetaResult> {
  if (!forceRefresh && cachedMeta && cachedMeta.expiresAt > Date.now()) {
    return cachedMeta.value;
  }

  const cfg = getGitHubApkConfig();
  if (!cfg.token) {
    return {
      available: false,
      reason: "not_configured",
      message: "APK download proxy is awaiting GITHUB_ACTIONS_TOKEN configuration on Vercel.",
    };
  }

  try {
    const runsUrl = `${GITHUB_API_BASE}/repos/${encodeURIComponent(cfg.owner)}/${encodeURIComponent(cfg.repo)}/actions/workflows/${encodeURIComponent(cfg.workflowFile)}/runs?branch=${encodeURIComponent(cfg.branch)}&status=success&per_page=10`;
    const runsRes = await fetch(runsUrl, {
      headers: githubHeaders(cfg.token),
      signal: AbortSignal.timeout(10_000),
      cache: "no-store",
    });

    if (!runsRes.ok) {
      return cacheAndReturn({
        available: false,
        reason: "github_error",
        message: `GitHub Actions API returned HTTP ${runsRes.status}. Verify token permissions (Actions: Read).`,
      });
    }

    const runsJson = (await runsRes.json()) as {
      workflow_runs?: Array<{
        id: number;
        run_number: number;
        head_sha?: string;
        conclusion?: string;
      }>;
    };

    const runs = (runsJson.workflow_runs ?? []).filter((r) => r.conclusion === "success");
    if (runs.length === 0) {
      return cacheAndReturn({
        available: false,
        reason: "no_successful_run",
        message: `No successful ${cfg.workflowFile} workflow run found on ${cfg.branch}.`,
      });
    }

    for (const run of runs) {
      const artifactsUrl = `${GITHUB_API_BASE}/repos/${encodeURIComponent(cfg.owner)}/${encodeURIComponent(cfg.repo)}/actions/runs/${run.id}/artifacts?per_page=20`;
      const artRes = await fetch(artifactsUrl, {
        headers: githubHeaders(cfg.token),
        signal: AbortSignal.timeout(10_000),
        cache: "no-store",
      });
      if (!artRes.ok) continue;

      const artJson = (await artRes.json()) as {
        artifacts?: Array<{
          id: number;
          name: string;
          size_in_bytes: number;
          expired: boolean;
          created_at: string;
          expires_at: string;
          archive_download_url: string;
        }>;
      };

      const match = (artJson.artifacts ?? []).find((a) => a.name === cfg.artifactName);
      if (!match) continue;

      if (match.expired || new Date(match.expires_at).getTime() <= Date.now()) {
        return cacheAndReturn({
          available: false,
          reason: "artifact_expired",
          message: `Latest ${cfg.artifactName} artifact has expired. Trigger a new build on main.`,
        });
      }

      return cacheAndReturn({
        available: true,
        channel: "debug",
        artifactId: match.id,
        artifactName: match.name,
        runId: run.id,
        runNumber: run.run_number,
        commitShaShort: String(run.head_sha ?? "").slice(0, 7),
        sizeBytes: match.size_in_bytes,
        createdAt: match.created_at,
        expiresAt: match.expires_at,
        downloadUrl: match.archive_download_url,
      });
    }

    return cacheAndReturn({
      available: false,
      reason: "artifact_missing",
      message: `No unexpired ${cfg.artifactName} artifact found on recent successful builds.`,
    });
  } catch (err) {
    console.error(
      "[momenta-gateway] GitHub artifact lookup error:",
      err instanceof Error ? err.name : "UnknownError"
    );
    return {
      available: false,
      reason: "github_error",
      message: "Unable to reach GitHub Actions right now. Please try again shortly.",
    };
  }
}

function cacheAndReturn(value: LatestApkMetaResult): LatestApkMetaResult {
  cachedMeta = {
    expiresAt: Date.now() + METADATA_CACHE_TTL_MS,
    value,
  };
  return value;
}

export async function downloadAndExtractLatestApk(meta: LatestApkMetadata): Promise<{
  bytes: Buffer;
  filename: string;
}> {
  const cfg = getGitHubApkConfig();
  const res = await fetch(meta.downloadUrl, {
    headers: githubHeaders(cfg.token),
    redirect: "follow",
    signal: AbortSignal.timeout(30_000),
    cache: "no-store",
  });

  if (!res.ok) {
    throw new Error(`Artifact download failed with HTTP ${res.status}.`);
  }

  const zipArrayBuffer = await res.arrayBuffer();
  if (zipArrayBuffer.byteLength === 0) {
    throw new Error("Downloaded artifact archive is empty.");
  }
  if (zipArrayBuffer.byteLength > MAX_APK_BYTES) {
    throw new Error("Artifact archive exceeds the 150 MB safety limit.");
  }

  const zip = await JSZip.loadAsync(zipArrayBuffer);
  const apkEntry = Object.values(zip.files).find(
    (file) => !file.dir && isSafeZipEntryPath(file.name)
  );

  if (!apkEntry) {
    throw new Error("Artifact ZIP does not contain a safe .apk binary.");
  }

  const apkBuffer = await apkEntry.async("nodebuffer");
  if (apkBuffer.byteLength === 0) {
    throw new Error("Extracted APK binary is empty.");
  }
  if (apkBuffer.byteLength > MAX_APK_BYTES) {
    throw new Error("Extracted APK binary exceeds the 150 MB safety limit.");
  }

  const safeVersionTag = `build-${meta.runNumber}`;
  return {
    bytes: apkBuffer,
    filename: `MOMENTA-debug-${safeVersionTag}.apk`,
  };
}
