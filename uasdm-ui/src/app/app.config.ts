///
///
///

import { ApplicationConfig, inject, provideAppInitializer } from '@angular/core';
import { provideRouter } from '@angular/router';
import { routes } from './app.routes';
import { APP_BASE_HREF, HashLocationStrategy, LocationStrategy, PlatformLocation } from '@angular/common';
import { HTTP_INTERCEPTORS, withInterceptorsFromDi } from '@angular/common/http';
import { HttpErrorInterceptor } from '@core/service/http-error.interceptor';
import { ConfigurationService } from '@core/service/configuration.service';
import { provideHttpClient } from '@angular/common/http';
import { provideAnimations } from '@angular/platform-browser/animations';
import { provideAnimationsAsync } from '@angular/platform-browser/animations/async';
import { providePrimeNG } from 'primeng/config';
import Aura from '@primeuix/themes/aura';

import { sessionReducer } from './state/session.state';
import { provideStore } from '@ngrx/store';
import { provideMarkdown } from 'ngx-markdown';
import { mapReducer } from './state/map.state';


export const appConfig: ApplicationConfig = {
  providers: [
    {
      provide: APP_BASE_HREF,
      useFactory: (s: PlatformLocation) => s.getBaseHrefFromDOM(),
      deps: [PlatformLocation]
    },
    provideAnimationsAsync(),
    provideAnimations(),
    provideMarkdown(),
    provideHttpClient(withInterceptorsFromDi()),
    {
      provide: HTTP_INTERCEPTORS,
      useClass: HttpErrorInterceptor,
      multi: true
    },
    ConfigurationService,
    provideAppInitializer(() => {
      const service = inject(ConfigurationService);
      return service.load();
    }),
    provideRouter(routes),
    { provide: LocationStrategy, useClass: HashLocationStrategy },
    providePrimeNG({
      theme: {
        preset: Aura,
        options: {
          darkModeSelector: false || 'none'
        }
      }
    }),
    provideStore({
      session: sessionReducer,
      map: mapReducer
    }),
    // ngx-bootstrap (v21+) services are providedIn: 'root'; no forRoot() needed
  ]
};