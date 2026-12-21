import type { Metadata } from "next";
import { GuestCase } from "@/components/workspace/GuestCase";
export const metadata: Metadata = {
  title: "Relodoc",
  robots: { index: false, follow: false },
  referrer: "no-referrer",
};
export default async function SharedPage({
  params,
}: {
  params: Promise<{ token: string }>;
}) {
  const { token } = await params;
  return <GuestCase token={token} />;
}
