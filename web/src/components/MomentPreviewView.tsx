"use client";

import Link from "next/link";
import { useState } from "react";
import type { PublicMomentPreview } from "@/lib/firebase-admin";
import { GATEWAY_COPY, type GatewayLang } from "@/lib/i18n";
import { ApkDownloadCard } from "./ApkDownloadCard";

type SafePreviewState =
  | { status: "public"; moment: PublicMomentPreview }
  | { status: "restricted" }
  | { status: "not_found" }
  | { status: "invalid_id" }
  | { status: "unconfigured" }
  | { status: "error" };

export function MomentPreviewView({
  state,
  appSchemeUrl,
}: {
  state: SafePreviewState;
  appSchemeUrl: string | null;
}) {
  const [lang, setLang] = useState<GatewayLang>("en");
  const copy = GATEWAY_COPY[lang];

  return (
    <div className="gateway-shell" dir={copy.dir}>
      <header className="gateway-header">
        <Link href="/" className="brand-link">
          <img
            src="/momenta-symbol.jpg"
            alt="MOMENTA"
            className="brand-symbol"
            width={36}
            height={36}
          />
          <span className="brand-wordmark">{copy.brand}</span>
        </Link>
        <button
          type="button"
          className="lang-button"
          onClick={() => setLang((prev) => (prev === "en" ? "ar" : "en"))}
        >
          {copy.langToggle}
        </button>
      </header>

      <main className="gateway-main">
        {state.status === "public" ? (
          <article className="moment-card">
            {state.moment.coverUrl ? (
              <img
                src={state.moment.coverUrl}
                alt={state.moment.title}
                className="moment-cover"
              />
            ) : null}
            <div className="moment-content">
              <div className="moment-meta">
                <span className="pill">{state.moment.type}</span>
                <span className="pill">{state.moment.lifecycle}</span>
                <span>{state.moment.creatorName}</span>
              </div>

              <h1 className="hero-title">{state.moment.title}</h1>

              {state.moment.purpose ? (
                <p className="hero-body" style={{ color: "var(--text)" }}>
                  {state.moment.purpose}
                </p>
              ) : null}

              {state.moment.description ? (
                <p className="hero-body">{state.moment.description}</p>
              ) : null}

              {state.moment.tags.length > 0 ? (
                <div className="tag-row">
                  {state.moment.tags.map((tag) => (
                    <span key={tag} className="tag">
                      #{tag}
                    </span>
                  ))}
                </div>
              ) : null}

              <div className="moment-meta">
                <span>
                  {state.moment.contributionCount} {copy.contributionsLabel}
                </span>
                <span>·</span>
                <span>
                  {state.moment.resonanceCount} {copy.resonatedLabel}
                </span>
              </div>

              <div className="actions-row">
                {appSchemeUrl ? (
                  <a href={appSchemeUrl} className="btn-secondary">
                    {copy.openInApp}
                  </a>
                ) : null}
              </div>

              <ApkDownloadCard lang={lang} />
            </div>
          </article>
        ) : (
          <section className="privacy-card">
            <img
              src="/momenta-symbol.jpg"
              alt="MOMENTA"
              className="brand-symbol"
              width={56}
              height={56}
              style={{ width: 56, height: 56 }}
            />
            <h1 className="hero-title" style={{ fontSize: "clamp(1.6rem, 3vw, 2.2rem)" }}>
              {state.status === "restricted"
                ? copy.restrictedTitle
                : state.status === "unconfigured"
                ? copy.unconfiguredTitle
                : copy.notFoundTitle}
            </h1>
            <p className="hero-body">
              {state.status === "restricted"
                ? copy.restrictedBody
                : state.status === "unconfigured"
                ? copy.unconfiguredBody
                : copy.notFoundBody}
            </p>
            {appSchemeUrl && state.status === "restricted" ? (
              <div className="actions-row">
                <a href={appSchemeUrl} className="btn-secondary">
                  {copy.openInApp}
                </a>
              </div>
            ) : null}
            <div style={{ width: "100%", maxWidth: 560, textAlign: copy.dir === "rtl" ? "right" : "left" }}>
              <ApkDownloadCard lang={lang} />
            </div>
          </section>
        )}
      </main>

      <footer className="gateway-footer">
        <span>{copy.slogan}</span>
        <span>{copy.footerNote}</span>
      </footer>
    </div>
  );
}
