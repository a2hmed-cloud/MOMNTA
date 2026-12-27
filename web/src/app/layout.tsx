import type { Metadata } from "next";
import { Cairo, Playfair_Display, Plus_Jakarta_Sans } from "next/font/google";
import { getSiteUrl } from "@/lib/config";
import "./globals.css";

const playfair = Playfair_Display({
  subsets: ["latin"],
  weight: ["400", "500", "600"],
  variable: "--font-playfair",
  display: "swap",
});

const jakarta = Plus_Jakarta_Sans({
  subsets: ["latin"],
  weight: ["400", "500", "600"],
  variable: "--font-jakarta",
  display: "swap",
});

const cairo = Cairo({
  subsets: ["arabic", "latin"],
  weight: ["400", "500", "600", "700"],
  variable: "--font-cairo",
  display: "swap",
});

const siteUrl = getSiteUrl();

export const metadata: Metadata = {
  metadataBase: new URL(siteUrl),
  title: {
    default: "MOMENTA — Every Moment Becomes Something More.",
    template: "%s · MOMENTA",
  },
  description:
    "The Social Network of Living Moments. Native Android platform with consent-based archiving and verified Smart Links.",
  openGraph: {
    title: "MOMENTA — Every Moment Becomes Something More.",
    description:
      "The Social Network of Living Moments. Open Moments directly in the native Android app.",
    type: "website",
    siteName: "MOMENTA",
    url: siteUrl,
    images: [{ url: `${siteUrl}/momenta-symbol.jpg`, width: 512, height: 512, alt: "MOMENTA symbol" }],
  },
  twitter: {
    card: "summary",
    title: "MOMENTA — Every Moment Becomes Something More.",
    description: "The Social Network of Living Moments.",
    images: [`${siteUrl}/momenta-symbol.jpg`],
  },
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" className={`${playfair.variable} ${jakarta.variable} ${cairo.variable}`}>
      <body>{children}</body>
    </html>
  );
}
