package io.github.jhipster.sample.web.rest;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcRegistrations;
import org.springframework.context.annotation.Bean;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

@Controller
public class ClientForwardController {

    private static final String SPA_FORWARD = "clientForward";

    /**
     * Forwards any unmapped paths (except those containing a period) to the client {@code index.html}.
     * @return forward to client {@code index.html}.
     */
    @GetMapping(value = "/{*path}", name = SPA_FORWARD)
    public String forward() {
        return "forward:/";
    }

    @Bean
    WebMvcRegistrations clientForwardWebMvcRegistrations() {
        return new WebMvcRegistrations() {
            @Override
            public RequestMappingHandlerMapping getRequestMappingHandlerMapping() {
                return new ClientForwardHandlerMapping();
            }
        };
    }

    static class ClientForwardHandlerMapping extends RequestMappingHandlerMapping {

        @Override
        protected RequestMappingInfo getMatchingMapping(RequestMappingInfo mapping, HttpServletRequest request) {
            if (SPA_FORWARD.equals(mapping.getName())) {
                String path = ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication().value();
                if (path.length() <= 1 || path.substring(path.lastIndexOf('/') + 1).contains(".")) {
                    return null;
                }
            }
            return super.getMatchingMapping(mapping, request);
        }
    }
}
