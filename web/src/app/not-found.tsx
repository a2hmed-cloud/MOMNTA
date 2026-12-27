import Link from "next/link";

export default function NotFound() {
  return (
    <div className="gateway-shell">
      <main className="gateway-main" style={{ justifyContent: "center" }}>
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
            Page not found
          </h1>
          <p className="hero-body">
            This link does not point to an active MOMENTA page.
          </p>
          <div className="actions-row">
            <Link href="/" className="btn-secondary">
              Return to MOMENTA
            </Link>
          </div>
        </section>
      </main>
    </div>
  );
}
