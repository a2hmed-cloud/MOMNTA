"use client";

import Link from "next/link";
import { useState } from "react";
import { GATEWAY_COPY, type GatewayLang } from "@/lib/i18n";
import { ApkDownloadCard } from "./ApkDownloadCard";

export function HomeView() {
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
        <section className="hero-card">
          <span className="eyebrow">{copy.identity}</span>
          <h1 className="hero-title">{copy.homeHeadline}</h1>
          <p className="hero-body">{copy.homeBody}</p>
          <ApkDownloadCard lang={lang} />
        </section>

        <section className="feature-grid" aria-label="Platform highlights">
          <article className="feature-card">
            <h2 className="feature-title">{copy.homeFeature1Title}</h2>
            <p className="feature-body">{copy.homeFeature1Body}</p>
          </article>
          <article className="feature-card">
            <h2 className="feature-title">{copy.homeFeature2Title}</h2>
            <p className="feature-body">{copy.homeFeature2Body}</p>
          </article>
          <article className="feature-card">
            <h2 className="feature-title">{copy.homeFeature3Title}</h2>
            <p className="feature-body">{copy.homeFeature3Body}</p>
          </article>
        </section>
      </main>

      <footer className="gateway-footer">
        <span>{copy.slogan}</span>
        <span>{copy.footerNote}</span>
      </footer>
    </div>
  );
}
