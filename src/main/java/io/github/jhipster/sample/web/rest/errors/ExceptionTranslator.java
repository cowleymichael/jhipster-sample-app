package io.github.jhipster.sample.web.rest.errors;

import jakarta.validation.ConstraintViolationException;
import java.util.List;
import java.util.Map;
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
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageConversionException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tech.jhipster.config.JHipsterConstants;
import tech.jhipster.web.util.HeaderUtil;

@RestControllerAdvice
public class ExceptionTranslator extends ResponseEntityExceptionHandler {

    private static final String MESSAGE_KEY = "message";

    private final String applicationName;
    private final Environment env;

    public ExceptionTranslator(@Value("${jhipster.clientApp.name}") String applicationName, Environment env) {
        this.applicationName = applicationName;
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
        ProblemDetail problem = validationProblem();
        problem.setTitle("Method argument not valid");
        problem.setProperty("fieldErrors", fieldErrors);
        return response(problem, headers, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
        ProblemDetail problem = validationProblem();
        problem.setTitle("Constraint Violation");
        problem.setProperty(
            "violations",
            ex
                .getConstraintViolations()
                .stream()
                .map(v -> Map.of("field", v.getPropertyPath().toString(), "message", v.getMessage()))
                .toList()
        );
        return response(problem, HttpHeaders.EMPTY, request);
    }

    private ProblemDetail validationProblem() {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setType(ErrorConstants.CONSTRAINT_VIOLATION_TYPE);
        problem.setProperty(MESSAGE_KEY, ErrorConstants.ERR_VALIDATION);
        return problem;
    }

    @ExceptionHandler(io.github.jhipster.sample.service.EmailAlreadyUsedException.class)
    public ResponseEntity<Object> handleEmailAlreadyUsed(WebRequest request) {
        return handleBadRequestAlertException(new EmailAlreadyUsedException(), request);
    }

    @ExceptionHandler(io.github.jhipster.sample.service.UsernameAlreadyUsedException.class)
    public ResponseEntity<Object> handleUsernameAlreadyUsed(WebRequest request) {
        return handleBadRequestAlertException(new LoginAlreadyUsedException(), request);
    }

    @ExceptionHandler({ io.github.jhipster.sample.service.InvalidPasswordException.class, InvalidPasswordException.class })
    public ResponseEntity<Object> handleInvalidPassword(WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setType(ErrorConstants.INVALID_PASSWORD_TYPE);
        problem.setTitle("Incorrect password");
        return response(problem, HttpHeaders.EMPTY, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleBadRequestAlertException(BadRequestAlertException ex, WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setType(ex.getType());
        problem.setTitle(ex.getMessage());
        problem.setProperty(MESSAGE_KEY, "error." + ex.getErrorKey());
        problem.setProperty("params", ex.getEntityName());
        HttpHeaders headers = HeaderUtil.createFailureAlert(applicationName, true, ex.getEntityName(), ex.getErrorKey(), ex.getMessage());
        return response(problem, headers, request);
    }

    @ExceptionHandler(ConcurrencyFailureException.class)
    public ResponseEntity<Object> handleConcurrencyFailure(WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problem.setType(ErrorConstants.DEFAULT_TYPE);
        problem.setProperty(MESSAGE_KEY, ErrorConstants.ERR_CONCURRENCY_FAILURE);
        return response(problem, HttpHeaders.EMPTY, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleAuthentication(AuthenticationException ex, WebRequest request) {
        return handleExceptionInternal(ex, null, HttpHeaders.EMPTY, HttpStatus.UNAUTHORIZED, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleAccessDenied(AccessDeniedException ex, WebRequest request) {
        return handleExceptionInternal(ex, null, HttpHeaders.EMPTY, HttpStatus.FORBIDDEN, request);
    }

    @ExceptionHandler
    public ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        ResponseStatus annotation = AnnotatedElementUtils.findMergedAnnotation(ex.getClass(), ResponseStatus.class);
        HttpStatus status = annotation == null ? HttpStatus.INTERNAL_SERVER_ERROR : annotation.code();
        ProblemDetail problem = problem(ex, status);
        if (annotation != null && StringUtils.isNotBlank(annotation.reason())) {
            problem.setTitle(annotation.reason());
        }
        return response(problem, HttpHeaders.EMPTY, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
        Exception ex,
        Object body,
        HttpHeaders headers,
        HttpStatusCode status,
        WebRequest request
    ) {
        return response(problem(ex, status), headers, request);
    }

    private ProblemDetail problem(Exception ex, HttpStatusCode status) {
        ProblemDetail problem = ProblemDetail.forStatus(status);
        problem.setType(ErrorConstants.DEFAULT_TYPE);
        problem.setProperty(MESSAGE_KEY, "error.http." + status.value());
        problem.setDetail(detail(ex));
        return problem;
    }

    private ResponseEntity<Object> response(ProblemDetail problem, HttpHeaders headers, WebRequest request) {
        problem.setProperty("path", ((ServletWebRequest) request).getRequest().getRequestURI());
        return new ResponseEntity<>(problem, headers, HttpStatusCode.valueOf(problem.getStatus()));
    }

    private String detail(Exception ex) {
        if (ex instanceof HttpRequestMethodNotSupportedException unsupported) {
            return "Request method '" + unsupported.getMethod() + "' not supported";
        }
        if (env.acceptsProfiles(Profiles.of(JHipsterConstants.SPRING_PROFILE_PRODUCTION))) {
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
