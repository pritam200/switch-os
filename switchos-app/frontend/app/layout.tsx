import type { Metadata, Viewport } from "next";
import { Geist, Geist_Mono } from "next/font/google";
import "./globals.css";

const geistSans = Geist({
  variable: "--font-geist-sans",
  subsets: ["latin"],
});

const geistMono = Geist_Mono({
  variable: "--font-geist-mono",
  subsets: ["latin"],
});

export const metadata: Metadata = {
  metadataBase: new URL(process.env.SWITCHOS_WEB_BASE_URL ?? "http://localhost:3000"),
  title: { default: "SwitchOS: know what to study tonight to land the switch", template: "%s · SwitchOS" },
  description: "Your personal switch plan: what to study tonight, why, and how close you are to the job.",
};

export const viewport: Viewport = {
  themeColor: "#0e1113",
};

/* Runs before first paint so the saved theme never flashes. Dark is the default. */
const themeScript = `(function(){try{var t=localStorage.getItem("switchos-theme");document.documentElement.dataset.theme=(t==="light"||t==="neutral"||t==="dark")?t:"dark";}catch(e){document.documentElement.dataset.theme="dark";}})();`;

export default function RootLayout({ children }: LayoutProps<"/">) {
  return (
    <html lang="en" data-theme="dark" suppressHydrationWarning className={`${geistSans.variable} ${geistMono.variable} h-full antialiased`}>
      <body className="min-h-full flex flex-col font-sans">
        <script dangerouslySetInnerHTML={{ __html: themeScript }} />
        {children}
      </body>
    </html>
  );
}
