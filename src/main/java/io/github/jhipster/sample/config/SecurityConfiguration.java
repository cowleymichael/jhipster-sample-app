package io.github.jhipster.sample.config;

import static org.springframework.security.web.util.matcher.AntPathRequestMatcher.antMatcher;

import io.github.jhipster.sample.security.*;
import io.github.jhipster.sample.security.jwt.*;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;
import tech.jhipster.config.JHipsterProperties;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true)
public class SecurityConfiguration {

    private final JHipsterProperties jHipsterProperties;

    private final TokenProvider tokenProvider;

    private final CorsFilter corsFilter;
    private final HandlerExceptionResolver exceptionResolver;

    public SecurityConfiguration(
        TokenProvider tokenProvider,
        CorsFilter corsFilter,
        JHipsterProperties jHipsterProperties,
        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver
    ) {
        this.tokenProvider = tokenProvider;
        this.corsFilter = corsFilter;
        this.exceptionResolver = exceptionResolver;
        this.jHipsterProperties = jHipsterProperties;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        return http
            .csrf(AbstractHttpConfigurer::disable)
            .addFilterBefore(corsFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(new JWTFilter(tokenProvider), UsernamePasswordAuthenticationFilter.class)
            .exceptionHandling(exceptions ->
                exceptions
                    .authenticationEntryPoint((request, response, error) ->
                        exceptionResolver.resolveException(request, response, null, error)
                    )
                    .accessDeniedHandler((request, response, error) -> exceptionResolver.resolveException(request, response, null, error))
            )
            .headers(headers ->
                headers
                    .contentSecurityPolicy(csp -> csp.policyDirectives(jHipsterProperties.getSecurity().getContentSecurityPolicy()))
                    .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                    .permissionsPolicyHeader(permissions ->
                        permissions.policy(
                            "camera=(), fullscreen=(self), geolocation=(), gyroscope=(), magnetometer=(), microphone=(), midi=(), payment=(), sync-xhr=()"
                        )
                    )
                    .frameOptions(frame -> frame.sameOrigin())
            )
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth ->
                auth
                    .requestMatchers(antMatcher(HttpMethod.OPTIONS, "/**"))
                    .permitAll()
                    .requestMatchers(
                        antMatcher("/app/**/*.{js,html}"),
                        antMatcher("/i18n/**"),
                        antMatcher("/content/**"),
                        antMatcher("/swagger-ui/**"),
                        antMatcher("/test/**"),
                        antMatcher("/h2-console/**"),
                        antMatcher("/api/authenticate"),
                        antMatcher("/api/register"),
                        antMatcher("/api/activate"),
                        antMatcher("/api/account/reset-password/init"),
                        antMatcher("/api/account/reset-password/finish")
                    )
                    .permitAll()
                    .requestMatchers(antMatcher("/api/admin/**"))
                    .hasAuthority(AuthoritiesConstants.ADMIN)
                    .requestMatchers(antMatcher("/api/**"))
                    .authenticated()
                    .requestMatchers(
                        antMatcher("/management/health"),
                        antMatcher("/management/health/**"),
                        antMatcher("/management/info"),
                        antMatcher("/management/prometheus")
                    )
                    .permitAll()
                    .requestMatchers(antMatcher("/management/**"))
                    .hasAuthority(AuthoritiesConstants.ADMIN)
                    .anyRequest()
                    .permitAll()
            )
            .httpBasic(Customizer.withDefaults())
            .build();
    }
}
