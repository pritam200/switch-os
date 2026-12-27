import Image from "next/image";

const ART = {
  climb: { src: "/art/fox-climb.webp", alt: "A fox in a violet hoodie climbing a staircase of books towards an open door" },
  celebrate: { src: "/art/fox-celebrate.webp", alt: "The SwitchOS fox jumping with a gold trophy" },
  rest: { src: "/art/fox-rest.webp", alt: "The SwitchOS fox asleep in a beanbag" },
  study: { src: "/art/fox-study.webp", alt: "The SwitchOS fox studying at a desk by lamplight" },
} as const;

export type ArtName = keyof typeof ART;

/** Mascot artwork. The box sets the size through `className`; the picture fits inside it. */
export function Art({ name, className = "h-40 w-40", decorative = false, preload = false, sizes = "240px" }: {
  name: ArtName; className?: string; decorative?: boolean; preload?: boolean; sizes?: string;
}) {
  const { src, alt } = ART[name];
  return (
    <span className={`relative block ${name === "study" ? "overflow-hidden rounded-[1.75rem] shadow-md ring-1 ring-ink/10" : ""} ${className}`}>
      <Image src={src} alt={decorative ? "" : alt} fill sizes={sizes} preload={preload} className="object-contain" />
    </span>
  );
}

export function LogoMark({ size = 34 }: { size?: number }) {
  return <Image src="/art/mark.webp" alt="" width={size} height={size} className="shrink-0 rounded-[24%] shadow-md shadow-violet/20" />;
}

export function Wordmark({ size = 34 }: { size?: number }) {
  return (
    <span className="flex items-center gap-2 text-lg font-extrabold tracking-tight text-ink">
      <LogoMark size={size} />
      <span>Switch<span className="bg-gradient-to-r from-violet to-cobalt bg-clip-text text-transparent">OS</span></span>
    </span>
  );
}
