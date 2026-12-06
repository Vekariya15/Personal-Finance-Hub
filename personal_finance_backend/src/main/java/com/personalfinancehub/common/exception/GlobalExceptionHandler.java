package com.personalfinancehub.common.exception;

import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.DateTimeException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converts application exceptions into consistent RFC 7807 responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger logger =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /**
     * Maps missing domain resources to HTTP 404.
     *
     * @param exception missing-resource exception
     * @return problem response describing the missing resource
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(
            ResourceNotFoundException exception) {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                exception.getMessage()
        );

        problem.setTitle("Resource Not Found");
        logger.debug("Requested financial resource was not found");

        return ResponseEntity
                .status(HttpStatus.NOT_FOUND)
                .body(problem);
    }

    /**
     * Maps invalid business arguments to HTTP 400.
     *
     * @param exception validation exception
     * @return problem response describing the invalid request
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleBadRequest(
            IllegalArgumentException exception) {

        logger.warn("Rejected invalid request: {}", exception.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );

        problem.setTitle("Invalid Request");

        return ResponseEntity
                .badRequest()
                .body(problem);
    }

    /**
     * Maps bean-validation errors to HTTP 400 and includes field messages.
     *
     * @param exception validation exception containing rejected fields
     * @return problem response with field-level errors
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidationErrors(
            MethodArgumentNotValidException exception) {

        Map<String, String> validationErrors = new LinkedHashMap<>();

        exception.getBindingResult()
                .getFieldErrors()
                .forEach(error ->
                        validationErrors.put(
                                error.getField(),
                                error.getDefaultMessage()
                        )
                );

        logger.warn("Rejected request with {} validation errors",
                validationErrors.size());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "One or more validation errors occurred."
        );

        problem.setTitle("Validation Failed");

        problem.setProperty("errors", validationErrors);

        return ResponseEntity
                .badRequest()
                .body(problem);
    }

    /**
     * Maps constraint violations to HTTP 400.
     *
     * @param exception constraint validation exception
     * @return problem response describing the constraint violation
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(
            ConstraintViolationException exception) {

        logger.warn("Rejected request with constraint violations");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                exception.getMessage()
        );

        problem.setTitle("Constraint Violation");

        return ResponseEntity
                .badRequest()
                .body(problem);
    }

    /**
     * Maps invalid date and time values to HTTP 400.
     *
     * @param exception invalid date or time exception
     * @return problem response describing the invalid date
     */
    @ExceptionHandler(DateTimeException.class)
    public ResponseEntity<ProblemDetail> handleDateTimeException(
            DateTimeException exception) {

        logger.warn("Rejected request with an invalid date or month");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Invalid date or month supplied."
        );

        problem.setTitle("Invalid Date");

        return ResponseEntity
                .badRequest()
                .body(problem);
    }

    /**
     * Maps malformed request bodies and invalid query or path parameters to
     * HTTP 400.
     *
     * @param exception request parsing or parameter conversion exception
     * @return problem response describing the invalid request format
     */
    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class
    })
    public ResponseEntity<ProblemDetail> handleInvalidRequestFormat(
            Exception exception) {

        logger.warn("Rejected malformed request data: {}",
                exception.getClass().getSimpleName());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "The request contains malformed data or an invalid parameter."
        );
        problem.setTitle("Invalid Request Format");
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler({
            MissingServletRequestParameterException.class,
            MissingServletRequestPartException.class
    })
    public ResponseEntity<ProblemDetail> handleMissingRequestData(Exception exception) {
        logger.warn("Rejected request with missing data: {}",
                exception.getClass().getSimpleName());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "A required request parameter or file part is missing."
        );
        problem.setTitle("Missing Request Data");
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedMediaType(
            HttpMediaTypeNotSupportedException exception) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "The request content type is not supported."
        );
        problem.setTitle("Unsupported Media Type");
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE).body(problem);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleUploadTooLarge(
            MaxUploadSizeExceededException exception) {
        logger.warn("Rejected uploaded file that exceeds the configured size limit");
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "The uploaded file exceeds the maximum permitted size."
        );
        problem.setTitle("Upload Too Large");
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(problem);
    }

    /**
     * Maps persistence constraint conflicts to HTTP 409.
     *
     * @param exception persistence integrity exception
     * @return problem response describing the data conflict
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataIntegrityViolation(
            DataIntegrityViolationException exception) {

        logger.warn("Database constraint violation occurred", exception);

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "The transaction could not be saved because of a data conflict."
        );

        problem.setTitle("Database Conflict");

        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .body(problem);
    }

    /**
     * Maps missing static resources and routes to HTTP 404 without reporting
     * a normal missing-resource request as an application failure.
     *
     * @param exception missing-resource exception
     * @return a problem response with HTTP 404
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResourceFound(
            NoResourceFoundException exception) {

        logger.debug("Requested resource was not found: {}",
                exception.getResourcePath());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.NOT_FOUND,
                "The requested resource was not found."
        );
        problem.setTitle("Resource Not Found");
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    /**
     * Maps unexpected persistence failures to HTTP 500 without exposing
     * database details to the client.
     *
     * @param exception persistence exception
     * @return generic internal-server-error problem response
     */
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDataAccessException(
            DataAccessException exception) {

        logger.error("Database operation failed", exception);
        return internalServerError();
    }

    /**
     * Maps unexpected application failures to HTTP 500.
     *
     * @param exception unexpected application exception
     * @return generic internal-server-error problem response
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpectedException(
            Exception exception) {

        logger.error("Unexpected application error", exception);
        return internalServerError();
    }

    /**
     * Creates a generic 500 response without leaking internal exception data.
     *
     * @return generic internal-server-error problem response
     */
    private ResponseEntity<ProblemDetail> internalServerError() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "An unexpected error occurred. Please try again later."
        );

        problem.setTitle("Internal Server Error");

        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(problem);
    }
}