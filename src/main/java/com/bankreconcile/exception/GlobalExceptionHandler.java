package com.bankreconcile.exception;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import com.bankreconcile.dto.ErrorResponseDTO;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<ErrorResponseDTO> handleStatus(
            org.springframework.web.server.ResponseStatusException ex, HttpServletRequest request) {
        var status = ex.getStatusCode();
        return ResponseEntity.status(status).body(new ErrorResponseDTO(
                status.value(), status.toString(), ex.getReason(), request.getRequestURI(), Map.of()));
    }

    @ExceptionHandler(TransactionNotFoundException.class)
    public ResponseEntity<ErrorResponseDTO> handleTransactionNotFound(
            TransactionNotFoundException ex,
            HttpServletRequest request) {
        ErrorResponseDTO response = new ErrorResponseDTO(
                404,
                "Not Found",
                ex.getMessage(),
                request.getRequestURL().toString(),
                Map.of());
        return ResponseEntity.status(404).body(response);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponseDTO> handleValidationException(
            MethodArgumentNotValidException ex,
            HttpServletRequest request) {

        Map<String, String> errors = new HashMap<>();

        for (FieldError error
                : ex.getBindingResult().getFieldErrors()) {

            errors.merge(
                    error.getField(),
                    error.getDefaultMessage(),
                    (first, second) -> first + "; " + second
            );
        }

        ErrorResponseDTO response = new ErrorResponseDTO(
                400,
                "Validation Failed",
                "Invalid request data",
                request.getRequestURI(),
                errors
        );

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponseDTO>
            handleTypeMismatch(
                    MethodArgumentTypeMismatchException ex,
                    HttpServletRequest request) {

        String message = "Invalid value for parameter: "
                + ex.getName();

        Class<?> requiredType = ex.getRequiredType();

        if (requiredType != null && requiredType.isEnum()) {

            message = message + ". Allowed values: "
                    + Arrays.toString(
                            requiredType.getEnumConstants());
        }

        ErrorResponseDTO response = new ErrorResponseDTO(
                400,
                "Bad Request",
                message,
                request.getRequestURI(),
                Map.of()
        );

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponseDTO>
            handleInvalidRequestBody(
                    HttpMessageNotReadableException ex,
                    HttpServletRequest request) {

        ErrorResponseDTO response = new ErrorResponseDTO(
                400,
                "Bad Request",
                "Invalid or malformed request body. "
                + "Check the JSON format and field values.",
                request.getRequestURI(),
                Map.of()
        );

        return ResponseEntity.badRequest().body(response);
    }

    @ExceptionHandler(InvalidFileException.class)
    public ResponseEntity<ErrorResponseDTO>
            handleInvalidFileException(
                    InvalidFileException ex,
                    HttpServletRequest request) {

        ErrorResponseDTO response = new ErrorResponseDTO(
                400,
                "Invalid File",
                ex.getMessage(),
                request.getRequestURI(),
                Map.of()
        );

        return ResponseEntity.badRequest().body(response);

    }

    @ExceptionHandler({
        DuplicateFileException.class,
        DuplicateTransactionException.class
    })
    public ResponseEntity<ErrorResponseDTO>
            handleDuplicate(
                    RuntimeException ex,
                    HttpServletRequest request) {

        ErrorResponseDTO response = new ErrorResponseDTO(
                409,
                "Conflict",
                ex.getMessage(),
                request.getRequestURI(),
                Map.of()
        );

        return ResponseEntity.status(409).body(response);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponseDTO> handleDataIntegrityViolation(
            DataIntegrityViolationException ex,
            HttpServletRequest request) {

        Throwable cause = ex;

        while (cause != null) {

            if (cause instanceof ConstraintViolationException violation) {

                String constraint = violation.getConstraintName();

                if ("uk_transaction_reference_source".equals(constraint)
                        || "uk_import_hash_source".equals(constraint)) {

                    ErrorResponseDTO response = new ErrorResponseDTO(
                            409,
                            "Conflict",
                            "Duplicate transaction or file import detected",
                            request.getRequestURI(),
                            Map.of()
                    );

                    return ResponseEntity.status(409).body(response);
                }
            }

            cause = cause.getCause();
        }

        ErrorResponseDTO response = new ErrorResponseDTO(
                500,
                "Internal Server Error",
                "Database integrity error",
                request.getRequestURI(),
                Map.of()
        );

        return ResponseEntity.status(500).body(response);
    }

    @ExceptionHandler(ImportNotFoundException.class)
    public ResponseEntity<ErrorResponseDTO> handleImportNotFound(
            ImportNotFoundException ex,
            HttpServletRequest request) {

        ErrorResponseDTO response = new ErrorResponseDTO(
                404,
                "Not Found",
                ex.getMessage(),
                request.getRequestURI(),
                Map.of()
        );

        return ResponseEntity.status(404).body(response);
    }

    @ExceptionHandler(InvalidReconciliationException.class)
public ResponseEntity<ErrorResponseDTO>
        handleInvalidReconciliation(
            InvalidReconciliationException ex,
            HttpServletRequest request) {

    ErrorResponseDTO response = new ErrorResponseDTO(
            400,
            "Invalid Reconciliation",
            ex.getMessage(),
            request.getRequestURI(),
            Map.of()
    );

    return ResponseEntity.badRequest().body(response);
}

        @ExceptionHandler(ReconciliationNotFoundException.class)
public ResponseEntity<ErrorResponseDTO> handleReconciliationNotFound(
        ReconciliationNotFoundException ex,
        HttpServletRequest request) {

    ErrorResponseDTO response = new ErrorResponseDTO(
            404,
            "Not Found",
            ex.getMessage(),
            request.getRequestURI(),
            Map.of()
    );

    return ResponseEntity.status(404).body(response);
}

@ExceptionHandler(DuplicateUserException.class)
public ResponseEntity<ErrorResponseDTO> handleDuplicateUser(
        DuplicateUserException ex,
        HttpServletRequest request) {

    ErrorResponseDTO response = new ErrorResponseDTO(
            409,
            "Conflict",
            ex.getMessage(),
            request.getRequestURI(),
            Map.of()
    );

    return ResponseEntity.status(409).body(response);
}

@ExceptionHandler(AuthenticationException.class)
public ResponseEntity<ErrorResponseDTO> handleAuthentication(
        AuthenticationException ex,
        HttpServletRequest request) {

    ErrorResponseDTO response = new ErrorResponseDTO(
            401,
            "Unauthorized",
            "Invalid username or password",
            request.getRequestURI(),
            Map.of()
    );

    return ResponseEntity.status(401).body(response);
}

@ExceptionHandler(DisputeNotFoundException.class)
public ResponseEntity<ErrorResponseDTO> handleDisputeNotFound(
        DisputeNotFoundException ex,
        HttpServletRequest request) {

    return ResponseEntity.status(404).body(
        new ErrorResponseDTO(
            404,
            "Not Found",
            ex.getMessage(),
            request.getRequestURI(),
            Map.of()
        )
    );
}

@ExceptionHandler(DisputeConflictException.class)
public ResponseEntity<ErrorResponseDTO> handleDisputeConflict(
        DisputeConflictException ex,
        HttpServletRequest request) {

    return ResponseEntity.status(409).body(
        new ErrorResponseDTO(
            409,
            "Conflict",
            ex.getMessage(),
            request.getRequestURI(),
            Map.of()
        )
    );
}

@ExceptionHandler(InvalidDisputeException.class)
public ResponseEntity<ErrorResponseDTO> handleInvalidDispute(
        InvalidDisputeException ex,
        HttpServletRequest request) {

    return ResponseEntity.badRequest().body(
        new ErrorResponseDTO(
            400,
            "Invalid Dispute",
            ex.getMessage(),
            request.getRequestURI(),
            Map.of()
        )
    );
}

@ExceptionHandler(ObjectOptimisticLockingFailureException.class)
public ResponseEntity<ErrorResponseDTO> handleOptimisticLock(
        ObjectOptimisticLockingFailureException ex,
        HttpServletRequest request) {

    return ResponseEntity.status(409).body(
        new ErrorResponseDTO(
            409,
            "Conflict",
            "Record was modified by another user. Refresh and retry.",
            request.getRequestURI(),
            Map.of()
        )
    );
}

}
