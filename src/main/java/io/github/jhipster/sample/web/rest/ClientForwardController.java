package io.github.jhipster.sample.web.rest;

import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.List;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcRegistrations;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.PathContainer.PathSegment;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.servlet.mvc.condition.AbstractRequestCondition;
import org.springframework.web.servlet.mvc.condition.RequestCondition;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

@Controller
public class ClientForwardController {

    /**
     * Forwards any unmapped paths (except those containing a period) to the client {@code index.html}.
     * @return forward to client {@code index.html}.
     */
    @GetMapping("/{*path}")
    public String forward() {
        return "forward:/";
    }

    @Configuration(proxyBeanMethods = false)
    static class ClientForwardMappingConfiguration {

        @Bean
        WebMvcRegistrations clientForwardMvcRegistrations() {
            return new WebMvcRegistrations() {
                @Override
                public RequestMappingHandlerMapping getRequestMappingHandlerMapping() {
                    return new ClientForwardHandlerMapping();
                }
            };
        }
    }

    static class ClientForwardHandlerMapping extends RequestMappingHandlerMapping {

        @Override
        protected RequestCondition<?> getCustomMethodCondition(Method method) {
            return method.getDeclaringClass() == ClientForwardController.class && method.getName().equals("forward")
                ? new ClientRouteCondition()
                : null;
        }
    }

    private static class ClientRouteCondition extends AbstractRequestCondition<ClientRouteCondition> {

        @Override
        protected Collection<?> getContent() {
            return List.of("extensionless client route");
        }

        @Override
        protected String getToStringInfix() {
            return "";
        }

        @Override
        public ClientRouteCondition combine(ClientRouteCondition other) {
            return this;
        }

        @Override
        public ClientRouteCondition getMatchingCondition(HttpServletRequest request) {
            // A parsed catch-all must be terminal; test the final segment separately so assets aren't shadowed.
            var elements = ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication().elements();
            for (var element : elements.reversed()) {
                if (element instanceof PathSegment segment) {
                    return segment.valueToMatch().contains(".") ? null : this;
                }
            }
            return null;
        }

        @Override
        public int compareTo(ClientRouteCondition other, HttpServletRequest request) {
            return 0;
        }
    }
}
