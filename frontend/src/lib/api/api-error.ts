import type { ProblemDetail } from "@/types/api";
export class ApiError extends Error {
  readonly status: number;
  readonly problem: ProblemDetail;
  constructor(problem: ProblemDetail) {
    super(
      problem.detail ?? problem.title ?? "The request could not be completed.",
    );
    this.name = "ApiError";
    this.status = problem.status;
    this.problem = problem;
  }
  static async from(response: Response): Promise<ApiError> {
    let data: unknown;
    try {
      data = await response.json();
    } catch {
      data = null;
    }
    const { problemSchema } = await import("@/lib/validators");
    const parsed = problemSchema.safeParse(data);
    return new ApiError(
      parsed.success
        ? { ...parsed.data, status: response.status }
        : {
            status: response.status,
            title: "Request failed",
            detail:
              response.status === 401
                ? "Please sign in."
                : "The request could not be completed.",
          },
    );
  }
}
