package com.deepshield.exception;

import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.*;
import java.util.*;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    @ExceptionHandler({ Exceptions.VideoNotFoundException.class, Exceptions.AnalysisNotFoundException.class })
    @ResponseStatus(HttpStatus.NOT_FOUND)
    Map<String, Object> notFound(Exception e) {
        return body(e.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    Map<String, Object> forbidden() {
        return body("You do not have permission to perform this action");
    }

    @ExceptionHandler(Exceptions.RateLimitExceededException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    Map<String, Object> rateLimited(Exception e) {
        return body(e.getMessage());
    }

    @ExceptionHandler({ Exceptions.DuplicateVideoException.class, IllegalArgumentException.class })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, Object> bad(Exception e) {
        return body(e.getMessage());
    }

    @ExceptionHandler(Exceptions.MediaNotAnalysableException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    Map<String, Object> mediaNotAnalysable(Exception e) {
        return body(e.getMessage());
    }

    @ExceptionHandler(Exceptions.AnalysisFailedException.class)
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    Map<String, Object> analysisUnavailable(Exception e) {
        return body("Analysis service temporarily unavailable");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    Map<String, Object> validation(MethodArgumentNotValidException e) {
        return body(e.getBindingResult().getFieldErrors().stream().findFirst()
                .map(x -> x.getField() + ": " + x.getDefaultMessage()).orElse("Validation failed"));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    Map<String, Object> missingEndpoint() {
        return body("API endpoint not found");
    }

    @ExceptionHandler(Exceptions.StorageException.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    Map<String, Object> storageError(Exception e) {
        LOGGER.error("Storage error", e);
        return body(e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    Map<String, Object> error(Exception e) {
        LOGGER.error("Unhandled API error", e);
        return body("Unexpected server error");
    }

    private Map<String, Object> body(String m) {
        return Map.of("timestamp", Instant.now(), "message", m);
    }
}
