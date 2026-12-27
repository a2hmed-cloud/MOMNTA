import type { Metadata } from "next";
import { MomentPreviewView } from "@/components/MomentPreviewView";
import {
  getMomentAppSchemeUrl,
  getMomentCanonicalUrl,
  getSiteUrl,
  isValidMomentId,
} from "@/lib/config";
import { fetchMomentPreview } from "@/lib/firebase-admin";

export const dynamic = "force-dynamic";

type PageProps = {
  params: Promise<{ momentId: string }>;
};

export async function generateMetadata({ params }: PageProps): Promise<Metadata> {
  const { momentId } = await params;
  const siteUrl = getSiteUrl();
  const fallbackImage = `${siteUrl}/momenta-symbol.jpg`;

  if (!isValidMomentId(momentId)) {
    return {
      title: "Moment Unavailable",
      description: "Open MOMENTA to explore living Moments.",
      robots: { index: false, follow: false },
    };
  }

  const canonical = getMomentCanonicalUrl(momentId);
  const result = await fetchMomentPreview(momentId);

  // SECURITY INVARIANT: Non-public Moments NEVER expose title, description, cover,
  // creator, or counts in Open Graph, Twitter cards, or canonical HTML metadata.
  if (result.status !== "public") {
    return {
      title:
        result.status === "restricted"
          ? "Private Moment"
          : "Moment Unavailable",
      description: "Open MOMENTA to view Moments you have access to.",
      alternates: { canonical },
      robots: { index: false, follow: false },
      openGraph: {
        title: "MOMENTA — Private Moment",
        description: "Open MOMENTA to view Moments you have access to.",
        url: canonical,
        type: "website",
        images: [{ url: fallbackImage, width: 512, height: 512, alt: "MOMENTA" }],
      },
      twitter: {
        card: "summary",
        title: "MOMENTA — Private Moment",
        description: "Open MOMENTA to view Moments you have access to.",
        images: [fallbackImage],
      },
    };
  }

  const { moment } = result;
  const description = (moment.purpose || moment.description || "Explore this living Moment on MOMENTA.").slice(
    0,
    180
  );
  const previewImage = moment.coverUrl || fallbackImage;

  return {
    title: moment.title,
    description,
    alternates: { canonical },
    openGraph: {
      title: moment.title,
      description,
      url: canonical,
      type: "article",
      siteName: "MOMENTA",
      images: [{ url: previewImage, alt: moment.title }],
    },
    twitter: {
      card: moment.coverUrl ? "summary_large_image" : "summary",
      title: moment.title,
      description,
      images: [previewImage],
    },
  };
}

export default async function MomentPage({ params }: PageProps) {
  const { momentId } = await params;
  const result = await fetchMomentPreview(momentId);
  const appSchemeUrl = isValidMomentId(momentId) ? getMomentAppSchemeUrl(momentId) : null;

  return <MomentPreviewView state={result} appSchemeUrl={appSchemeUrl} />;
}
