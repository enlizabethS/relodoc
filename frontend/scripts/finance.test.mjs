import { test } from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import ts from "typescript";
const source = fs.readFileSync(
  new URL("../src/lib/finance/calculator.ts", import.meta.url),
  "utf8",
);
const js = ts.transpileModule(source, {
  compilerOptions: {
    target: ts.ScriptTarget.ES2022,
    module: ts.ModuleKind.ES2022,
  },
}).outputText;
const { calculateFinance, parseMoney } = await import(
  "data:text/javascript;base64," + Buffer.from(js).toString("base64")
);
const base = {
  route: "AT",
  age: 23,
  adults: 1,
  children: 0,
  rentCents: 38643,
  insuranceCents: 0,
  reducedBlueCard: false,
};
test("Austria changes threshold exactly on the 24th birthday", () => {
  assert.equal(calculateFinance(base).monthlyCents, 72258);
  assert.equal(calculateFinance({ ...base, age: 24 }).monthlyCents, 130839);
});
test("Austria adds excess housing, actual insurance and child allowance", () => {
  const r = calculateFinance({
    ...base,
    rentCents: 42000,
    insuranceCents: 7800,
    children: 1,
  });
  assert.equal(r.monthlyCents, 103603);
  assert.equal(r.annualCents, 1243236);
});
test("Austria uses the published couple rate rather than doubling the student rate", () => {
  assert.equal(calculateFinance({ ...base, adults: 2 }).monthlyCents, 206412);
});
test("Blue Card is a gross salary criterion with separate standard and reduced thresholds", () => {
  const r = calculateFinance({ ...base, route: "DE" });
  assert.equal(r.basis, "GROSS_SALARY");
  assert.equal(r.annualCents, 5070000);
  assert.equal(
    calculateFinance({ ...base, route: "DE", reducedBlueCard: true })
      .annualCents,
    4593420,
  );
});
test("Spain annualises 14 SMI payments and adds 75% then 25% per dependant", () => {
  assert.equal(calculateFinance({ ...base, route: "ES" }).monthlyCents, 284900);
  assert.equal(
    calculateFinance({ ...base, route: "ES", adults: 2 }).monthlyCents,
    391738,
  );
  assert.equal(
    calculateFinance({ ...base, route: "ES", adults: 2, children: 1 })
      .annualCents,
    5128200,
  );
});
test("Portugal applies the mainland 2026 base and household weights", () => {
  assert.equal(
    calculateFinance({ ...base, route: "PT", adults: 2, children: 1 })
      .monthlyCents,
    165600,
  );
});
test("UAE Virtual Work is income in USD, not a generic freelance account balance", () => {
  assert.deepEqual(calculateFinance({ ...base, route: "AE" }), {
    monthlyCents: 350000,
    annualCents: 4200000,
    currency: "USD",
    basis: "INCOME",
  });
});
test("Money input is exact to cents and invalid values are rejected", () => {
  assert.equal(parseMoney("386,43"), 38643);
  assert.throws(() => parseMoney("2e4"));
  assert.throws(() => parseMoney("10.123"));
  assert.throws(() => calculateFinance({ ...base, adults: 3 }));
  assert.throws(() => calculateFinance({ ...base, age: NaN }));
});
