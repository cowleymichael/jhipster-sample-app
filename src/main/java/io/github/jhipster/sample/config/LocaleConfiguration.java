package io.github.jhipster.sample.config;

import java.util.Locale;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.*;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

@Configuration
public class LocaleConfiguration implements WebMvcConfigurer {

    @Bean
    public LocaleResolver localeResolver() {
        return new CookieLocaleResolver("NG_TRANSLATE_LANG_KEY") {
            // Existing Angular cookies contain a URL-encoded, quoted language tag.
            @Override
            protected Locale parseLocaleValue(String value) {
                return super.parseLocaleValue(value.replace("%22", ""));
            }

            @Override
            protected String toLocaleValue(Locale locale) {
                return "%22" + super.toLocaleValue(locale) + "%22";
            }
        };
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        LocaleChangeInterceptor localeChangeInterceptor = new LocaleChangeInterceptor();
        localeChangeInterceptor.setParamName("language");
        registry.addInterceptor(localeChangeInterceptor);
    }
}
