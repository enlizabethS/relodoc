import { useId, type SelectHTMLAttributes } from "react";
export function Select({
  label,
  error,
  id,
  ...props
}: SelectHTMLAttributes<HTMLSelectElement> & {
  label: string;
  error?: string | undefined;
}) {
  const auto = useId();
  const key = id ?? auto;
  return (
    <label className="field" htmlFor={key}>
      <span id={key + "-label"}>{label}</span>
      <select
        id={key}
        aria-labelledby={key + "-label"}
        aria-invalid={Boolean(error)}
        aria-describedby={error ? key + "-error" : undefined}
        {...props}
      />
      {error && (
        <small id={key + "-error"} className="text-red-700">
          {error}
        </small>
      )}
    </label>
  );
}
