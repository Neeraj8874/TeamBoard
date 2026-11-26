const PROBLEM_TYPE_PREFIX = 'urn:teamboard:problem:';

export interface FieldViolation {
  field: string;
  message: string;
}

/**
 * An RFC 7807 problem from the API. `code` is the stable suffix of `type`
 * (`urn:teamboard:problem:<code>`), which the UI branches on, never on the human-readable text.
 */
export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly fieldErrors: FieldViolation[];
  readonly retryAfterSeconds: number | null;

  constructor(
    status: number,
    code: string,
    detail: string,
    fieldErrors: FieldViolation[] = [],
    retryAfterSeconds: number | null = null,
  ) {
    super(detail);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
    this.retryAfterSeconds = retryAfterSeconds;
  }

  is(code: string): boolean {
    return this.code === code;
  }
}

interface ProblemBody {
  type?: unknown;
  detail?: unknown;
  title?: unknown;
  errors?: unknown;
}

function isFieldViolation(value: unknown): value is FieldViolation {
  return (
    typeof value === 'object' &&
    value !== null &&
    typeof (value as FieldViolation).field === 'string' &&
    typeof (value as FieldViolation).message === 'string'
  );
}

/** Builds an ApiError from a failed response, whatever its body. */
export async function toApiError(response: Response): Promise<ApiError> {
  let body: ProblemBody = {};
  try {
    body = (await response.json()) as ProblemBody;
  } catch {
    // Not JSON (e.g. a proxy error page): fall back to the status alone.
  }
  const type = typeof body.type === 'string' ? body.type : '';
  const code = type.startsWith(PROBLEM_TYPE_PREFIX)
    ? type.slice(PROBLEM_TYPE_PREFIX.length)
    : `http-${response.status}`;
  const detail =
    typeof body.detail === 'string'
      ? body.detail
      : typeof body.title === 'string'
        ? body.title
        : `Request failed (${response.status})`;
  const fieldErrors = Array.isArray(body.errors) ? body.errors.filter(isFieldViolation) : [];
  const retryAfter = Number(response.headers.get('Retry-After'));
  return new ApiError(
    response.status,
    code,
    detail,
    fieldErrors,
    Number.isFinite(retryAfter) && retryAfter > 0 ? retryAfter : null,
  );
}

/** A user-facing message for any thrown value. */
export function messageOf(error: unknown): string {
  if (error instanceof ApiError) {
    if (error.status === 429 && error.retryAfterSeconds !== null) {
      return `Too many attempts. Try again in ${error.retryAfterSeconds} seconds.`;
    }
    return error.message;
  }
  return 'Something went wrong. Please try again.';
}
