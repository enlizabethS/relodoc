import type { LocalizedContent } from "@/lib/i18n/provider";
import type { RequirementKnowledge } from "./knowledge";
import type { UUID, ISODateTime } from "./api";
export interface TemplateItem {
  phase?: number | undefined;
  stepKey?: string | null | undefined;
  localization?: LocalizedContent | undefined;
  stepType?: "ACTION" | "DOCUMENT";
  knowledge?: RequirementKnowledge | undefined;
  title: string;
  instructions: string;
  required: boolean;
  documentRequired: boolean;
  expiryRequired: boolean;
}
export interface TemplateWrite {
  localization?: LocalizedContent | undefined;
  countryCode: string;
  title: string;
  description: string;
  published: boolean;
  archived: boolean;
  items: TemplateItem[];
  version: number | null;
}
export interface TemplateItemView extends TemplateItem {
  id: UUID;
  position: number;
}
export interface RequirementTemplate {
  localization: LocalizedContent;
  id: UUID;
  countryCode: string;
  title: string;
  description: string;
  published: boolean;
  archivedAt: ISODateTime | null;
  version: number | null;
  items: TemplateItemView[];
}
