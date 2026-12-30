"use client";
import { useEffect, useState } from "react";
import { ApkDownloadCard } from "@/components/ApkDownloadCard";

type Lang = "en" | "ar";
type Theme = "dark" | "light";
const copy = {
 en: {
  nav:["The idea","Features","The difference"], eyebrow:"A SOCIAL SPACE THAT MOVES WITH YOU",
  h1:"A moment is",h2:"only the beginning.",intro:"Meet a different kind of social experience. Share an idea, invite perspectives, and watch a moment become something more.",
  explore:"Explore the experience",scroll:"SCROLL TO DISCOVER",orbit:"IDEAS IN MOTION",pulse:"A living pulse",pulseText:"A thoughtful mix of what matters to you — and what you didn’t expect to find.",
  moment:"The moment starts here",contribute:"CONTRIBUTE",question:"What could we create together?",idea:"One thought can open a hundred new directions.",
  featuresK:"MORE THAN A POST",featuresH:"Made for moments that keep becoming.",featuresP:"MOMENTA gives every idea more ways to move forward — through people, perspectives, and participation.",
  features:[
   ["Moments, not just posts","Share expressions, questions, creations, discoveries, challenges, and gatherings in formats built to invite participation."],
   ["Contributions with purpose","Add something meaningful to an evolving Moment. Take part in the idea instead of stopping at a reaction."],
   ["Ripple into new ideas","Start an independent branch from a Moment, with its origin and creator still acknowledged."],
   ["Remix a perspective","Reimagine an idea in your own direction while keeping the creative connection visible."],
   ["Pulse discovery","Move between familiar interests and unexpected discoveries through a calmer discovery experience."],
   ["Mutual Connections","Build relationships around shared interest and mutual connection — not a race for follower counts."]
  ],
  diffK:"A DIFFERENT SOCIAL RHYTHM",diffH:"Less keeping up. More taking part.",usual:"THE USUAL FEED",way:"THE MOMENTA WAY",
  old:["Scroll past content","Chase visible numbers","React and move on"],fresh:["Discover a Moment","Add your perspective","Help an idea evolve"],
  closeK:"YOUR NEXT IDEA HAS A PLACE",closeH:"Make something more of a moment.",closeP:"Bring your curiosity, your creativity, and your point of view. There’s room for all of it.",
  download:"Get MOMENTA for Android",footer:"Every Moment Becomes Something More.",privacy:"Built around participation, privacy, and people.",theme:"Theme",language:"Language"
 },
 ar:{
  nav:["الفكرة","المميزات","الاختلاف"],eyebrow:"مساحة اجتماعية تتحرك مع أفكارك",
  h1:"كل لحظة هي",h2:"مجرد بداية.",intro:"اكتشف تجربة اجتماعية مختلفة. شارك فكرة، افتح المجال لوجهات نظر جديدة، وشاهد اللحظة وهي تتحول لحاجة أكبر.",
  explore:"اكتشف التجربة",scroll:"اسحب لاكتشاف المزيد",orbit:"أفكار تتحرك",pulse:"نبض حي",pulseText:"مزيج هادئ بين ما يهمك وما لم تتوقع اكتشافه.",
  moment:"اللحظة تبدأ هنا",contribute:"مساهمة",question:"ممكن نبدع إيه مع بعض؟",idea:"فكرة واحدة ممكن تفتح مئات الاتجاهات الجديدة.",
  featuresK:"أكثر من مجرد منشور",featuresH:"مصمّم للحظات التي تستمر في التطور.",featuresP:"يمنح MOMENTA كل فكرة طرقًا أكثر للنمو، من خلال الناس ووجهات النظر والمشاركة.",
  features:[
   ["لحظات، مش مجرد منشورات","شارك التعبير والأسئلة والإبداعات والاكتشافات والتحديات والتجمعات في أشكال تشجع على المشاركة."],
   ["مساهمات لها معنى","أضف شيئًا حقيقيًا إلى لحظة متطورة. شارك في الفكرة بدل ما تكتفي برد فعل."],
   ["تفرّع لأفكار جديدة","ابدأ مسارًا مستقلًا انطلاقًا من لحظة، مع الحفاظ على الإشارة إلى أصل الفكرة وصاحبها."],
   ["أعد إبداع الفكرة","قدّم رؤيتك الخاصة للفكرة مع إبقاء الصلة الإبداعية واضحة."],
   ["اكتشاف عبر النبض","تنقّل بين اهتماماتك واكتشافات غير متوقعة في تجربة أكثر هدوءًا."],
   ["روابط متبادلة","ابنِ علاقات حول الاهتمامات المشتركة والارتباط المتبادل، بعيدًا عن سباق المتابعين."]
  ],
  diffK:"إيقاع اجتماعي مختلف",diffH:"تمرير أقل. مشاركة أكثر.",usual:"التجربة المعتادة",way:"تجربة MOMENTA",
  old:["تتصفح المحتوى وتكمل","تطارد الأرقام الظاهرة","تتفاعل ثم تنتقل"],fresh:["تكتشف لحظة","تضيف وجهة نظرك","تساعد الفكرة على التطور"],
  closeK:"فكرتك القادمة لها مكان",closeH:"خلّي اللحظة تبقى حاجة أكبر.",closeP:"هات فضولك وإبداعك ووجهة نظرك. كل ده له مكان هنا.",
  download:"حمّل MOMENTA لأندرويد",footer:"كل لحظة تصبح شيئًا أكثر.",privacy:"تجربة مبنية على المشاركة والخصوصية والناس.",theme:"المظهر",language:"اللغة"
 }
} as const;
const glyphs=["✳","↗","⤴","✧","◌","◎"];

