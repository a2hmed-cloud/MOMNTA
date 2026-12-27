"use client";

import { useEffect, useState } from "react";
import { GATEWAY_COPY, type GatewayLang } from "@/lib/i18n";

type ApkMetaResponse =
  | {
      available: true;
      channel: "debug";
      runNumber: number;
      commitShaShort: string;
      sizeBytes: number;
      createdAt: string;
      expiresAt: string;
    }
  | {
      available: false;
      reason: string;
      message: string;
    };

function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return "";
  const mb = bytes / (1024 * 1024);
  return `${mb.toFixed(1)} MB`;
}

export function ApkDownloadCard({ lang }: { lang: GatewayLang }) {
  const copy = GATEWAY_COPY[lang];
  const [status, setStatus] = useState<ApkMetaResponse | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    fetch("/api/apk/latest?meta=1", { cache: "no-store" })
      .then((res) => res.json())
      .then((data: ApkMetaResponse) => {
        if (active) setStatus(data);
      })
      .catch(() => {
        if (active) {
          setStatus({
            available: false,
            reason: "network_error",
            message: "Unable to verify latest CI build status right now.",
          });
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  return (
    <div className="apk-panel" aria-live="polite">
      <div className="actions-row">
        {status?.available ? (
          <a href="/api/apk/latest" className="btn-primary">
            {copy.downloadApk}
          </a>
        ) : (
          <span className="btn-primary btn-disabled" aria-disabled="true">
            {copy.downloadApk}
          </span>
        )}
      </div>

      {loading ? (
        <p className="apk-meta-line">{copy.apkStatusChecking}</p>
      ) : status?.available ? (
        <p className="apk-meta-line">
          <strong>{copy.debugBadge}</strong>
          {" · "}
          {copy.apkReadyLabel} #{status.runNumber}
          {status.commitShaShort ? ` (${status.commitShaShort})` : ""}
          {status.sizeBytes ? ` · ${formatBytes(status.sizeBytes)}` : ""}
        </p>
      ) : (
        <p className="apk-meta-line">
          <strong>{copy.apkUnavailableTitle}.</strong>{" "}
          {status?.message || ""}
        </p>
      )}

      <p className="apk-meta-line">{copy.installHint}</p>
    </div>
  );
}
