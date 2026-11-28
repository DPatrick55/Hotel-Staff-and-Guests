
package hotelstaffandguests.exception;

import jakarta.servlet.http.HttpServletRequest;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.PessimisticLockingFailureException;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;

import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import org.springframework.web.context.request.WebRequest;
import org.springframework.web.context.request.ServletWebRequest;

import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler
        extends ResponseEntityExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 1. Tratam conflictele de blocare pesimista.
    @ExceptionHandler(PessimisticLockingFailureException.class)
    public ResponseEntity<Map<String, Object>> handleLockException(
            PessimisticLockingFailureException ex,
            HttpServletRequest request) {

        return buildErrorResponse(
                HttpStatus.CONFLICT,
                "Resursa este blocata de alta tranzactie. Reincercati operatia.",
                request
        );
    }

    // 2. Tratam erorile HTTP generate de serviciile aplicatiei.
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, Object>> handleResponseStatusException(
            ResponseStatusException ex,
            HttpServletRequest request) {

        String message = ex.getReason();

        if (message == null || message.isBlank()) {
            message = "Cererea nu a putut fi procesata.";
        }

        // Nu expunem detalii interne pentru erorile 5xx.
        if (ex.getStatusCode().is5xxServerError()) {
            log.error(
                    "Eroare HTTP {} la {}",
                    ex.getStatusCode().value(),
                    request.getRequestURI(),
                    ex
            );

            message = "A aparut o eroare interna a serverului.";
        }

        return buildErrorResponse(
                ex.getStatusCode(),
                message,
                request
        );
    }

    // 3. Tratam erorile standard generate de Spring MVC.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex,
            Object body,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {

        String path = "";

        if (request instanceof ServletWebRequest servletRequest) {
            path = servletRequest.getRequest().getRequestURI();
        }

        String message;

        if (status.is5xxServerError()) {

            log.error(
                    "Eroare HTTP {} la {}",
                    status.value(),
                    path,
                    ex
            );

            message = "A aparut o eroare interna a serverului.";

        } else {
            message = "Cererea nu a putut fi procesata.";
        }

        Map<String, Object> errorBody =
                createErrorBody(status, message, path);

        return new ResponseEntity<>(
                errorBody,
                headers,
                status
        );
    }

    // 4. Tratam exceptiile neasteptate.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleUnexpectedException(
            Exception ex,
            HttpServletRequest request) {

        // Pastram semantica erorilor de securitate.
        if (ex instanceof AuthenticationException) {
            return buildErrorResponse(
                    HttpStatus.UNAUTHORIZED,
                    "Autentificarea este obligatorie.",
                    request
            );
        }

        if (ex instanceof AccessDeniedException) {
            return buildErrorResponse(
                    HttpStatus.FORBIDDEN,
                    "Nu aveti permisiunea necesara.",
                    request
            );
        }

        // Salvam detaliile tehnice numai in logurile serverului.
        log.error(
                "Eroare neasteptata la {}",
                request.getRequestURI(),
                ex
        );

        return buildErrorResponse(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "A aparut o eroare interna a serverului.",
                request
        );
    }

    // 5. Construim structura JSON standard.
    private Map<String, Object> createErrorBody(
            HttpStatusCode status,
            String message,
            String path) {

        Map<String, Object> body = new LinkedHashMap<>();

        HttpStatus httpStatus =
                HttpStatus.resolve(status.value());

        String error = httpStatus != null
                ? httpStatus.getReasonPhrase()
                : "HTTP Error";

        body.put("timestamp", Instant.now().toString());
        body.put("status", status.value());
        body.put("error", error);
        body.put("message", message);
        body.put("path", path);

        return body;
    }

    // 6. Construim raspunsul HTTP.
    private ResponseEntity<Map<String, Object>> buildErrorResponse(
            HttpStatusCode status,
            String message,
            HttpServletRequest request) {

        Map<String, Object> body = createErrorBody(
                status,
                message,
                request.getRequestURI()
        );

        return ResponseEntity
                .status(status)
                .body(body);
    }
}
