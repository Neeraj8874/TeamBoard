import type { FieldValues, Path, UseFormSetError } from 'react-hook-form';
import { ApiError, messageOf } from '../api/problem';
import { Alert } from './Alert';

/** The error of a failed submission, if any, as an announced alert. */
export function FormError({ error }: { error: unknown }) {
  if (!error) {
    return null;
  }
  return <Alert tone="error">{messageOf(error)}</Alert>;
}

/** Copies the server's per-field validation errors onto the form's fields. */
export function applyFieldErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
): void {
  if (error instanceof ApiError) {
    error.fieldErrors.forEach((violation) => {
      setError(violation.field as Path<T>, { message: violation.message });
    });
  }
}
