export type GatewayLang = "en" | "ar";

export const GATEWAY_COPY = {
  en: {
    dir: "ltr" as const,
    brand: "MOMENTA",
    slogan: "Every Moment Becomes Something More.",
    identity: "The Social Network of Living Moments",
    langToggle: "العربية",
    openInApp: "Open in MOMENTA",
    downloadApk: "Download Android App (Debug Build)",
    debugBadge: "Debug Build · Same Permanent Signature",
    installHint:
      "Install updates directly over your existing MOMENTA debug app without uninstalling. Production releases will be published via a separate signed channel.",
    apkStatusChecking: "Checking latest verified CI build…",
    apkUnavailableTitle: "Debug APK download not connected yet",
    apkReadyLabel: "Latest verified build",
    homeHeadline: "Living Moments, shared with consent.",
    homeBody:
      "MOMENTA is a native Android social platform where Moments evolve through human participation, ripple into independent creations, and protect individual archive consent.",
    homeFeature1Title: "Six Living Formats",
    homeFeature1Body: "Expression, Question, Creation, Discovery, Challenge, and Gathering.",
    homeFeature2Title: "Mixed Access Privacy",
    homeFeature2Body:
      "Viewing and participation stay decoupled. Private Moments never leak into web previews.",
    homeFeature3Title: "Verified App Links",
    homeFeature3Body:
      "Public Moment links open directly inside the native MOMENTA Android app.",
    restrictedTitle: "This Moment is private or restricted",
    restrictedBody:
      "To protect participant privacy, details of private, connections-only, or invite-only Moments are never shown on the web. Open MOMENTA to view if you have access.",
    notFoundTitle: "Moment not found",
    notFoundBody: "This link may have expired or the Moment may have been removed.",
    unconfiguredTitle: "Live previews awaiting Firebase configuration",
    unconfiguredBody:
      "This gateway server is running safely, but Firebase Admin credentials have not been added in Vercel yet. Private Moments remain strictly hidden.",
    contributionsLabel: "Contributions",
    resonatedLabel: "Resonated",
    footerNote: "Native Android primary product · Supporting Smart Link Gateway",
  },
  ar: {
    dir: "rtl" as const,
    brand: "MOMENTA",
    slogan: "كل لحظة تصبح شيئاً أكثر.",
    identity: "الشبكة الاجتماعية للحظات الحية",
    langToggle: "English",
    openInApp: "افتح في MOMENTA",
    downloadApk: "تحميل تطبيق أندرويد (نسخة تجريبية Debug)",
    debugBadge: "نسخة تجريبية · نفس التوقيع الدائم",
    installHint:
      "يمكنك تثبيت التحديثات مباشرة فوق النسخة التجريبية الحالية دون حذف التطبيق. سيتم توفير الإصدارات النهائية لاحقاً عبر قناة موقّعة منفصلة.",
    apkStatusChecking: "جارٍ التحقق من أحدث نسخة بناء موثقة…",
    apkUnavailableTitle: "رابط تحميل النسخة التجريبية غير مفعّل بعد",
    apkReadyLabel: "أحدث بناء موثق",
    homeHeadline: "لحظات حية، تُشارك بموافقة الجميع.",
    homeBody:
      "MOMENTA منصة اجتماعية أصلية لأندرويد تتطور فيها اللحظات بمشاركة الناس، وتتفرع إلى إبداعات مستقلة، وتحترم موافقة كل مشارك على الأرشفة.",
    homeFeature1Title: "ستة أنواع من اللحظات",
    homeFeature1Body: "تعبير، سؤال، إبداع، اكتشاف، تحدٍ، وتجمّع.",
    homeFeature2Title: "خصوصية وصول مرنة",
    homeFeature2Body:
      "المشاهدة والمشاركة منفصلتان. اللحظات الخاصة لا تظهر أبداً في معاينات الويب.",
    homeFeature3Title: "روابط تطبيق موثقة",
    homeFeature3Body:
      "تفتح روابط اللحظات العامة مباشرة داخل تطبيق MOMENTA الأصلي على أندرويد.",
    restrictedTitle: "هذه اللحظة خاصة أو مقيّدة",
    restrictedBody:
      "لحماية خصوصية المشاركين، لا تُعرض تفاصيل اللحظات الخاصة أو المخصصة للروابط أو الدعوات على الويب. افتح MOMENTA لعرضها إذا كان لديك صلاحية.",
    notFoundTitle: "اللحظة غير موجودة",
    notFoundBody: "قد يكون هذا الرابط منتهياً أو ربما تمت إزالة اللحظة.",
    unconfiguredTitle: "المعاينات المباشرة بانتظار إعداد Firebase",
    unconfiguredBody:
      "تعمل البوابة بأمان، لكن بيانات اعتماد Firebase Admin لم تُضف بعد في Vercel. تبقى اللحظات الخاصة مخفية تماماً.",
    contributionsLabel: "المساهمات",
    resonatedLabel: "تفاعل",
    footerNote: "تطبيق أندرويد أصلي · بوابة الروابط الذكية المساندة",
  },
} as const;
