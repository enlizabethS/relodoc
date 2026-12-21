import { useId, type TextareaHTMLAttributes } from "react";
export function Textarea({
  label,
  error,
  id,
  ...props
}: TextareaHTMLAttributes<HTMLTextAreaElement> & {
  label: string;
  error?: string | undefined;
}) {
  const auto = useId();
  const key = id ?? auto;
  return (
    <label className="field" htmlFor={key}>
      <span id={key + "-label"}>{label}</span>
      <textarea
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
