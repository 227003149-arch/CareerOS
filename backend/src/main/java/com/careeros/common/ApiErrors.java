package com.careeros.common;

import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail status(ResponseStatusException e) {
        return ProblemDetail.forStatusAndDetail(e.getStatusCode(),e.getReason());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail invalid(MethodArgumentNotValidException e) {
        var detail=ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Please check the highlighted fields.");
        Map<String,String> errors=new TreeMap<>();
        e.getFieldErrors().forEach(f -> errors.put(f.getField(),f.getDefaultMessage()));
        detail.setProperty("fieldErrors",errors);
        return detail;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail malformed() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Invalid request fields.");
    }

    @ExceptionHandler({org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
        org.springframework.web.bind.MissingServletRequestParameterException.class,
        org.springframework.web.multipart.support.MissingServletRequestPartException.class,
        org.springframework.web.method.annotation.HandlerMethodValidationException.class})
    ProblemDetail parameter() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,"Check the request parameters.");
    }

    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    ProblemDetail size() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.PAYLOAD_TOO_LARGE,"PDF exceeds 2 MiB.");
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    ProblemDetail denied() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,"Access denied.");
    }

    @ExceptionHandler(Exception.class)
    ProblemDetail unexpected(Exception e) {
        if (e instanceof org.springframework.web.ErrorResponse error && error.getStatusCode().is4xxClientError())
            return ProblemDetail.forStatusAndDetail(error.getStatusCode(),"Request rejected.");
        UUID reference=UUID.randomUUID();
        org.slf4j.LoggerFactory.getLogger(ApiErrors.class).error("Request failed. Reference {} type {}",
            reference,e.getClass().getSimpleName());
        var detail=ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR,"Request failed. Try again later.");
        detail.setProperty("reference",reference);
        return detail;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail conflict() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,"This change is unavailable.");
    }
}
