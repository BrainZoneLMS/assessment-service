# Quy Tắc Nghiệp Vụ Bất Biến — Assessment Service

> Tài liệu quy chuẩn hóa toàn bộ các Business Invariants áp dụng trên `assessment-service`, trích xuất trực tiếp từ `REQ-001` (SRS), `DES-001`, và `DES-SRV-05`.

---

## 1. Kiểm Soát Thời Gian Chuẩn Phía Máy Chủ & Tự Động Thu Bài (`BR-QUIZ-01`)
* **Server-authoritative Timer:**
  - Thời gian bắt đầu làm bài (`started_at`) và thời hạn kết thúc bắt buộc (`expires_at = started_at + duration_minutes`) được tính toán và lưu cố định tại cơ sở dữ liệu máy chủ ngay khi tạo phiên làm bài `POST /api/v1/quizzes/{id}/attempts`.
  - Tuyệt đối không tin cậy thời gian hoặc đồng hồ từ trình duyệt/thiết bị của học viên (chống gian lận chỉnh giờ hệ điều hành).
* **Quy tắc Thu Bài & Ân hạn Mạng (15s Grace Period):**
  - Khi học viên bấm nộp bài `POST /api/v1/quizzes/attempts/{attemptId}/submit`:
    $$\text{is_valid_submission} \iff \text{submitted_at} \le (\text{expires_at} + 15\text{ seconds})$$
  - Khoảng thời gian **15 giây ân hạn (Grace Period)** được thiết kế để bù đắp độ trễ đường truyền mạng (Network Latency) hoặc lag kết nối khi học viên nộp bài ở những giây cuối cùng.
  - Nếu `submitted_at > expires_at + 15s`: Hệ thống tự động chuyển trạng thái `attempt` thành `EXPIRED` hoặc `AUTO_SUBMITTED`, chỉ chấm điểm cho các câu hỏi học viên đã chọn trước mốc thời gian hết giờ.
* **Tự động đóng bài thi bị bỏ dở (Orphan Attempts):**
  - Scheduled Task (mỗi 5 phút) quét các bản ghi `quiz_attempts` ở trạng thái `IN_PROGRESS` mà `CURRENT_TIMESTAMP > expires_at + 60s` $\rightarrow$ Tự động chuyển thành `AUTO_SUBMITTED` và chấm điểm các câu đã lưu tạm.

---

## 2. Tiêu Chuẩn Đạt & Bảo Toàn Điểm Cao Nhất (`BR-QUIZ-02` & `BR-QUIZ-03`)
* **Tiêu chuẩn đạt (Passing Threshold):**
  - Học viên hoàn thành bài Quiz khi và chỉ khi:
    $$\text{score_percentage} \ge \text{passing_score_percentage} \quad (\text{Mặc định: } \ge 70.0\%)$$
  - Khi học viên đạt PASS: Trạng thái `is_passed = true`, xuất bản sự kiện `lms.assessment.quiz.passed` sang RabbitMQ để Enrollment Service cập nhật tiến độ tốt nghiệp.
* **Bảo toàn điểm cao nhất (Best Score Preservation):**
  - Học viên được phép thi lại trong giới hạn số lượt cho phép (`max_retakes`).
  - Hệ thống lưu trữ đầy đủ lịch sử từng lần thi (`quiz_attempts`), nhưng điểm số chính thức và trạng thái hoàn thành phản ánh lên tiến độ khóa học luôn là:
    $$\text{Official Score} = \max(\text{score}_{\text{attempt}_1}, \text{score}_{\text{attempt}_2}, \dots, \text{score}_{\text{attempt}_n})$$
  - Một lần thi sau dù bị điểm thấp hơn cũng **tuyệt đối không được đè mất kết quả cao hơn** đã đạt trước đó.

---

## 3. Cơ Chế Chống Gian Lận Tuyệt Đối (Anti-Cheat & Zero Data Leakage - `BR-QUIZ-04`)
* **Zero Data Leakage (Không lộ dữ liệu nhạy cảm):**
  - Khi tạo lượt thi mới (`POST /attempts`) hoặc lấy thông tin đề thi đang làm dở:
    - JSON phản hồi trả về danh sách câu hỏi và các lựa chọn đáp án.
    - **TUYỆT ĐỐI KHÔNG chứa trường `is_correct` hay `explanation`**.
    - Việc để lộ `is_correct: true/false` trong API response khi đang làm bài bị coi là **Lỗi An Ninh Nghiêm Trọng (Critical Vulnerability)** vì học viên có thể mở DevTools F12 Network để soi đáp án.
* **Xáo trộn ngẫu nhiên theo Lượt thi (Randomized Shuffling):**
  - Mỗi lượt thi `attempt_id` sinh ra một thứ tự câu hỏi và thứ tự các đáp án (A, B, C, D) hoàn toàn khác nhau.
  - Thứ tự xáo trộn phải được lưu vết cố định theo `attempt_id` để khi học viên reload trang hoặc chuyển đổi thiết bị thì thứ tự câu hỏi trong phiên thi đó vẫn giữ nguyên nhất quán.
* **Công bố kết quả & Giải thích:**
  - Chỉ khi lượt thi đã chuyển sang trạng thái cuối cùng (`SUBMITTED`, `AUTO_SUBMITTED`, `GRADED`), API tra cứu chi tiết kết quả `GET /attempts/{id}/result` mới được phép trả về đáp án đúng và lời giải thích.

---

## 4. Ràng Buộc Kiểm Soát Ghi Danh (Enrollment Guard)
* Trước khi khởi tạo lượt thi mới:
  - Bắt buộc gọi OpenFeign sang `enrollment-service`:
    ```http
    GET /internal/enrollments/check?studentId={studentId}&courseId={courseId}&quizId={quizId}
    ```
  - Kiểm tra 2 điều kiện:
    1. `isEnrolled == true`: Học viên đã chính thức ghi danh vào khóa học.
    2. `isUnlocked == true`: Bài Quiz đã được mở khóa theo quy tắc học tuần tự (Sequential Lock).
  - Nếu vi phạm $\rightarrow$ Ném ngoại lệ `AccessDeniedException` trả về HTTP 403 Forbidden theo chuẩn RFC 7807 (`ENROLLMENT_REQUIRED` hoặc `QUIZ_LOCKED_SEQUENTIALLY`).
