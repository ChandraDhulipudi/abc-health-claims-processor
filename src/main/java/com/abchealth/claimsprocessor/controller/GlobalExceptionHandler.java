package com.abchealth.claimsprocessor.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.io.IOException;
import java.nio.file.InvalidPathException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler({
            IllegalArgumentException.class,
            InvalidPathException.class,
            IOException.class,
            HttpMessageNotReadableException.class,
            MissingServletRequestPartException.class
    })
    public ProblemDetail handleBadRequest(Exception ex) {
        String message = ex instanceof HttpMessageNotReadableException
                ? "Malformed JSON request payload."
                : ex.getMessage();
        return buildProblem(HttpStatus.BAD_REQUEST, "Bad Request", message);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail handleMaxUpload(MaxUploadSizeExceededException ex) {
        return buildProblem(HttpStatus.PAYLOAD_TOO_LARGE, "File Too Large", "Uploaded CSV exceeds maximum allowed size.");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        return buildProblem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", ex.getMessage());
    }

    private ProblemDetail buildProblem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("error", detail);
        return problem;
    }
}