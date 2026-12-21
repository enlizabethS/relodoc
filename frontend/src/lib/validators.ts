import { z } from "zod";
export const roleSchema = z.enum(["USER", "ADMIN"]);
export const userSchema = z.object({
  id: z.uuid(),
  email: z.string(),
  displayName: z.string(),
  role: roleSchema,
  createdAt: z.iso.datetime(),
  demo: z.boolean().default(false),
  demoExpiresAt: z.iso.datetime().nullable().default(null),
});
const password = z
  .string()
  .min(1, "Enter your password.")
  .max(72)
  .refine(
    (s) => s.trim().length > 0 && new TextEncoder().encode(s).length <= 72,
    "Password must fit within 72 UTF-8 bytes.",
  );
export const loginSchema = z
  .object({
    email: z.string().trim().toLowerCase().pipe(z.email().max(254)),
    password,
  })
  .strict();
export const registerSchema = loginSchema
  .extend({
    password: password.refine(
      (s) => s.length >= 12,
      "Use at least 12 characters.",
    ),
    displayName: z.string().trim().min(1).max(100),
  })
  .strict();
export const errorCodeSchema = z.enum([
  "INVALID_REQUEST",
  "INVALID_CREDENTIALS",
  "INVALID_TOKEN",
  "TOKEN_REUSED",
  "AUTHENTICATION_REQUIRED",
  "ACCESS_DENIED",
  "CSRF_REJECTED",
  "EMAIL_IN_USE",
  "RESOURCE_NOT_FOUND",
  "CONFLICT",
  "FILE_TOO_LARGE",
  "UNSUPPORTED_FILE",
  "INTERNAL_ERROR",
]);
export const problemSchema = z.object({
  type: z.string().optional(),
  title: z.string().optional(),
  status: z.number().int(),
  detail: z.string().optional(),
  instance: z.string().optional(),
  code: errorCodeSchema.optional(),
  fieldErrors: z
    .array(z.object({ field: z.string(), message: z.string().nullable() }))
    .optional(),
});
export const intakeSchema = z
  .object({
    location: z.enum(["DESTINATION", "CONSULAR"]),
    hasHousing: z.boolean(),
    hasInsurance: z.boolean(),
    hasFunding: z.boolean(),
  })
  .strict();
const localizedTextSchema = z.object({
  title: z.string().max(160),
  body: z.string().max(4000),
  note: z.string().max(2000),
});
const localizationSchema = z.object({
  ru: localizedTextSchema,
  en: localizedTextSchema,
});
export const caseCreateSchema = z
  .object({
    templateId: z.uuid(),
    title: z.string().trim().min(1).max(160),
    intake: intakeSchema,
  })
  .strict();
export const caseUpdateSchema = z
  .object({
    targetSubmissionDate: z.iso.date().nullable().optional(),
    plannedSubmissionOn: z.iso.date().nullable().optional(),
    title: z.string().trim().min(1).max(160),
    status: z.enum(["ACTIVE", "ARCHIVED"]),
    version: z.number().int().nonnegative(),
  })
  .strict();
export const checklistUpdateSchema = z
  .object({ completed: z.boolean(), version: z.number().int().nonnegative() })
  .strict();
export const knowledgeSchema = z
  .object({
    sourceUrl: z
      .url()
      .refine(
        (v) => new URL(v).protocol === "https:",
        "Use an HTTPS official source.",
      )
      .nullable(),
    verifiedOn: z.iso.date().nullable(),
    validityDays: z.number().int().min(1).max(3650).nullable(),
    validityMonths: z.number().int().min(1).max(120).nullable(),
    validityNote: z.string().max(2000),
    dependsOnPositions: z.array(z.number().int().positive()).max(100),
  })
  .refine(
    (k) => !k.validityDays || !k.validityMonths,
    "Choose days or calendar months, not both.",
  );
export const templateItemSchema = z
  .object({
    title: z.string().trim().min(1).max(160),
    instructions: z.string().max(4000),
    required: z.boolean(),
    documentRequired: z.boolean(),
    expiryRequired: z.boolean(),
    knowledge: knowledgeSchema.optional(),
    phase: z.number().int().min(1).max(4).optional(),
    stepKey: z
      .string()
      .regex(/^[A-Z_]{1,40}$/)
      .nullable()
      .optional(),
    localization: localizationSchema.optional(),
  })
  .refine(
    (i) => !i.expiryRequired || i.documentRequired,
    "Expiry requires a document.",
  );
export const templateWriteSchema = z
  .object({
    localization: localizationSchema.optional(),
    countryCode: z.string().regex(/^[A-Z]{2}$/),
    title: z.string().trim().min(1).max(160),
    description: z.string().max(4000),
    published: z.boolean(),
    archived: z.boolean(),
    items: z.array(templateItemSchema).min(1).max(100),
    version: z.number().int().nonnegative().nullable(),
  })
  .strict()
  .refine(
    (t) => !t.published || (!t.archived && t.items.some((i) => i.required)),
    "A published template needs a required step and cannot be archived.",
  );
export const reviewSchema = z
  .object({
    decision: z.enum(["APPROVED", "REJECTED"]),
    comment: z.string().max(2000).nullable(),
    version: z.number().int().nonnegative(),
  })
  .strict()
  .refine(
    (r) => r.decision !== "REJECTED" || Boolean(r.comment?.trim()),
    "Explain why the document was rejected.",
  );
export function validateFile(file: File): string | null {
  if (file.size === 0) return "Choose a non-empty file.";
  if (file.size > 10 * 1024 * 1024) return "The maximum file size is 10 MiB.";
  if (!["application/pdf", "image/jpeg", "image/png"].includes(file.type))
    return "Choose a PDF, JPEG or PNG file.";
  return null;
}
export function safeNext(value: string | null): string {
  if (
    !value ||
    !value.startsWith("/") ||
    value.startsWith("//") ||
    /[\\\r\n]/.test(value)
  )
    return "/";
  const url = new URL(value, "https://relodoc.invalid");
  return url.origin === "https://relodoc.invalid"
    ? url.pathname + url.search
    : "/";
}
