import { LandingPage } from "@/components/marketing/LandingPage";
export default function Home() {
  const env = (key: string, fallback: string) =>
    process.env[key]?.trim() || fallback;
  const safe = (value: string) => {
    try {
      const u = new URL(value);
      return u.protocol === "https:" && !u.username && !u.password
        ? u.href
        : "";
    } catch {
      return "";
    }
  };
  const email = env("NEXT_PUBLIC_CONTACT_EMAIL", "lizastepura43@gmail.com");
  return (
    <LandingPage
      contacts={{
        email: /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)
          ? email
          : "lizastepura43@gmail.com",
        github: safe(
          env("NEXT_PUBLIC_CONTACT_GITHUB", "https://github.com/enlizabethS"),
        ),
        linkedin: safe(
          env(
            "NEXT_PUBLIC_CONTACT_LINKEDIN",
            "https://www.linkedin.com/in/elisabethit/",
          ),
        ),
        telegram: safe(env("NEXT_PUBLIC_CONTACT_TELEGRAM", "")),
      }}
    />
  );
}
