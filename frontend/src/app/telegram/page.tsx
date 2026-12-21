import { Suspense } from "react";
import { TelegramEntry } from "@/components/telegram/TelegramEntry";
export const dynamic = "force-dynamic";
export default function TelegramPage() {
  return (
    <Suspense>
      <TelegramEntry />
    </Suspense>
  );
}
