import type { Metadata } from "next";
import { config } from "@fortawesome/fontawesome-svg-core";
import "@fortawesome/fontawesome-svg-core/styles.css";
import "bootstrap/dist/css/bootstrap.min.css";
import "./globals.css";
import SpinnerProvider from "@/components/SpinnerProvider";

// The stylesheet is imported above, so stop Font Awesome injecting it a second time.
config.autoAddCss = false;

export const metadata: Metadata = {
  title: "Smart Healthcare System",
  description: "Manage doctors, patients and appointments",
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="en" data-scroll-behavior="smooth">
      <body>
        <SpinnerProvider>{children}</SpinnerProvider>
      </body>
    </html>
  );
}
