# Hợp Đồng Sự Kiện RabbitMQ — Assessment Service

> Áp dụng theo `ADR-001` (Event Naming & Standard Envelope) và `ADR-002` (Transactional Outbox).

---

## 1. Cấu Trúc Message Envelope Chuẩn (7 Trường Bắt Buộc)

```json
{
  "eventId": "f1a2b3c4-d5e6-7a8b-9c0d-1e2f3a4b5c6d",
  "eventType": "lms.assessment.quiz.submitted",
  "aggregateType": "QUIZ_ATTEMPT",
  "aggregateId": "e1f2a3b4-5c6d-7e8f-9a0b-1c2d3e4f5a6b",
  "timestamp": "2026-10-01T09:25:30Z",
  "version": 1,
  "payload": { ... }
}
```

---

## 2. Sự Kiện Xuất Bản (Published Events)

### 2.1. `lms.assessment.quiz.submitted`
* **Exchange:** `lms.events` (Topic)
* **Routing Key:** `lms.assessment.quiz.submitted`
* **Trigger:** Khi học viên nộp bài thi thành công (hoặc hệ thống auto-submit khi hết giờ).
* **Payload:**
```json
{
  "attemptId": "e1f2a3b4-5c6d-7e8f-9a0b-1c2d3e4f5a6b",
  "quizId": "b1c2d3e4-f5a6-7b8c-9d0e-1f2a3b4c5d6e",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "courseId": "8fa85f64-5717-4562-b3fc-2c963f66afa7",
  "totalPoints": 8.0,
  "maxPoints": 10.0,
  "percentage": 80.0,
  "isPassed": true,
  "submittedAt": "2026-10-01T09:25:30Z"
}
```

### 2.2. `lms.assessment.quiz.passed`
* **Exchange:** `lms.events` (Topic)
* **Routing Key:** `lms.assessment.quiz.passed`
* **Trigger:** Khi bài thi có `percentage >= passingPercentage`.
* **Consumer chính:** `enrollment-service` lắng nghe sự kiện này để cập nhật tiến độ `quiz_progress` và kiểm tra điều kiện tốt nghiệp!
* **Payload:**
```json
{
  "quizId": "b1c2d3e4-f5a6-7b8c-9d0e-1f2a3b4c5d6e",
  "studentId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "courseId": "8fa85f64-5717-4562-b3fc-2c963f66afa7",
  "bestScore": 80.0,
  "passedAt": "2026-10-01T09:25:30Z"
}
```

---

## 3. Sự Kiện Tiêu Thụ (Subscribed Events)

### 3.1. `lms.course.course.deleted`
* **Nguồn phát:** `course-service`
* **Hành vi xử lý:** Đánh dấu lưu trữ (Archived) các Quiz và Ngân hàng câu hỏi liên kết với khóa học bị xóa.
