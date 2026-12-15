package io.github.jhipster.sample.web.rest;

import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.http.server.PathContainer.PathSegment;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.filter.UrlHandlerFilter;
import org.springframework.web.util.ServletRequestPathUtils;

@Controller
public class ClientForwardController {

    private static final String CLIENT_PATH = "/**/{path:[^\\.]*}";
    private static final Set<String> SERVER_PATHS = Set.of(
        "api",
        "management",
        "v3",
        "swagger-ui",
        "h2-console",
        "error",
        "content",
        "i18n",
        "webjars"
    );

    @Bean
    static FilterRegistrationBean<Filter> clientTrailingSlashFilter() {
        // Normalize before dispatch so a more specific controller still wins over the SPA fallback.
        UrlHandlerFilter urls = UrlHandlerFilter.trailingSlashHandler(CLIENT_PATH).wrapRequest().build();
        Filter filter = (request, response, chain) -> {
            if (request instanceof HttpServletRequest http && isClientDirectory(http)) {
                urls.doFilter(request, response, chain);
            } else {
                chain.doFilter(request, response);
            }
        };
        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>(filter);
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);
        return registration;
    }

    private static boolean isClientDirectory(HttpServletRequest request) {
        if (!request.getRequestURI().endsWith("/") || !("GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod()))) {
            return false;
        }
        var path = ServletRequestPathUtils.parse(request).pathWithinApplication().elements();
        return path.size() > 2 && path.get(1) instanceof PathSegment first && !SERVER_PATHS.contains(first.valueToMatch());
    }

    /**
     * Forwards any unmapped paths (except those containing a period) to the client {@code index.html}.
     * @return forward to client {@code index.html}.
     */
    @GetMapping(CLIENT_PATH)
    public String forward() {
        return "forward:/";
    }
}
