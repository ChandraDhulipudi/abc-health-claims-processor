package com.abchealth.claimsprocessor.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.io.IOException;
import java.net.URI;
import java.nio.file.InvalidPathException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException ex,
                                                           HttpServletRequest request) {
        List<Map<String, String>> fieldErrors = new ArrayList<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
                fieldErrors.add(Map.of(
                        "field", error.getField(),
                        "message", error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage())));
        ex.getBindingResult().getGlobalErrors().forEach(error ->
                fieldErrors.add(Map.of(
                        "field", error.getObjectName(),
                        "message", error.getDefaultMessage() == null ? "Invalid value" : error.getDefaultMessage())));
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "urn:abc-health:problem:validation-error",
                "Validation failed",
                "VAL_400",
                "One or more request fields are invalid.",
                request,
                fieldErrors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ProblemDetail> handleConstraintViolation(ConstraintViolationException ex,
                                                                    HttpServletRequest request) {
        List<Map<String, String>> fieldErrors = ex.getConstraintViolations().stream()
                .map(v -> Map.of(
                        "field", v.getPropertyPath().toString(),
                        "message", v.getMessage()))
                .toList();
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "urn:abc-health:problem:validation-error",
                "Validation failed",
                "VAL_400",
                "One or more request fields are invalid.",
                request,
                fieldErrors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadable(HttpMessageNotReadableException ex,
                                                           HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "urn:abc-health:problem:malformed-payload",
                "Malformed request payload",
                "PAYLOAD_400",
                "The request body is missing or malformed.",
                request,
                null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex,
                                                                    HttpServletRequest request) {
        return buildProblem(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "urn:abc-health:problem:unsupported-media-type",
                "Unsupported media type",
                "MEDIA_415",
                "The request content type is not supported.",
                request,
                null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ProblemDetail> handleUnsupportedMethod(HttpRequestMethodNotSupportedException ex,
                                                                  HttpServletRequest request) {
        return buildProblem(
                HttpStatus.METHOD_NOT_ALLOWED,
                "urn:abc-health:problem:method-not-supported",
                "Method not allowed",
                "METHOD_405",
                "The HTTP method is not supported for this resource.",
                request,
                null);
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ProblemDetail> handleMissingPart(MissingServletRequestPartException ex,
                                                            HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "urn:abc-health:problem:missing-upload",
                "Missing upload",
                "FILE_400",
                "The required multipart file 'file' is missing.",
                request,
                null);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ProblemDetail> handleMultipart(MultipartException ex,
                                                          HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "urn:abc-health:problem:invalid-upload",
                "Invalid multipart upload",
                "FILE_400",
                "The multipart upload is invalid.",
                request,
                null);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ProblemDetail> handleMaxUpload(MaxUploadSizeExceededException ex,
                                                          HttpServletRequest request) {
        return buildProblem(
                HttpStatus.PAYLOAD_TOO_LARGE,
                "urn:abc-health:problem:file-too-large",
                "File too large",
                "FILE_413",
                "Uploaded CSV exceeds the maximum allowed size.",
                request,
                null);
    }

    @ExceptionHandler(InvalidPathException.class)
    public ResponseEntity<ProblemDetail> handleInvalidPath(InvalidPathException ex,
                                                            HttpServletRequest request) {
        return buildProblem(
                HttpStatus.BAD_REQUEST,
                "urn:abc-health:problem:invalid-path",
                "Invalid path",
                "PATH_400",
                "The supplied file path is invalid.",
                request,
                null);
    }

    @ExceptionHandler(IOException.class)
    public ResponseEntity<ProblemDetail> handleIOException(IOException ex,
                                                           HttpServletRequest request) {
        return buildProblem(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "urn:abc-health:problem:file-processing-error",
                "File processing failed",
                "FILE_422",
                "The requested file could not be processed.",
                request,
                null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNoResource(NoResourceFoundException ex,
                                                           HttpServletRequest request) {
        return buildProblem(
                HttpStatus.NOT_FOUND,
                "urn:abc-health:problem:not-found",
                "Resource not found",
                "ROUTE_404",
                "The requested resource was not found.",
                request,
                null);
    }

    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ProblemDetail> handleDataAccess(DataAccessException ex,
                                                           HttpServletRequest request) {
        return buildProblem(
                HttpStatus.SERVICE_UNAVAILABLE,
                "urn:abc-health:problem:dependency-unavailable",
                "Dependency unavailable",
                "SVC_503",
                "A required service is temporarily unavailable.",
                request,
                null);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ProblemDetail> handleResponseStatus(ResponseStatusException ex,
                                                               HttpServletRequest request) {
        HttpStatus status = HttpStatus.resolve(ex.getStatusCode().value());
        if (status == null) {
            status = HttpStatus.INTERNAL_SERVER_ERROR;
        }
        String type;
        String errorCode;
        if (status == HttpStatus.NOT_FOUND) {
            type = "urn:abc-health:problem:file-not-found";
            errorCode = "FILE_404";
        } else if (status == HttpStatus.UNPROCESSABLE_ENTITY) {
            type = "urn:abc-health:problem:invalid-batch";
            errorCode = "BATCH_422";
        } else {
            type = "urn:abc-health:problem:invalid-input";
            errorCode = "INPUT_400";
        }
        String detail = ex.getReason() == null ? status.getReasonPhrase() : ex.getReason();
        return buildProblem(status, type, status.getReasonPhrase(), errorCode, detail, request, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception ex,
                                                           HttpServletRequest request) {
        return buildProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "urn:abc-health:problem:internal-error",
                "Internal server error",
                "INT_500",
                "An unexpected error occurred.",
                request,
                null);
    }

    private ResponseEntity<ProblemDetail> buildProblem(HttpStatus status,
                                                        String type,
                                                        String title,
                                                        String errorCode,
                                                        String detail,
                                                        HttpServletRequest request,
                                                        List<Map<String, String>> fieldErrors) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setType(URI.create(type));
        problem.setInstance(URI.create(request.getRequestURI()));
        problem.setProperty("errorCode", errorCode);
        if (fieldErrors != null) {
            problem.setProperty("fieldErrors", fieldErrors);
        }
        return ResponseEntity.status(status)
                .contentType(MediaType.parseMediaType("application/problem+json"))
                .body(problem);
    }
}