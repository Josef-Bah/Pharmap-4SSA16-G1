import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideHttpClient, withFetch } from '@angular/common/http';
import { provideRouter, withHashLocation } from '@angular/router';
import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // adresses /#/patient : la page se recharge sans configuration côté serveur (front servi par la gateway)
    provideRouter(routes, withHashLocation()),
    provideHttpClient(withFetch()),
  ],
};
