import { HttpErrorResponse, type HttpInterceptorFn } from '@angular/common/http';
import { catchError, throwError } from 'rxjs';

import { ApiRequestError } from './api-error';

interface ApiErrorBody {
  message?: unknown;
  path?: unknown;
}

function readMessage(error: HttpErrorResponse): string {
  if (error.status === 0) {
    return 'Cannot reach the backend. Check that the API is running.';
  }

  const body = error.error as ApiErrorBody | null | undefined;
  if (body && typeof body.message === 'string' && body.message.trim() !== '') {
    return body.message;
  }

  if (typeof error.message === 'string' && error.message.trim() !== '') {
    return error.message;
  }

  return 'Request failed.';
}

function readPath(error: HttpErrorResponse, requestUrl: string): string | null {
  const body = error.error as ApiErrorBody | null | undefined;
  if (body && typeof body.path === 'string' && body.path.trim() !== '') {
    return body.path;
  }
  return requestUrl;
}

export const apiErrorInterceptor: HttpInterceptorFn = (req, next) =>
  next(req).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse)) {
        return throwError(() => error);
      }

      console.error('API request failed', req.method, req.url, error.status);
      return throwError(() => new ApiRequestError(error.status, readMessage(error), readPath(error, req.url)));
    }),
  );
