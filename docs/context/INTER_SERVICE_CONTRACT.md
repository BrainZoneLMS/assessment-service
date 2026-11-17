# Hợp Đồng Giao Tiếp Liên Dịch Vụ (Inter-Service Contracts) — Assessment Service

> Quy chuẩn hóa các giao tiếp đồng bộ (OpenFeign) giữa `assessment-service` và các dịch vụ đồng hành (`enrollment-service`, `course-service`).

---

## 1. Outbound Calls: Assessment Service Gọi Sang Enrollment Service

### 1.1. Thẩm Định Ghi Danh & Mở Khóa Tuần Tự
* **Client Interface:** `EnrollmentClient`
* **Base URL:** `http://enrollment-service:8083` (trong mạng Docker `lms-app-net`)
* **Endpoint:** `GET /internal/enrollments/check`
* **Query Params:**
  - `studentId` (UUID, required)
  - `courseId` (UUID, required)
  - `quizId` (UUID, optional)
* **Response DTO:**
```java
public record EnrollmentCheckResponse(
    boolean isEnrolled,
    String enrollmentStatus,
    double progressPercentage,
    boolean isUnlocked
) {}
```
* **Resilience Pattern (ADR-003):**
  - **Chính sách:** **Fail-Closed**. Nếu `enrollment-service` bị sập, timeout quá 3s, hoặc ném lỗi 5xx $\rightarrow$ Từ chối cấp lượt làm bài thi (ném `ServiceUnavailableException` HTTP 503), tuyệt đối không cho phép thi nếu chưa xác minh được ghi danh.

---

## 2. Inbound Calls: Các Service Khác Gọi Vào Assessment Service

### 2.1. Phục Vụ Course Service (Lấy Danh Sách Quiz Theo Đề Cương)
* **Endpoint:** `GET /internal/quizzes/by-lessons`
* **Query Params:** `lessonIds` (List of UUIDs)
* **Mô tả:** Course Service gọi để kiểm tra và hiển thị các bài Quiz gắn kèm trong từng bài học/chương mục.
* **Response DTO:**
```json
[
  {
    "quizId": "b1c2d3e4-f5a6-7b8c-9d0e-1f2a3b4c5d6e",
    "lessonId": "4fa85f64-5717-4562-b3fc-2c963f66afa8",
    "title": "Kiểm tra kiến thức Spring Boot 4.x Virtual Threads",
    "durationMinutes": 30,
    "totalQuestions": 10,
    "passingPercentage": 70.0
  }
]
```
