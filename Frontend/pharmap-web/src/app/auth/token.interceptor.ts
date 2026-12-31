import { HttpContextToken, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, switchMap } from 'rxjs';
import { Auth } from './auth';

/** À mettre à true pour envoyer volontairement une requête sans jeton (page Sécurité). */
export const WITHOUT_TOKEN = new HttpContextToken(() => false);

/** Ajoute le jeton aux appels de l'API Gateway, et à eux seulement. */
export const tokenInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/') || request.context.get(WITHOUT_TOKEN)) return next(request);
  return from(inject(Auth).token()).pipe(
    switchMap((token) => next(token ? request.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : request)),
  );
};
