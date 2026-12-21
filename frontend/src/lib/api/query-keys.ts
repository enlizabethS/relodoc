export const queryKeys = {
  session: ["session"] as const,
  cases: ["cases"] as const,
  case: (id: string) => ["cases", id] as const,
  documents: ["documents"] as const,
  document: (id: string) => ["documents", id] as const,
  templates: ["templates"] as const,
  template: (id: string, admin: boolean) => ["templates", id, admin] as const,
  dashboard: ["dashboard"] as const,
  notifications: ["notifications"] as const,
};
