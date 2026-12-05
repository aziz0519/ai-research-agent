export class ApiRequestError extends Error {
  readonly status: number;
  readonly path: string | null;

  constructor(status: number, message: string, path?: string | null) {
    super(message);
    this.name = 'ApiRequestError';
    this.status = status;
    this.path = path ?? null;
  }
}

export function errorMessage(error: unknown, fallback = 'Request failed.'): string {
  if (error instanceof ApiRequestError && error.message.trim() !== '') {
    return error.message;
  }
  if (error instanceof Error && error.message.trim() !== '') {
    return error.message;
  }
  return fallback;
}

export function toRequestError(error: unknown): ApiRequestError {
  if (error instanceof ApiRequestError) {
    return error;
  }
  if (error instanceof Error && error.message.trim() !== '') {
    return new ApiRequestError(0, error.message);
  }
  return new ApiRequestError(0, 'Request failed.');
}
