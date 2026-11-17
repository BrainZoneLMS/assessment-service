# Phao Cứu Sinh Bảo Vệ Đồ Án & Phỏng Vấn Tuyển Dụng — Assessment Service

> Cẩm nang phản xạ nhanh: Tổng hợp 5 câu hỏi "chí mạng" của Giảng viên hội đồng và Nhà tuyển dụng kèm câu trả lời mẫu chuẩn Senior Architect.

---

### Câu 1: "Làm thế nào để hệ thống ngăn chặn việc học viên F12 bật DevTools để soi đáp án đúng của bài trắc nghiệm?"
* **Từ khóa ăn điểm:** `Zero Data Leakage`, `DTO Projection`, `Data Masking`, `Defense in Depth`.
* **Câu trả lời mẫu:**
  > *"Dạ thưa thầy/cô, để triệt tiêu hoàn toàn gian lận bằng F12 Network tab, em áp dụng nguyên tắc **Zero Data Leakage (`BR-QUIZ-04`)**:  
  > Khi học viên bắt đầu làm bài, API `POST /quizzes/{id}/attempts` chỉ trả về `questionId`, `content`, danh sách `answers` (gồm `answerId` và `content`). **Tuyệt đối không gửi kèm trường `is_correct` hay `explanation`** trong JSON response.  
  > Ở tầng mã nguồn, em dùng Java DTO Projection riêng biệt cho giai đoạn làm bài (`QuizQuestionResponse`). Đáp án đúng và lời giải thích chỉ được truy xuất và gửi về duy nhất khi học viên đã nộp bài thành công qua endpoint `GET /attempts/{id}/result`. Dù học viên có soi code JavaScript hay chặn bắt gói tin HTTP thì cũng không thể thấy đáp án đúng trước khi nộp bài."*

---

### Câu 2: "Nếu học viên cố tình chỉnh lùi giờ trên máy tính của họ để kéo dài thời gian làm bài thì sao?"
* **Từ khóa ăn điểm:** `Server-authoritative Timer`, `15s Grace Period`, `Network Latency Compensation`, `Database Timestamp`.
* **Câu trả lời mẫu:**
  > *"Dạ, hệ thống áp dụng cơ chế **Server-authoritative Timer (`BR-QUIZ-01`)**.  
  > Thời gian bắt đầu `started_at` và thời hạn hết giờ `expires_at` được tính bằng đồng hồ máy chủ (`CURRENT_TIMESTAMP`) và lưu cố định vào PostgreSQL ngay khi tạo lượt thi. Phía client Web/Mobile chỉ hiển thị đồng hồ đếm ngược mang tính tham khảo UX.  
  > Khi học viên bấm nộp bài, server kiểm tra: nếu `submitted_at > expires_at + 15s` thì server từ chối nhận bài và đánh dấu hết giờ. Khoảng thời gian **15 giây ân hạn (Grace Period)** được em thiết kế có chủ đích để bù đắp độ trễ mạng khi học viên nộp bài ở những giây cuối cùng. Như vậy, học viên có chỉnh giờ máy tính thành năm 2030 thì cũng không thể đánh lừa được server."*

---

### Câu 3: "Nếu học viên làm bài được 1 nửa rồi tắt máy tính bỏ dở (Orphan Attempts) thì lượt thi đó xử lý thế nào?"
* **Từ khóa ăn điểm:** `Scheduled Background Task`, `Auto-submit Policy`, `Transactional Outbox`.
* **Câu trả lời mẫu:**
  > *"Dạ, nếu học viên tắt trình duyệt bỏ dở, hệ thống có một tác vụ định kỳ **Scheduled Task (chạy mỗi 5 phút)**.  
  > Task này sẽ quét các bản ghi `quiz_attempts` ở trạng thái `IN_PROGRESS` mà thời gian hiện tại đã vượt quá `expires_at + 60s`. Hệ thống tự động chuyển trạng thái thành `AUTO_SUBMITTED`, tự động chấm điểm cho các câu trả lời mà học viên đã lưu tạm trước đó (qua endpoint lưu draft), tính tổng điểm và phát tán sự kiện hoàn thành sang RabbitMQ. Điều này đảm bảo không có phiên thi nào bị treo vô tận và kết quả luôn được đồng bộ sang Enrollment Service."*

---

### Câu 4: "Tại sao không để Enrollment Service và Assessment Service gộp chung vào 1 Database, mà lại tách riêng rồi gọi Feign Client?"
* **Từ khóa ăn điểm:** `Database-per-service`, `Single Responsibility Principle (SRP)`, `Loose Coupling`, `Independent Scalability`.
* **Câu trả lời mẫu:**
  > *"Dạ, đây là quyết định kiến trúc cốt lõi theo nguyên tắc **Database-per-service**:  
  > Assessment Service có tính chất chịu tải đột biến rất cao (Traffic Spike) vào các đợt thi học kỳ hoặc thi thử trắc nghiệm (hàng chục nghìn lượt nộp bài, đọc ghi liên tục vào bảng `student_answers`). Trong khi đó, Enrollment Service cần tính ổn định cao để duy trì khóa phân tán Redis và cấp chứng chỉ.  
  > Nếu gộp chung CSDL, khi nghẽn tải thi trắc nghiệm sẽ làm treo luôn toàn bộ hệ thống phát video và ghi danh. Tách riêng giúp hai service có thể scale độc lập (ví dụ scale Assessment lên 5 replicas trong giờ thi mà không ảnh hưởng tới Enrollment). Mối quan hệ giữa 2 service được chuẩn hóa qua **OpenFeign Client** với cơ chế **Resilience4j Circuit Breaker (Fail-Closed)** để đảm bảo an toàn."*

---

### Câu 5: "Nếu học viên thi lại 3 lần, làm sao hệ thống vừa lưu được lịch sử từng lần thi, vừa đảm bảo ghi nhận điểm cao nhất vào tiến độ tốt nghiệp?"
* **Từ khóa ăn điểm:** `Best Score Invariant (`BR-QUIZ-03`)`, `Audit Trail`, `Attempt History`.
* **Câu trả lời mẫu:**
  > *"Dạ, theo quy tắc `BR-QUIZ-03`, em thiết kế bảng `quiz_attempts` lưu vết toàn bộ lịch sử từng lần thi (điểm số, thời gian, câu trả lời) để phục vụ việc học viên xem lại bài thi và giảng viên kiểm toán phổ điểm.  
  > Tuy nhiên, khi xuất bản sự kiện `lms.assessment.quiz.passed` sang RabbitMQ cho Enrollment Service, payload luôn tính toán trường `bestScore = MAX(attempt_scores)`. Nếu lần thi thứ 2 học viên chỉ được 60 điểm (thấp hơn lần 1 được 80 điểm), hệ thống vẫn bảo toàn 80 điểm làm kết quả chính thức cho tiến độ tốt nghiệp của khóa học."*
