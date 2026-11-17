package com.brainzone.assessment.exception;

import org.springframework.http.HttpStatus;

public enum AssessmentErrorCode {
    // 403 Forbidden
    NOT_ENROLLED(HttpStatus.FORBIDDEN, "Not Enrolled", "Học viên chưa ghi danh khóa học chứa bài quiz này."),
    QUIZ_LOCKED(HttpStatus.FORBIDDEN, "Quiz Locked", "Bài thi bị khóa do học viên chưa hoàn thành bài trước theo lộ trình tuần tự."),
    FORBIDDEN_OPERATION(HttpStatus.FORBIDDEN, "Forbidden Operation", "Cố tình truy cập hoặc thao tác trên tài nguyên không thuộc quyền sở hữu."),
    ATTEMPT_STILL_IN_PROGRESS(HttpStatus.FORBIDDEN, "Attempt Still In Progress", "Không thể xem đáp án và lời giải khi bài thi đang trong thời gian làm bài."),

    // 404 Not Found
    QUESTION_BANK_NOT_FOUND(HttpStatus.NOT_FOUND, "Question Bank Not Found", "Không tìm thấy ngân hàng câu hỏi trong hệ thống."),
    QUIZ_NOT_FOUND(HttpStatus.NOT_FOUND, "Quiz Not Found", "Không tìm thấy mã bài thi Quiz trong hệ thống."),
    QUESTION_NOT_FOUND(HttpStatus.NOT_FOUND, "Question Not Found", "Không tìm thấy câu hỏi trong ngân hàng câu hỏi."),
    ATTEMPT_NOT_FOUND(HttpStatus.NOT_FOUND, "Attempt Not Found", "Không tìm thấy phiên làm bài thi tương ứng."),

    // 409 Conflict
    ACTIVE_ATTEMPT_EXISTS(HttpStatus.CONFLICT, "Active Attempt Exists", "Học viên đang có một phiên thi khác ở trạng thái IN_PROGRESS cho bài Quiz này."),
    ATTEMPT_ALREADY_SUBMITTED(HttpStatus.CONFLICT, "Attempt Already Submitted", "Phiên làm bài đã được nộp và chấm điểm trước đó."),

    // 422 Unprocessable Entity
    QUIZ_NOT_PUBLISHED(HttpStatus.UNPROCESSABLE_ENTITY, "Quiz Not Published", "Bài thi đang ở trạng thái DRAFT, học viên không thể bấm bắt đầu làm bài."),
    MAX_RETAKES_REACHED(HttpStatus.UNPROCESSABLE_ENTITY, "Max Retakes Reached", "Học viên đã dùng hết số lượt làm bài tối đa."),
    QUIZ_FROZEN(HttpStatus.UNPROCESSABLE_ENTITY, "Quiz Frozen", "Không thể sửa/xóa câu hỏi hoặc bài thi đã xuất bản hoặc đã có lượt thi."),
    ATTEMPT_EXPIRED(HttpStatus.UNPROCESSABLE_ENTITY, "Attempt Expired", "Thời gian làm bài đã hết vượt quá Grace Period 15 giây."),
    INVALID_ANSWER_SELECTION(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid Answer Selection", "Phương án trả lời gửi lên không thuộc danh mục đáp án hợp lệ."),
    INVALID_QUIZ_CONFIGURATION(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid Quiz Configuration", "Cấu hình bài thi không hợp lệ theo quy tắc khảo thí."),
    INVALID_QUESTION_DATA(HttpStatus.UNPROCESSABLE_ENTITY, "Invalid Question Data", "Dữ liệu câu hỏi hoặc phương án đáp án không hợp lệ theo quy tắc khảo thí."),

    // 429 Too Many Requests
    RATE_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "Rate Limit Exceeded", "Học viên gửi quá nhiều yêu cầu bắt đầu/nộp bài trong khoảng thời gian ngắn."),

    // 503 Service Unavailable
    ENROLLMENT_SERVICE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Enrollment Service Unavailable", "Không thể kết nối đến Enrollment Service để xác thực quyền thi (Fail-Closed)."),   
    CIRCUIT_BREAKER_OPEN(HttpStatus.SERVICE_UNAVAILABLE, "Circuit Breaker Open", "Circuit Breaker của Resilience4j đang mở, ngắt kết nối tạm thời.");

    private final HttpStatus httpStatus;
    private final String title;
    private final String defaultMessage;

    AssessmentErrorCode(HttpStatus httpStatus, String title, String defaultMessage) {
        this.httpStatus = httpStatus;
        this.title = title;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    public String getTitle() {
        return title;
    }

    public String getDefaultMessage() {
        return defaultMessage;
    }
}
