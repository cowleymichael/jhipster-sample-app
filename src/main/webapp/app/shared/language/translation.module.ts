import { NgModule } from '@angular/core';
import { TranslateModule, TranslateService, MissingTranslationHandler } from '@ngx-translate/core';
import { provideTranslateHttpLoader } from '@ngx-translate/http-loader';
import { missingTranslationHandler } from 'app/config/translation.config';
import { SessionStorageService } from 'ngx-webstorage';

@NgModule({
  imports: [
    TranslateModule.forRoot({
      loader: provideTranslateHttpLoader({ prefix: 'i18n/', suffix: `.json?_=${I18N_HASH}` }),
      missingTranslationHandler: {
        provide: MissingTranslationHandler,
        useFactory: missingTranslationHandler,
      },
    }),
  ],
})
export class TranslationModule {
  constructor(translateService: TranslateService, sessionStorageService: SessionStorageService) {
    // The HTTP interceptors need TranslateService, so start loading only after Angular has constructed it.
    translateService.setFallbackLang('en');
    // if user have changed language and navigates away from the application and back to the application then use previously choosed language
    const langKey = sessionStorageService.retrieve('locale') ?? 'en';
    translateService.use(langKey);
  }
}
