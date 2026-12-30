import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { CanActivateFn } from '@angular/router';
import { from, switchMap } from 'rxjs';
import { Auth } from './auth';

/** Joint le jeton aux seuls appels de la Gateway. */
export const tokenInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/')) {
    return next(request);
  }
  return from(inject(Auth).token()).pipe(
    switchMap((token) =>
      next(token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request),
    ),
  );
};

/** Pages de saisie : passage par la connexion Keycloak, puis retour à la page demandée. */
export const loginGuard: CanActivateFn = async (_route, state) => {
  const auth = inject(Auth);
  if (await auth.isAuthenticated()) {
    return true;
  }
  await auth.login(state.url);
  return false;
};
