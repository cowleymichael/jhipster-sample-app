package io.github.jhipster.sample.web.rest.errors;

import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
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

/** Translates server exceptions into the problem details expected by the frontend. */
@ControllerAdvice
public class ExceptionTranslator extends ResponseEntityExceptionHandler {

    @Value("${jhipster.clientApp.name}")
    private String applicationName;

    private final Environment env;

    public ExceptionTranslator(Environment env) {
        this.env = env;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
        MethodArgumentNotValidException error,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        List<FieldErrorVM> fields = error
            .getBindingResult()
            .getFieldErrors()
            .stream()
            .map(field ->
                new FieldErrorVM(
                    field.getObjectName().replaceFirst("DTO$", ""),
                    field.getField(),
                    StringUtils.defaultIfBlank(field.getDefaultMessage(), field.getCode())
                )
            )
            .toList();
        ProblemDetail problem = ProblemDetail.forStatus(status);
        problem.setType(ErrorConstants.CONSTRAINT_VIOLATION_TYPE);
        problem.setTitle("Method argument not valid");
        problem.setProperty("message", ErrorConstants.ERR_VALIDATION);
        problem.setProperty("fieldErrors", fields);
        return handleExceptionInternal(error, problem, headers, status, request);
    }

    @ExceptionHandler(io.github.jhipster.sample.service.EmailAlreadyUsedException.class)
    ResponseEntity<Object> handleEmailAlreadyUsed(NativeWebRequest request) {
        return handleBadRequestAlert(new EmailAlreadyUsedException(), request);
    }

    @ExceptionHandler(io.github.jhipster.sample.service.UsernameAlreadyUsedException.class)
    ResponseEntity<Object> handleUsernameAlreadyUsed(NativeWebRequest request) {
        return handleBadRequestAlert(new LoginAlreadyUsedException(), request);
    }

    @ExceptionHandler(io.github.jhipster.sample.service.InvalidPasswordException.class)
    ResponseEntity<Object> handleInvalidPassword(NativeWebRequest request) {
        InvalidPasswordException error = new InvalidPasswordException();
        return handleExceptionInternal(error, error.getBody(), HttpHeaders.EMPTY, error.getStatusCode(), request);
    }

    @ExceptionHandler(BadRequestAlertException.class)
    ResponseEntity<Object> handleBadRequestAlert(BadRequestAlertException error, NativeWebRequest request) {
        HttpHeaders headers = HeaderUtil.createFailureAlert(
            applicationName,
            true,
            error.getEntityName(),
            error.getErrorKey(),
            error.getReason()
        );
        return handleExceptionInternal(error, error.getBody(), headers, error.getStatusCode(), request);
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    ResponseEntity<Object> handleConcurrencyFailure(ConcurrencyFailureException error, NativeWebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problem.setProperty("message", ErrorConstants.ERR_CONCURRENCY_FAILURE);
        return handleExceptionInternal(error, problem, HttpHeaders.EMPTY, HttpStatus.CONFLICT, request);
    }

    @ExceptionHandler({ AuthenticationException.class, AccessDeniedException.class })
    ResponseEntity<Object> handleSecurityException(RuntimeException error, NativeWebRequest request) {
        HttpStatus status = error instanceof AuthenticationException ? HttpStatus.UNAUTHORIZED : HttpStatus.FORBIDDEN;
        return handleExceptionInternal(
            error,
            ProblemDetail.forStatusAndDetail(status, error.getMessage()),
            HttpHeaders.EMPTY,
            status,
            request
        );
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpectedException(Exception error, NativeWebRequest request) {
        ResponseStatus annotation = AnnotatedElementUtils.findMergedAnnotation(error.getClass(), ResponseStatus.class);
        HttpStatus status = annotation == null ? HttpStatus.INTERNAL_SERVER_ERROR : annotation.code();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, error.getMessage());
        if (annotation != null && StringUtils.isNotBlank(annotation.reason())) {
            problem.setTitle(annotation.reason());
        }
        return handleExceptionInternal(error, problem, HttpHeaders.EMPTY, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
        Exception error,
        Object body,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        if (body == null && error instanceof org.springframework.web.ErrorResponse response) {
            body = response.getBody();
        }
        ProblemDetail problem = body instanceof ProblemDetail details ? details : ProblemDetail.forStatus(status);
        if (error instanceof HttpRequestMethodNotSupportedException unsupported) {
            problem.setDetail("Request method '" + unsupported.getMethod() + "' not supported");
        }
        if (URI.create("about:blank").equals(problem.getType())) {
            problem.setType(ErrorConstants.DEFAULT_TYPE);
        }
        if (problem.getProperties() == null || !problem.getProperties().containsKey("message")) {
            problem.setProperty("message", "error.http." + status.value());
        }
        if (request instanceof NativeWebRequest nativeRequest) {
            HttpServletRequest servletRequest = nativeRequest.getNativeRequest(HttpServletRequest.class);
            problem.setProperty("path", servletRequest == null ? "" : servletRequest.getRequestURI());
        }
        if (env.acceptsProfiles(Profiles.of(JHipsterConstants.SPRING_PROFILE_PRODUCTION))) {
            if (error instanceof HttpMessageConversionException) {
                problem.setDetail("Unable to convert http message");
            } else if (error instanceof DataAccessException) {
                problem.setDetail("Failure during data access");
            } else if (StringUtils.containsAny(problem.getDetail(), "org.", "java.", "net.", "javax.", "jakarta.", "com.", "io.", "de.")) {
                problem.setDetail("Unexpected runtime exception");
            }
        }
        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        return super.handleExceptionInternal(error, problem, responseHeaders, status, request);
    }
}
