package io.github.jhipster.sample.web.rest.errors;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@SuppressWarnings("java:S110") // Inheritance tree of classes should not be too deep
public class InvalidPasswordException extends ResponseStatusException {

    private static final long serialVersionUID = 1L;

    public InvalidPasswordException() {
        super(HttpStatus.BAD_REQUEST);
        setType(ErrorConstants.INVALID_PASSWORD_TYPE);
        setTitle("Incorrect password");
    }
}
