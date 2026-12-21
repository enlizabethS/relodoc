export type FinanceRoute = "AT" | "DE" | "ES" | "PT" | "AE";
export interface FinanceInput {
  route: FinanceRoute;
  age: number;
  adults: number;
  children: number;
  rentCents: number;
  insuranceCents: number;
  reducedBlueCard: boolean;
}
export interface FinanceResult {
  monthlyCents: number;
  annualCents: number;
  currency: "EUR" | "USD";
  basis: "SAVINGS" | "INCOME" | "GROSS_SALARY";
}
export const financeYear = 2026;
export const financeVerifiedOn = "2026-12-18";
export function parseMoney(value: string): number {
  if (!/^\d{1,6}(?:[.,]\d{1,2})?$/.test(value))
    throw new Error("Invalid monetary amount");
  const [whole, fraction = ""] = value.replace(",", ".").split(".");
  return Number(whole) * 100 + Number(fraction.padEnd(2, "0"));
}
export function calculateFinance(v: FinanceInput): FinanceResult {
  if (
    !["AT", "DE", "ES", "PT", "AE"].includes(v.route) ||
    ![v.age, v.adults, v.children, v.rentCents, v.insuranceCents].every(
      Number.isSafeInteger,
    ) ||
    v.age < 0 ||
    v.age > 120 ||
    v.adults < 1 ||
    v.adults > 10 ||
    v.children < 0 ||
    v.children > 10 ||
    v.rentCents < 0 ||
    v.rentCents > 10_000_000 ||
    v.insuranceCents < 0 ||
    v.insuranceCents > 10_000_000
  )
    throw new Error("Invalid finance parameters");
  switch (v.route) {
    case "AT": {
      if (v.adults > 2)
        throw new Error(
          "The Austrian household calculation supports one adult or a couple",
        );
      const base = v.adults === 2 ? 206412 : v.age < 24 ? 72258 : 130839;
      const monthlyCents =
        base +
        20188 * v.children +
        Math.max(0, v.rentCents - 38643) +
        v.insuranceCents;
      return {
        monthlyCents,
        annualCents: monthlyCents * 12,
        currency: "EUR",
        basis: "SAVINGS",
      };
    }
    case "DE": {
      const annualCents = v.reducedBlueCard ? 4593420 : 5070000;
      return {
        monthlyCents: Math.ceil(annualCents / 12),
        annualCents,
        currency: "EUR",
        basis: "GROSS_SALARY",
      };
    }
    case "ES": {
      const family = v.adults + v.children - 1;
      const percent =
        200 + (family > 0 ? 75 : 0) + Math.max(0, family - 1) * 25;
      const annualCents = (1709400 * percent) / 100;
      return {
        monthlyCents: Math.ceil(annualCents / 12),
        annualCents,
        currency: "EUR",
        basis: "INCOME",
      };
    }
    case "PT": {
      const monthlyCents =
        (92000 * (100 + (v.adults - 1) * 50 + v.children * 30)) / 100;
      return {
        monthlyCents,
        annualCents: monthlyCents * 12,
        currency: "EUR",
        basis: "INCOME",
      };
    }
    case "AE":
      return {
        monthlyCents: 350000,
        annualCents: 4200000,
        currency: "USD",
        basis: "INCOME",
      };
  }
}
export const financeSources: Record<
  FinanceRoute,
  {
    label: { ru: string; en: string };
    proof: { ru: string; en: string };
    urls: string[];
  }
> = {
  AT: {
    label: { ru: "Австрия · Студент", en: "Austria · Student" },
    proof: {
      ru: "Средства на 12 месяцев: счёт на имя заявителя с доступом из Австрии, допустимая гарантия или стипендия. Учтите жильё выше порога 386,43 € и фактическую страховку. Ноль в поле страховки означает, что её стоимость не добавлена.",
      en: "Twelve months of funds: an applicant-owned account accessible from Austria, an accepted guarantee or scholarship. Add housing above €386.43 and actual insurance. Zero insurance means its cost has not been added.",
    },
    urls: [
      "https://oead.at/en/to-austria/entry-and-residence/residence-permit-student-no-mobility-programme/",
    ],
  },
  DE: {
    label: { ru: "Германия · Голубая карта ЕС", en: "Germany · EU Blue Card" },
    proof: {
      ru: "Это годовая зарплата брутто по трудовому договору / обязательному предложению, а не остаток на счёте. Пониженный порог применим только при выполнении условий категории и требуемом согласовании BA.",
      en: "This is gross annual salary under an employment contract / binding offer, not an account balance. The reduced threshold requires the relevant category conditions and any required BA approval.",
    },
    urls: [
      "https://www.make-it-in-germany.com/en/visa-recognition/visa-types/eu-blue-card",
    ],
  },
  ES: {
    label: { ru: "Испания · Цифровой кочевник", en: "Spain · Digital Nomad" },
    proof: {
      ru: "Регулярные ресурсы: договор, доказательства оплаты и законного доступа к средствам. Расчёт: SMI 1 221 € × 14 выплат / 12; 200% заявителю, 75% первому члену семьи и 25% каждому следующему. Подтвердите применимость у UGE / консульства.",
      en: "Regular resources: contract, payment evidence and lawful access to funds. Calculation: SMI €1,221 × 14 payments / 12; 200% for the applicant, 75% for the first family member and 25% for each additional member. Confirm applicability with UGE / your consulate.",
    },
    urls: [
      "https://www.boe.es/buscar/doc.php?id=BOE-A-2026-3815",
      "https://exteriores.gob.es/Consulados/moscu/es/Comunicacion/Noticias/Paginas/Articulos/20230502_NOT1.aspx",
    ],
  },
  PT: {
    label: { ru: "Португалия · D7", en: "Portugal · D7" },
    proof: {
      ru: "Ориентир регулярных собственных / пассивных средств, не гарантия достаточности одной выписки. Использованы RMMG материковой Португалии 920 € за 2026 год и семейная шкала 100/50/30%. Консульство определяет доказательства дохода, накоплений и жилья. D8 для удалённой работы здесь не рассчитывается.",
      en: "An estimate of regular own/passive resources, not a guarantee that one bank statement is sufficient. Uses mainland Portugal's 2026 RMMG of €920 and the 100/50/30% family scale. Your consulate determines acceptable income, savings and housing evidence. Remote-work D8 is not calculated here.",
    },
    urls: [
      "https://diariodarepublica.pt/dr/detalhe/decreto-lei/139-2025-992879809",
      "https://aima.gov.pt/pt/temas-transversais/meios-de-subsistencia",
    ],
  },
  AE: {
    label: {
      ru: "ОАЭ · Дубай · Удалённая работа",
      en: "UAE · Dubai · Virtual Work",
    },
    proof: {
      ru: "Только Virtual Work: иностранный удалённый работодатель и подтверждение дохода не ниже 3 500 USD в месяц. Сумма за год — эквивалент дохода, не обязательный банковский остаток. Требования freelance-лицензии и семейного спонсорства отличаются и здесь не рассчитываются.",
      en: "Virtual Work only: foreign remote employment and evidence of at least USD3,500 monthly income. The annual figure is an income equivalent, not a required bank balance. Freelance licensing and family sponsorship have different requirements and are not calculated here.",
    },
    urls: [
      "https://www.gdrfad.gov.ae/en/services/f52024e3-b812-11ed-5210-4cd98f768936",
    ],
  },
};
