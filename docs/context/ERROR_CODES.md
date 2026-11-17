# Danh Mục Mã Lỗi Chuẩn RFC 7807 / RFC 9457 — Assessment Service

> Đồng bộ 100% theo DES-SRV-05 §7.5.3 và ADR-009.
>
> **Content-Type:** `application/problem+json`

| HTTP Status | Error Code | URI Type | Mô tả chi tiết |
| :--- | :--- | :--- | :--- |
| **`403 Forbidden`** | `NOT_ENROLLED` | `https://api.lms.com/errors/not-enrolled` | Học viên chưa ghi danh khóa học chứa bài quiz này. |
| **`403 Forbidden`** | `QUIZ_LOCKED` | `https://api.lms.com/errors/quiz-locked` | Bài thi bị khóa do học viên chưa hoàn thành bài trước theo lộ trình tuần tự. |
| **`403 Forbidden`** | `FORBIDDEN_OPERATION` | `https://api.lms.com/errors/forbidden` | Cố tình truy cập hoặc thao tác trên tài nguyên không thuộc quyền sở hữu. |
| **`404 Not Found`** | `QUIZ_NOT_FOUND` | `https://api.lms.com/errors/quiz-not-found` | Không tìm thấy mã bài thi Quiz trong hệ thống. |
| **`404 Not Found`** | `QUESTION_NOT_FOUND` | `https://api.lms.com/errors/question-not-found` | Không tìm thấy câu hỏi trong ngân hàng câu hỏi. |
| **`404 Not Found`** | `ATTEMPT_NOT_FOUND` | `https://api.lms.com/errors/attempt-not-found` | Không tìm thấy phiên làm bài thi tương ứng. |
| **`409 Conflict`** | `ACTIVE_ATTEMPT_EXISTS` | `https://api.lms.com/errors/active-attempt-exists` | Học viên đang có một phiên thi khác ở trạng thái IN_PROGRESS cho bài Quiz này. |
| **`409 Conflict`** | `ATTEMPT_ALREADY_SUBMITTED` | `https://api.lms.com/errors/attempt-already-submitted` | Phiên làm bài đã được nộp và chấm điểm trước đó. |
| **`422 Unprocessable`** | `QUIZ_NOT_PUBLISHED` | `https://api.lms.com/errors/quiz-not-published` | Bài thi đang ở trạng thái DRAFT, học viên không thể bấm bắt đầu làm bài. |
| **`422 Unprocessable`** | `MAX_RETAKES_REACHED` | `https://api.lms.com/errors/max-retakes-reached` | Học viên đã dùng hết số lượt làm bài tối đa. |
| **`422 Unprocessable`** | `QUIZ_FROZEN` | `https://api.lms.com/errors/quiz-frozen` | Không thể sửa/xóa câu hỏi hoặc bài thi đã xuất bản hoặc đã có lượt thi (BR-QUIZ-05). |
| **`422 Unprocessable`** | `ATTEMPT_EXPIRED` | `https://api.lms.com/errors/attempt-expired` | Thời gian làm bài đã hết vượt quá Grace Period 15 giây (BR-QUIZ-01). |
| **`422 Unprocessable`** | `INVALID_ANSWER_SELECTION` | `https://api.lms.com/errors/invalid-answer-selection` | Phương án trả lời gửi lên không thuộc danh mục đáp án hợp lệ của câu hỏi. |
| **`422 Unprocessable`** | `INVALID_QUIZ_CONFIGURATION` | `https://api.lms.com/errors/invalid-quiz-config` | Cấu hình bài thi không hợp lệ theo quy tắc khảo thí. |
| **`429 Too Many Req`** | `RATE_LIMIT_EXCEEDED` | `https://api.lms.com/errors/rate-limit-exceeded` | Học viên gửi quá nhiều yêu cầu bắt đầu/nộp bài trong khoảng thời gian ngắn. |
| **`503 Unavailable`** | `ENROLLMENT_SERVICE_UNAVAILABLE` | `https://api.lms.com/errors/enrollment-service-unavailable` | Lỗi kết nối hoặc timeout khi gọi OpenFeign sang Enrollment Service (Fail-Closed). |
| **`503 Unavailable`** | `CIRCUIT_BREAKER_OPEN` | `https://api.lms.com/errors/circuit-breaker-open` | Circuit Breaker của Resilience4j đang mở, ngắt kết nối tạm thời. |