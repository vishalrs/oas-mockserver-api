package com.example.oasmockserverapi.common.exceptions;

import java.util.List;

import com.example.oasmockserverapi.model.ValidationError;
import com.example.oasmockserverapi.model.ValidationIssue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

@RestControllerAdvice
public class GlobalErrorHandler {

    private static final Logger logger = LoggerFactory.getLogger(GlobalErrorHandler.class);

    @ExceptionHandler({SpecificationNotFoundException.class, OperationNotFoundException.class})
    public ResponseEntity<Void> handleNotFound(RuntimeException exception) {
        return ResponseEntity.notFound().build();
    }

    @ExceptionHandler(RequestValidationException.class)
    public ResponseEntity<ValidationError> handleValidation(RequestValidationException exception) {
        return badRequest(exception.getMessage(), exception.getIssues());
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ValidationError> handleMissingPart(MissingServletRequestPartException exception) {
        return badRequest("Request validation failed.",
                List.of(new ValidationIssue(exception.getRequestPartName(), "The part is required.")));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ValidationError> handleInvalidArgument(MethodArgumentNotValidException exception) {
        List<ValidationIssue> issues = exception.getBindingResult().getAllErrors().stream()
                .map(error -> new ValidationIssue(
                        error instanceof FieldError field ? field.getField() : error.getObjectName(),
                        error.getDefaultMessage() != null ? error.getDefaultMessage() : "Invalid value."))
                .toList();
        return badRequest("Request validation failed.", issues);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ValidationError> handleMethodValidation(HandlerMethodValidationException exception) {
        if (exception.isForReturnValue()) {
            logger.error("Controller return value validation failed", exception);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
        List<ValidationIssue> issues = exception.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new ValidationIssue(
                                result.getMethodParameter().getParameterName() != null
                                        ? result.getMethodParameter().getParameterName()
                                        : "parameter[" + result.getMethodParameter().getParameterIndex() + "]",
                                error.getDefaultMessage() != null ? error.getDefaultMessage() : "Invalid value.")))
                .toList();
        return badRequest("Request validation failed.", issues);
    }

    private ResponseEntity<ValidationError> badRequest(String message, List<ValidationIssue> issues) {
        return ResponseEntity.badRequest().body(new ValidationError("VALIDATION_ERROR", message, issues));
    }
}
