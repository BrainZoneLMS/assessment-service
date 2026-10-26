package com.brainzone.assessment.exception;

import org.springframework.http.HttpStatus;

public class AssessmentException extends RuntimeException {

    private final String errorCode;
    private final HttpStatus httpStatus;
    private final String title;

    public AssessmentException(AssessmentErrorCode errorCode) {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode.name();
        this.httpStatus = errorCode.getHttpStatus();
        this.title = errorCode.getTitle();
    }

    public AssessmentException(AssessmentErrorCode errorCode, String customMessage) {
        super(customMessage);
        this.errorCode = errorCode.name();
        this.httpStatus = errorCode.getHttpStatus();
        this.title = errorCode.getTitle();
    }

    public AssessmentException(String errorCode, HttpStatus httpStatus, String title, String message) {
        super(message);
        this.errorCode = errorCode;
        this.httpStatus = httpStatus;
        this.title = title;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getTitle() {
        return title;
    }
}
