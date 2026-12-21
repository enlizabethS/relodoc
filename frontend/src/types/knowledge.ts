export interface RequirementKnowledge {
  sourceUrl: string | null;
  verifiedOn: string | null;
  validityDays: number | null;
  validityMonths: number | null;
  validityNote: string;
  dependsOnPositions: number[];
}
export const emptyKnowledge: RequirementKnowledge = {
  sourceUrl: null,
  verifiedOn: null,
  validityDays: null,
  validityMonths: null,
  validityNote: "",
  dependsOnPositions: [],
};
export function estimatedExpiry(
  issued: string,
  k: RequirementKnowledge,
): string {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(issued)) return "";
  const [year, month, day] = issued.split("-").map(Number);
  if (year === undefined || month === undefined || day === undefined) return "";
  let d = new Date(Date.UTC(year, month - 1, day));
  if (k.validityDays) d.setUTCDate(d.getUTCDate() + k.validityDays);
  else if (k.validityMonths) {
    const start = new Date(Date.UTC(year, month - 1 + k.validityMonths, 1));
    const last = new Date(
      Date.UTC(start.getUTCFullYear(), start.getUTCMonth() + 1, 0),
    ).getUTCDate();
    d = new Date(
      Date.UTC(
        start.getUTCFullYear(),
        start.getUTCMonth(),
        Math.min(day, last),
      ),
    );
  } else return "";
  return d.toISOString().slice(0, 10);
}
