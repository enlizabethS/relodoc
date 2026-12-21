"use client";
import { useState } from "react";
import { useI18n } from "@/lib/i18n/provider";
import { useWorkspaceActions } from "@/hooks/useCaseWorkspace";
import type { CaseWorkspace, MemberRole } from "@/types/workspace";
import { Input } from "@/components/ui/Input";
import { Button } from "@/components/ui/Button";
import { Alert, errorMessage, useToast } from "@/components/ui/Alert";
import { Dialog } from "@/components/ui/Dialog";
export function FamilySettings({
  caseId,
  workspace,
  archived,
}: {
  caseId: string;
  workspace: CaseWorkspace;
  archived: boolean;
}) {
  const { t, locale } = useI18n();
  const { add, remove, dates } = useWorkspaceActions(caseId);
  const toast = useToast();
  const [name, setName] = useState("");
  const [role, setRole] = useState<MemberRole>("SPOUSE");
  const [error, setError] = useState<string | null>(null);
  const [removing, setRemoving] = useState<string | null>(null);
  const [arrival, setArrival] = useState(workspace.plannedArrivalDate ?? "");
  const [move, setMove] = useState(workspace.plannedMoveInDate ?? "");
  const [editing, setEditing] = useState(false);
  return (
    <section className="my-6 grid gap-5 rounded-2xl border bg-white p-5">
      <h2 className="text-xl font-semibold">
        {t("Family and travel settings")}
      </h2>
      <p className="text-sm text-slate-600">
        {t(
          "Family documents are preparation requirements, not a guarantee of eligibility. Check whether this route permits your family situation.",
        )}
      </p>
      <ul className="grid gap-3">
        {workspace.members.map((m) => (
          <li
            className="flex flex-wrap items-center justify-between gap-3 rounded-xl bg-slate-50 p-3"
            key={m.id}
          >
            <span className="min-w-0 break-words">
              {t(m.displayName)} · {t(m.role)}{" "}
              {m.removedAt && t("Removed · history retained")}
            </span>
            {m.role !== "PRIMARY" && !m.removedAt && !archived && (
              <Button
                variant="secondary"
                disabled={remove.isPending}
                onClick={() => setRemoving(m.id)}
              >
                {t("Remove family member")}
              </Button>
            )}
          </li>
        ))}
      </ul>
      {!archived && (
        <form
          className="grid gap-3 sm:grid-cols-3"
          onSubmit={async (e) => {
            e.preventDefault();
            setError(null);
            try {
              await add.mutateAsync({ role, displayName: name.trim() });
              setName("");
              toast(t("Family member added. Dependent steps generated."));
            } catch (e) {
              setError(errorMessage(e, locale));
            }
          }}
        >
          <Input
            label={t("Member name")}
            value={name}
            onChange={(e) => setName(e.target.value)}
            maxLength={100}
            required
          />
          <label className="grid gap-2 text-sm">
            {t("Relationship")}
            <select
              aria-label={t("Relationship")}
              className="rounded-xl border p-3"
              value={role}
              onChange={(e) => setRole(e.target.value as MemberRole)}
            >
              <option value="SPOUSE">{t("SPOUSE")}</option>
              <option value="CHILD">{t("CHILD")}</option>
            </select>
          </label>
          <Button
            className="self-end"
            type="submit"
            disabled={add.isPending || !name.trim()}
          >
            {t("Add family member")}
          </Button>
        </form>
      )}
      <p className="text-xs text-slate-500">
        {t(
          "Removing a member makes their steps optional and retains files and review history. Retained steps are read-only in this view; the existing owner document library still manages retained files.",
        )}
      </p>
      <Button
        variant="secondary"
        disabled={archived}
        onClick={() => {
          setArrival(workspace.plannedArrivalDate ?? "");
          setMove(workspace.plannedMoveInDate ?? "");
          setEditing(true);
          setError(null);
        }}
      >
        {t("Set arrival and move-in dates")}
      </Button>
      {editing && (
        <Dialog
          title={t("Set arrival and move-in dates")}
          onClose={() => {
            if (!dates.isPending) setEditing(false);
          }}
        >
          <form
            className="grid gap-4"
            onSubmit={async (e) => {
              e.preventDefault();
              if (workspace.version === null) return;
              setError(null);
              try {
                await dates.mutateAsync({
                  version: workspace.version,
                  plannedArrivalDate: arrival || null,
                  plannedMoveInDate: move || null,
                });
                setEditing(false);
                toast(t("Travel dates saved."));
              } catch (e) {
                setError(errorMessage(e, locale));
              }
            }}
          >
            <Input
              type="date"
              label={t("Planned arrival / entry date")}
              value={arrival}
              onChange={(e) => setArrival(e.target.value)}
            />
            <Input
              type="date"
              label={t("Planned move-in date (optional)")}
              value={move}
              onChange={(e) => setMove(e.target.value)}
            />
            <p className="text-sm text-slate-600">
              {t(
                "Leave move-in blank to plan from arrival. Registration is legally tied to taking up accommodation.",
              )}
            </p>
            {error && <Alert>{error}</Alert>}
            <Button
              type="submit"
              disabled={dates.isPending || workspace.version === null}
            >
              {t("Save travel dates")}
            </Button>
          </form>
        </Dialog>
      )}
      {removing && (
        <Dialog
          title={t("Remove family member")}
          onClose={() => {
            if (!remove.isPending) setRemoving(null);
          }}
        >
          <p className="mb-4">
            {t(
              "Keep their files and comments as optional history? This member will leave the active family profile.",
            )}
          </p>
          {error && <Alert>{error}</Alert>}
          <Button
            disabled={remove.isPending}
            onClick={async () => {
              setError(null);
              try {
                await remove.mutateAsync(removing);
                setRemoving(null);
                toast(t("Member removed. History retained."));
              } catch (e) {
                setError(errorMessage(e, locale));
              }
            }}
          >
            {t("Confirm removal")}
          </Button>
        </Dialog>
      )}
      {error && !editing && !removing && <Alert>{error}</Alert>}
    </section>
  );
}
