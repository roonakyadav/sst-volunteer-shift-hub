package edu.sst.volunteershifthub.exception;

import edu.sst.volunteershifthub.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.Errors;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.exc.InvalidNullException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(OrganizerProfileNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleOrganizerProfileNotFound(OrganizerProfileNotFoundException ex,
                                                                         HttpServletRequest request) {
        return response(404, ex.getMessage(), request, Map.of());
    }

    @ExceptionHandler(VolunteerShiftNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleVolunteerShiftNotFound(VolunteerShiftNotFoundException ex,
                                                                      HttpServletRequest request) {
        return response(404, ex.getMessage(), request, Map.of());
    }

    @ExceptionHandler(DuplicateOrganizerProfileEmailException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateOrganizerProfileEmail(DuplicateOrganizerProfileEmailException ex,
                                                                               HttpServletRequest request) {
        return response(409, ex.getMessage(), request, Map.of());
    }

    @ExceptionHandler(InvalidRequestException.class)
    public ResponseEntity<ErrorResponse> handleInvalidRequest(InvalidRequestException ex, HttpServletRequest request) {
        return response(400, ex.getMessage(), request, ex.getErrors());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBodyValidation(MethodArgumentNotValidException ex,
                                                               HttpServletRequest request) {
        var fields = new LinkedHashMap<String, String>();
        collectFields(ex.getBindingResult(), fields);
        return response(400, "Validation failed", request, fields);
    }

    @ExceptionHandler({ConstraintViolationException.class, HandlerMethodValidationException.class})
    public ResponseEntity<ErrorResponse> handleParameterValidation(Exception ex, HttpServletRequest request) {
        var fields = new LinkedHashMap<String, String>();
        if (ex instanceof ConstraintViolationException violations) {
            for (var violation : violations.getConstraintViolations()) {
                String field = "parameter";
                for (Path.Node node : violation.getPropertyPath()) {
                    if (node.getName() != null) field = node.getName();
                }
                fields.putIfAbsent(field, violation.getMessage());
            }
        } else if (ex instanceof HandlerMethodValidationException validation) {
            if (validation.isForReturnValue()) return catchAll(ex, request);
            for (var result : validation.getParameterValidationResults()) {
                if (result instanceof ParameterErrors errors) {
                    collectFields(errors, fields);
                } else {
                    String field = result.getMethodParameter().getParameterName();
                    result.getResolvableErrors().forEach(error -> fields.putIfAbsent(field, error.getDefaultMessage()));
                }
            }
        }
        return response(400, "Validation failed", request, fields);
    }

    private void collectFields(Errors errors, Map<String, String> fields) {
        errors.getFieldErrors().forEach(error -> fields.putIfAbsent(error.getField(),
                error.isBindingFailure() ? "Invalid value" : error.getDefaultMessage()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorResponse> handleMalformedRequest(Exception ex, HttpServletRequest request) {
        var fields = new LinkedHashMap<String, String>();
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            fields.put(mismatch.getName(), "Invalid parameter type");
        } else if (ex instanceof MissingServletRequestParameterException missing) {
            fields.put(missing.getParameterName(), "Parameter is required");
        } else if (ex.getCause() instanceof InvalidNullException missing && missing.getPropertyName() != null) {
            fields.put(missing.getPropertyName().getSimpleName(), "Must not be null");
        } else if (ex.getCause() instanceof JacksonException json && !json.getPath().isEmpty()) {
            String field = json.getPath().get(0).getPropertyName();
            if (field != null) fields.put(field, "Invalid value");
        }
        return response(400, "Malformed request", request, fields);
    }

    @ExceptionHandler({HttpRequestMethodNotSupportedException.class, HttpMediaTypeNotSupportedException.class,
            HttpMediaTypeNotAcceptableException.class, NoResourceFoundException.class,
            ErrorResponseException.class, NoHandlerFoundException.class})
    public ResponseEntity<ErrorResponse> handleFrameworkError(org.springframework.web.ErrorResponse ex,
                                                               HttpServletRequest request) {
        int status = ex.getStatusCode().value();
        var body = new ErrorResponse(status, HttpStatus.valueOf(status).getReasonPhrase(), request.getRequestURI(), Map.of());
        return ResponseEntity.status(status).headers(ex.getHeaders()).body(body);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> catchAll(Exception ex, HttpServletRequest request) {
        log.error("Unexpected failure processing {} {}", request.getMethod(), request.getRequestURI(), ex);
        return response(500, "Internal server error", request, Map.of());
    }

    private ResponseEntity<ErrorResponse> response(int status, String message, HttpServletRequest request,
                                                   Map<String, String> fields) {
        return ResponseEntity.status(status).body(new ErrorResponse(status, message, request.getRequestURI(), fields));
    }
}
