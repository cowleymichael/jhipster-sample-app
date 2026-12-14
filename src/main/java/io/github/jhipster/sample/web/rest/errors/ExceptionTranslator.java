package io.github.jhipster.sample.web.rest.errors;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.env.Environment;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tech.jhipster.config.JHipsterConstants;
import tech.jhipster.web.util.HeaderUtil;

/**
 * Translates exceptions to RFC 7807 responses with the fields the client expects.
 */
@ControllerAdvice
public class ExceptionTranslator extends ResponseEntityExceptionHandler {

    private static final String MESSAGE_KEY = "message";

    @Value("${jhipster.clientApp.name}")
    private String applicationName;

    private final Environment env;

    public ExceptionTranslator(Environment env) {
        this.env = env;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException ex,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        List<FieldErrorVM> fieldErrors = ex
            .getBindingResult()
            .getFieldErrors()
            .stream()
            .map(f ->
                new FieldErrorVM(
                    f.getObjectName().replaceFirst("DTO$", ""),
                    f.getField(),
                    StringUtils.isNotBlank(f.getDefaultMessage()) ? f.getDefaultMessage() : f.getCode()
                )
            )
            .toList();

        ProblemDetail body = ProblemDetail.forStatus(status);
        body.setType(ErrorConstants.CONSTRAINT_VIOLATION_TYPE);
        body.setTitle("Method argument not valid");
        body.setProperty(MESSAGE_KEY, ErrorConstants.ERR_VALIDATION);
        body.setProperty("fieldErrors", fieldErrors);
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, NativeWebRequest request) {
        ProblemDetail body = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        body.setType(ErrorConstants.CONSTRAINT_VIOLATION_TYPE);
        body.setTitle("Constraint Violation");
        body.setProperty(MESSAGE_KEY, ErrorConstants.ERR_VALIDATION);
        body.setProperty(
            "violations",
            ex
                .getConstraintViolations()
                .stream()
                .map(v -> Map.of("field", v.getPropertyPath().toString(), "message", v.getMessage()))
                .toList()
        );
        return createResponseEntity(body, HttpHeaders.EMPTY, HttpStatus.BAD_REQUEST, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleEmailAlreadyUsedException(
        io.github.jhipster.sample.service.EmailAlreadyUsedException ex,
        NativeWebRequest request
    ) {
        return handleBadRequestAlertException(new EmailAlreadyUsedException(), request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleUsernameAlreadyUsedException(
        io.github.jhipster.sample.service.UsernameAlreadyUsedException ex,
        NativeWebRequest request
    ) {
        return handleBadRequestAlertException(new LoginAlreadyUsedException(), request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleInvalidPasswordException(
        io.github.jhipster.sample.service.InvalidPasswordException ex,
        NativeWebRequest request
    ) {
        InvalidPasswordException error = new InvalidPasswordException();
        return createResponseEntity(error.getBody(), error.getHeaders(), error.getStatusCode(), request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleBadRequestAlertException(BadRequestAlertException ex, NativeWebRequest request) {
        HttpHeaders headers = HeaderUtil.createFailureAlert(
            applicationName,
            true,
            ex.getEntityName(),
            ex.getErrorKey(),
            ex.getBody().getTitle()
        );
        return createResponseEntity(ex.getBody(), headers, ex.getStatusCode(), request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleConcurrencyFailure(ConcurrencyFailureException ex, NativeWebRequest request) {
        ProblemDetail body = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        body.setProperty(MESSAGE_KEY, ErrorConstants.ERR_CONCURRENCY_FAILURE);
        return createResponseEntity(body, HttpHeaders.EMPTY, HttpStatus.CONFLICT, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, NativeWebRequest request) {
        return respond(ex, HttpStatus.FORBIDDEN, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleUnauthorized(AuthenticationException ex, NativeWebRequest request) {
        return respond(ex, HttpStatus.UNAUTHORIZED, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleUnhandledException(Exception ex, NativeWebRequest request) {
        ResponseStatus annotation = AnnotatedElementUtils.findMergedAnnotation(ex.getClass(), ResponseStatus.class);
        if (annotation != null) {
            ProblemDetail body = ProblemDetail.forStatus(annotation.code());
            if (StringUtils.isNotBlank(annotation.reason())) {
                body.setTitle(annotation.reason());
            }
            return createResponseEntity(body, HttpHeaders.EMPTY, annotation.code(), request);
        }
        return respond(ex, HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpRequestMethodNotSupported(
        HttpRequestMethodNotSupportedException ex,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        var body = ProblemDetail.forStatusAndDetail(status, "Request method '" + ex.getMethod() + "' not supported");
        return handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
        Exception ex,
        Object body,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        if (ex instanceof HttpMessageConversionException) {
            body = ProblemDetail.forStatusAndDetail(status, safeDetail(ex));
        }
        return super.handleExceptionInternal(ex, body, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (!(body instanceof ProblemDetail problem)) {
            return super.createResponseEntity(body, headers, status, request);
        }
        if (URI.create("about:blank").equals(problem.getType())) {
            problem.setType(ErrorConstants.DEFAULT_TYPE);
        }
        if (request instanceof NativeWebRequest nativeRequest) {
            HttpServletRequest servletRequest = nativeRequest.getNativeRequest(HttpServletRequest.class);
            if (servletRequest != null) {
                problem.setProperty("path", servletRequest.getRequestURI());
            }
        }
        if (problem.getProperties() == null || !problem.getProperties().containsKey(MESSAGE_KEY)) {
            problem.setProperty(MESSAGE_KEY, "error.http." + status.value());
        }
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return super.createResponseEntity(problem, responseHeaders, status, request);
    }

    private ResponseEntity<Object> respond(Exception ex, HttpStatus status, NativeWebRequest request) {
        ProblemDetail body = ProblemDetail.forStatusAndDetail(status, safeDetail(ex));
        return createResponseEntity(body, HttpHeaders.EMPTY, status, request);
    }

    private String safeDetail(Exception ex) {
        if (env.matchesProfiles(JHipsterConstants.SPRING_PROFILE_PRODUCTION)) {
            if (ex instanceof HttpMessageConversionException) {
                return "Unable to convert http message";
            }
            if (ex instanceof DataAccessException) {
                return "Failure during data access";
            }
            if (StringUtils.containsAny(ex.getMessage(), "org.", "java.", "net.", "javax.", "jakarta.", "com.", "io.", "de.")) {
                return "Unexpected runtime exception";
            }
        }
        return ex.getMessage();
    }
}