export function HomeView(){
 const [lang,setLang]=useState<Lang>("en");
 const [theme,setTheme]=useState<Theme>("dark");
 const t=copy[lang];
 useEffect(()=>{const v=localStorage.getItem("momenta-theme");if(v==="light"||v==="dark")setTheme(v)},[]);
 useEffect(()=>{document.documentElement.dataset.momentaTheme=theme;localStorage.setItem("momenta-theme",theme)},[theme]);
 useEffect(()=>{
  const nodes=document.querySelectorAll<HTMLElement>("[data-reveal]");
  if(window.matchMedia("(prefers-reduced-motion: reduce)").matches||!("IntersectionObserver" in window)){nodes.forEach(n=>n.dataset.visible="true");return}
  const observer=new IntersectionObserver(entries=>entries.forEach(e=>{if(e.isIntersecting){(e.target as HTMLElement).dataset.visible="true";observer.unobserve(e.target)}}),{threshold:.14,rootMargin:"0px 0px -40px 0px"});
  nodes.forEach(n=>observer.observe(n));return()=>observer.disconnect();
 },[lang]);
 return <main className="landing" dir={lang==="ar"?"rtl":"ltr"}>
  <div className="landing-noise" aria-hidden="true"/>
  <header className="landing-nav">
   <a className="landing-brand" href="#top" aria-label="MOMENTA home"><span className="brand-glyph">M</span><span className="brand-name">MOMENTA</span></a>
   <nav className="landing-links" aria-label="Main navigation"><a href="#idea">{t.nav[0]}</a><a href="#features">{t.nav[1]}</a><a href="#difference">{t.nav[2]}</a></nav>
   <div className="landing-controls"><button className="control-button" onClick={()=>setTheme(theme==="dark"?"light":"dark")} aria-label={t.theme}>{theme==="dark"?"☼":"☾"}</button><button className="control-button language-control" onClick={()=>setLang(lang==="en"?"ar":"en")} aria-label={t.language}>{lang==="en"?"عربي":"EN"}</button></div>
  </header>
  <section className="landing-hero" id="top">
   <div className="hero-glow hero-glow-one"/><div className="hero-glow hero-glow-two"/>
   <div className="hero-copy"><span className="landing-eyebrow"><i/>{t.eyebrow}</span><h1 className="kinetic-title"><span>{t.h1}</span><span className="gradient-word">{t.h2}</span></h1><p className="landing-lede">{t.intro}</p>
    <div className="hero-actions"><a className="landing-button primary-button" href="#download">{t.download}<span>↗</span></a><a className="text-link" href="#idea">{t.explore}<span>↓</span></a></div>
    <div className="hero-footnote"><span className="footnote-line"/>{t.scroll}</div>
   </div>
   <div className="hero-stage" aria-label="MOMENTA app preview"><div className="stage-orbit orbit-a"/><div className="stage-orbit orbit-b"/><div className="stage-orbit orbit-c"/>
    <div className="floating-label label-top">{t.orbit}<span>✳</span></div><div className="floating-label label-side">{t.pulse}<small>{t.pulseText}</small></div>
    <div className="phone-scene"><div className="phone-frame"><div className="phone-island"/><div className="phone-topline"><span>MOMENTA</span><span>•••</span></div><div className="phone-greeting">{t.moment}</div>
     <div className="phone-moment"><div className="moment-spark">✳</div><span className="phone-chip">{t.contribute}</span><strong>{t.question}</strong><p>{t.idea}</p><div className="phone-actions"><span>♡ 24</span><span>↗ 08</span><span>◌ 12</span></div></div>
     <div className="phone-mini-row"><div><b>↗</b><span>Ripple</span></div><div><b>✧</b><span>Remix</span></div><div><b>◎</b><span>Connect</span></div></div><div className="phone-bottom"><i/><i/><i/><i/><i/></div>
    </div></div><div className="floating-orb orb-purple"/><div className="floating-orb orb-ivory"/>
   </div>
  </section>
  <section className="manifesto-section" id="idea" data-reveal><span className="section-index">01 / THE IDEA</span><div className="manifesto-grid"><h2>{lang==="en"?<>A post ends.<br/><em>A Moment evolves.</em></>:<>المنشور ينتهي.<br/><em>اللحظة تتطور.</em></>}</h2><p>{lang==="en"?"Social media made sharing easy. MOMENTA asks what happens after you share. A thought can become a conversation, a collaboration, or a new creative direction — shaped by the people who join it.":"خلّت منصات التواصل المشاركة سهلة. لكن MOMENTA بيسأل: إيه اللي بيحصل بعد ما تشارك؟ الفكرة ممكن تتحول لنقاش أو تعاون أو اتجاه إبداعي جديد، بمشاركة الناس اللي ينضموا ليها."}</p></div><div className="manifesto-rule"><span/><span/><span/></div></section>
  <section className="features-section" id="features"><div className="section-heading" data-reveal><span className="section-index">02 / {t.featuresK}</span><h2>{t.featuresH}</h2><p>{t.featuresP}</p></div>
   <div className="feature-showcase">{t.features.map(([title,body],i)=><article className="feature-tile" data-reveal key={title} style={{transitionDelay:String((i%3)*90)+"ms"}}><div className="tile-top"><span>FEATURE / 0{i+1}</span><b>{glyphs[i]}</b></div><h3>{title}</h3><p>{body}</p><div className={"tile-art tile-art-"+(i+1)} aria-hidden="true"><i/><i/><i/></div><span className="tile-number">0{i+1}</span></article>)}</div>
  </section>
  <section className="difference-section" id="difference" data-reveal><div className="difference-heading"><span className="section-index">03 / {t.diffK}</span><h2>{t.diffH}</h2></div><div className="difference-compare">
   <div className="compare-column usual-column"><span className="compare-label">{t.usual}</span>{t.old.map((x,i)=><div className="compare-item" key={x}><span>0{i+1}</span>{x}<b>−</b></div>)}</div>
   <div className="compare-divider"><span>OR</span></div>
   <div className="compare-column momenta-column"><span className="compare-label">{t.way}</span>{t.fresh.map((x,i)=><div className="compare-item" key={x}><span>0{i+1}</span>{x}<b>✳</b></div>)}</div>
  </div></section>
  <section className="closing-section" id="download" data-reveal><div className="closing-halo"/><span className="section-index">04 / {t.closeK}</span><h2>{t.closeH}</h2><p>{t.closeP}</p><div className="closing-download"><ApkDownloadCard lang={lang}/></div><span className="closing-mark">M.</span></section>
  <footer className="landing-footer"><a className="landing-brand" href="#top"><span className="brand-glyph">M</span><span className="brand-name">MOMENTA</span></a><p>{t.footer}</p><span>{t.privacy}</span></footer>
 </main>
}
