---
id: DES-SRV-05
type: design
title: Đặc tả Thiết kế Chi tiết Assessment Service (Service Design Specification)
status: draft
version: 0.3
last_updated: 2026-10-07
relates_to: [DES-001, REQ-001, REF-003, ADR-001, ADR-002, ADR-003, ADR-004, ADR-005, ADR-007, ADR-008, ADR-009, UC-INS-05, UC-INS-06, UC-STU-04, UC-STU-07, UC-STU-08, UC-INS-10, DES-SRV-04]
---

# DES-SRV-05 — ĐẶC TẢ THIẾT KẾ CHI TIẾT ASSESSMENT SERVICE

> **Mục đích:** Tài liệu này đặc tả chi tiết kiến trúc tầng dịch vụ của **Assessment Service** (`DES-SRV-05`), chịu trách nhiệm quản lý ngân hàng câu hỏi trắc nghiệm, thiết lập cấu hình đề thi Quiz, vận hành động cơ đếm ngược thời gian làm bài, xáo trộn đề thi chống gian lận, tự động thu bài khi hết giờ, chấm điểm tức thì và lưu vết lịch sử làm bài. Tài liệu tuân thủ nghiêm ngặt biểu mẫu chuẩn [REF-003](TEMPLATE_SERVICE_DESIGN.md), các quyết định kiến trúc từ [ADR-001](../adr/ADR-001.md) đến [ADR-009](../adr/ADR-009.md) và Sequence Diagram §3.3.3 trong [DES-001](../DES-001.md).

---

## Mục lục (Table of Contents) {#table-of-contents}

* 1. [Tổng quan & Ranh giới Dịch vụ (Service Overview & Boundary)](#section-1-overview)
  * 1.1. [Mục đích Dịch vụ (Purpose)](#overview-purpose)
  * 1.2. [Ranh giới Trách nhiệm (Responsibilities & Boundary)](#overview-boundary)
  * 1.3. [Công nghệ & Ánh xạ Cổng Dịch vụ (Tech Stack & Port Mapping)](#overview-techstack)
* 2. [Bản đồ Use Cases & Luồng Nghiệp vụ (Use Cases Mapping)](#section-2-usecases)
  * 2.1. [Nhóm Use Cases Chủ trì Trực tiếp (Primary Owner — 4 UCs)](#usecases-primary)
  * 2.2. [Nhóm Use Cases Tham gia Phối hợp (Collaborator — 2 UCs)](#usecases-collaborator)
* 3. [Thiết kế Cơ sở Dữ liệu Cấp Dịch vụ (Database Design)](#section-3-database)
  * 3.1. [Sơ đồ Thực thể Quan hệ (Mermaid ERD)](#database-erd)
  * 3.2. [Đặc tả Chi tiết Các Bảng Dữ liệu (Schema Tables)](#database-tables)
  * 3.3. [Chiến lược Chỉ mục Tối ưu (Indexing Strategy)](#database-indexes)
* 4. [Quy tắc Nghiệp vụ & Bất biến Miền (Business Invariants)](#section-4-invariants)
  * 4.1. [Danh mục Quy tắc Nghiệp vụ Trọng yếu](#business-rules)
  * 4.2. [Cơ chế Hoạt động của Động cơ Thi Trắc nghiệm (Quiz Engine Mechanics)](#quiz-engine-mechanics)
  * 4.3. [Xử lý Tình huống Biên (Edge Cases)](#edge-cases)
* 5. [Hợp đồng RESTful API Chính (API Contracts)](#section-5-api)
  * 5.1. [Danh mục Public REST APIs (`/api/v1/**`)](#api-public-list)
  * 5.2. [Danh mục Internal OpenFeign APIs (`/internal/**`)](#api-internal-list)
  * 5.3. [Đặc tả Chi tiết Từng Endpoint Cốt lõi](#api-endpoint-details)
* 6. [Giao tiếp Liên Dịch vụ & Xử lý Bất đồng bộ (Inter-service Communication)](#section-6-communication)
  * 6.1. [Sự kiện Xuất bản qua RabbitMQ (Published Events)](#events-published)
  * 6.2. [Sự kiện Tiêu thụ từ RabbitMQ (Subscribed Events)](#events-subscribed)
  * 6.3. [Lời gọi Đồng bộ OpenFeign Ra Ngoài (Outbound REST Calls)](#openfeign-outbound)
  * 6.4. [Tích hợp Lưu trữ Đối tượng MinIO S3 (Object Storage)](#minio-storage)
  * 6.5. [Sơ đồ Tuần tự Thực thi & Đối soát Phân định Mã lỗi](#sequence-and-error-audit)
* 7. [Bảo mật, Bộ nhớ đệm & Khả năng Phục hồi (NFR & Resilience)](#section-7-nfr)
  * 7.1. [Bảo mật & Phân quyền Truy cập (Security, RBAC & Zero Data Leakage)](#security-rbac)
    * 7.1.1. [Xác thực Stateless JWT & Cách ly Mạng Zero Trust](#security-jwt-zerotrust)
    * 7.1.2. [Phân quyền Phương thức (Method-Level RBAC)](#security-rbac-methods)
    * 7.1.3. [Kiểm tra Quyền Sở hữu Tài nguyên (Resource Ownership)](#security-ownership)
    * 7.1.4. [Bảo mật Chống Lộ Đề thi & Đáp án (Zero Data Leakage)](#security-zero-leakage)
    * 7.1.5. [Chống Tua Giờ Máy Khách & Quyền Thẩm định Thời gian](#security-time-authority)
  * 7.2. [Chiến lược Bộ nhớ đệm Redis & Tối ưu Thông lượng (Redis Caching Strategy)](#redis-caching)
    * 7.2.1. [Cấu hình Phân bổ Khóa Bộ đệm (Key Patterns & TTL)](#redis-keys-ttl)
    * 7.2.2. [Khóa Phân tán Redis Mutex Chống Race Condition](#redis-distributed-lock)
    * 7.2.3. [Khả năng Chịu lỗi Redis (Fail-Open Graceful Degradation)](#redis-resilience)
  * 7.3. [Cấu hình Luồng Ảo Java 21 & Xử lý Đồng thời (Virtual Threads per ADR-007)](#virtual-threads)
  * 7.4. [Khả năng Quan sát & Đo lường Giám sát (Observability & Actuator per ADR-004)](#observability-metrics)
  * 7.5. [Khả năng Chịu lỗi & Từ điển Mã lỗi RFC 7807 (Problem Details & Error Dictionary)](#resilience-errors)

---

## 1. Tổng quan & Ranh giới Dịch vụ (Service Overview & Boundary) {#section-1-overview}

### 1.1. Mục đích Dịch vụ (Purpose) {#overview-purpose}
**Assessment Service** là một trong các dịch vụ nghiệp vụ cốt lõi (Core Microservices) thuộc hệ sinh thái LMS, chuyên trách về đo lường và đánh giá năng lực học tập của học viên. Dịch vụ đóng vai trò là động cơ khảo thí tự động (Automated Examination Engine), cung cấp công cụ cho Giảng viên xây dựng ngân hàng câu hỏi đa dạng, linh hoạt thiết lập các bài kiểm tra trắc nghiệm gắn với chương mục khóa học, đồng thời mang đến môi trường thi trực tuyến nghiêm ngặt, công bằng, chống gian lận (shuffling, server-side timer) và phản hồi kết quả chấm điểm tức thì cho Học viên.

### 1.2. Ranh giới Trách nhiệm (Responsibilities & Boundary) {#overview-boundary}

#### Thuộc trách nhiệm của dịch vụ (In-Scope Domain — Single Source of Truth):
* **Quản lý Ngân hàng Câu hỏi (Question Bank Management):** Phân loại, lưu trữ và biên tập câu hỏi theo các định dạng chuẩn: Một lựa chọn (`SINGLE_CHOICE`), Nhiều lựa chọn (`MULTIPLE_CHOICE`), và Đúng/Sai (`TRUE_FALSE`) kèm các phương án trả lời và giải thích đáp án chi tiết.
* **Cấu hình Bài kiểm tra Quiz (Quiz Configuration):** Thiết lập tiêu đề, mô tả, gắn bài thi vào khóa học/chương mục (lưu `course_id`, `chapter_id` logic), cấu hình thời lượng (`duration_minutes`), ngưỡng điểm đạt (`passing_score_percent`), và số lượt làm lại tối đa (`max_retakes`).
* **Động cơ Thi Trực tuyến & Đếm ngược (Examination Engine & Countdown Timer):** Khởi tạo phiên làm bài thi (`quiz_attempts`), xáo trộn ngẫu nhiên thứ tự câu hỏi và phương án (`BR-QUIZ-04`), đồng bộ mốc thời gian hết hạn (`expires_at`) tại server, và kích hoạt cơ chế tự động thu bài khi hết giờ (`BR-QUIZ-01`).
* **Động cơ Chấm điểm Tự động (Automated Grading Engine):** So khớp đáp án của học viên với đáp án chuẩn, tính toán điểm số tức thì, xác định kết quả Đạt/Không đạt (`BR-QUIZ-02`), cập nhật điểm số cao nhất (`best_score` theo `BR-QUIZ-03`), và cung cấp giải thích chi tiết sau khi nộp bài.
* **Lưu trữ Lịch sử Làm bài (Attempt History):** Lưu vết toàn bộ các lần nộp bài của học viên, các phương án đã chọn, thời gian làm bài thực tế để phục vụ tra cứu và phúc tra.
* **Xuất bản Sự kiện Đánh giá (Event Publishing):** Phát hành sự kiện duy nhất **`QUIZ_SUBMITTED`** lên RabbitMQ (qua Outbox pattern) để Enrollment Service cập nhật tiến độ học tập và cấp chứng chỉ khi thỏa mãn điều kiện.
* **Báo cáo Khảo thí Nội bộ (Assessment Analytics):** Cung cấp các endpoint nội bộ tổng hợp phổ điểm thi, tỷ lệ đạt/trượt và phân tích tỷ lệ đúng/sai của từng câu hỏi phục vụ Giảng viên (`UC-INS-10`).

#### Không thuộc trách nhiệm của dịch vụ (Out-of-Scope / Hand-off):
* **Không thực hiện xác thực chữ ký JWT hay quản lý phiên đăng nhập:** Trách nhiệm giải mã và thẩm định tính hợp lệ của JWT Token thuộc về **API Gateway** ([ADR-005](../adr/ADR-005.md), [DES-001](../DES-001.md) §5.1). Assessment Service là Resource Server nội bộ, chỉ tiếp nhận danh tính và vai trò người dùng đã được Gateway thẩm định qua HTTP Headers chuẩn hóa (`X-User-Id`, `X-User-Roles`).
* **Không quản lý cấu trúc khóa học hay video bài giảng:** Giao phó hoàn toàn cho **Course & Content Service** (`DES-SRV-02`). Assessment Service chỉ lưu các định danh logic `course_id` và `chapter_id`.
* **Không quản lý quyền ghi danh hay trạng thái khóa học:** Assessment Service không trực tiếp kiểm tra CSDL học viên, mà bắt buộc phải gọi đồng bộ OpenFeign sang **Enrollment Service** (`GET /internal/enrollments/check`) theo cơ chế Fail-Closed trước khi cho phép mở đề thi.
* **Không lưu trữ tiến độ khóa học hay tính tỷ lệ % hoàn thành:** Giao phó hoàn toàn cho **Enrollment & Progress Service** (`DES-SRV-04`). Assessment chỉ xuất bản sự kiện `QUIZ_SUBMITTED`.
* **Không cấp Giấy chứng nhận hoàn thành:** Việc thẩm định tốt nghiệp và cấp chứng chỉ thuộc thẩm quyền duy nhất của Enrollment Service.
* **Không trực tiếp gửi email thông báo kết quả thi:** Việc gửi email/thông báo giao dịch do **Notification Service** (`DES-SRV-06`) đảm nhiệm sau khi nhận sự kiện.

### 1.3. Công nghệ & Ánh xạ Cổng Dịch vụ (Tech Stack & Port Mapping) {#overview-techstack}
* **Ngôn ngữ & Nền tảng:** Java 21 (LTS) với Project Loom Virtual Threads (`ADR-007`).
* **Framework:** Spring Boot 4.x / Spring Cloud 2025.x (Spring WebMVC, Spring Data JPA, Spring Validation).
* **Cơ sở dữ liệu:** PostgreSQL 16 (`assessment_db`, container `postgres_assess`), kết nối qua HikariCP (Port nội bộ `5432`).
* **Message Broker:** RabbitMQ 3.13+ (Virtual host `/lms`, Topic Exchange `lms.events`, Port nội bộ `5672`).
* **Client Giao tiếp Đồng bộ:** OpenFeign tích hợp Resilience4j (Circuit Breaker, Timeout, Fail-Closed theo `ADR-003`).
* **Cổng Container Nội bộ:** `8084` (Ánh xạ qua Docker network `lms-app-net`, không mở port trực tiếp ra host máy chủ - theo `DES-001` §5.2 và `ADR-008`).
* **Phân vùng Mạng Docker:** Tham gia đồng thời 2 mạng nội bộ:
  * `lms-app-net`: Tiếp nhận định tuyến từ API Gateway, gọi đồng bộ OpenFeign tới Enrollment Service, và kết nối RabbitMQ.
  * `lms-data-net`: Mạng cách ly Zero-Trust kết nối trực tiếp JDBC tới CSDL PostgreSQL `postgres_assess` (:5432).
* **Giám sát & Đo lường:** Spring Boot Actuator (`GET /actuator/health`, `GET /actuator/prometheus` theo `ADR-004`).

---

## 2. Bản đồ Use Cases & Luồng Nghiệp vụ (Use Cases Mapping) {#section-2-usecases}

Theo ma trận phân bổ trách nhiệm kiến trúc tại [DES-001 §8.3 (Traceability Matrix)](../DES-001.md#L1672) và tài liệu yêu cầu [02_SRS.md](../../requirements/02_SRS.md), **Assessment Service** chịu trách nhiệm chính (**Primary Owner**) đối với **4 Use Cases** cốt lõi của Học viên và Giảng viên, đồng thời giữ vai trò "Cung cấp số liệu & Đồng bộ tiến độ" (**Collaborator / Event & Metrics Provider**) cho **2 Use Cases** liên dịch vụ:

### 2.1. Nhóm Use Cases Chủ trì Trực tiếp (Primary Owner — 4 UCs) {#usecases-primary}

| Mã Use Case | Tên Use Case | Vai trò Thực hiện | Độ Phức tạp (Tier) | Trọng tâm Xử lý Kỹ thuật |
| :--- | :--- | :---: | :---: | :--- |
| **`UC-INS-05`** | **Quản lý ngân hàng câu hỏi trắc nghiệm** | Instructor | Thấp<br>*(Tier 3)* | • Thẩm định quyền sở hữu tài nguyên: Giảng viên chỉ được xem/sửa ngân hàng câu hỏi do chính mình tạo lập (`instructor_id == X-User-Id`).<br>• CRUD ngân hàng câu hỏi (`question_banks`) và các câu hỏi (`questions`, `answers`).<br>• Hỗ trợ 3 định dạng: `SINGLE_CHOICE`, `MULTIPLE_CHOICE`, `TRUE_FALSE`.<br>• Kiểm tra tính hợp lệ dữ liệu: `SINGLE_CHOICE` và `TRUE_FALSE` bắt buộc có duy nhất 1 đáp án đúng; `MULTIPLE_CHOICE` có $\ge 1$ đáp án đúng.<br>• **Bảo vệ toàn vẹn dữ liệu:** Tuyệt đối chặn xóa (Hard Delete) câu hỏi đang được liên kết trong các bài thi Quiz (`quiz_questions`). |
| **`UC-INS-06`** | **Thiết lập & Cấu hình bài kiểm tra Quiz** | Instructor | Trung bình<br>*(Tier 2)* | • Tạo lập cấu hình bài thi (`quizzes`) gắn với `course_id` và `chapter_id` logic.<br>• Chọn và gắn các câu hỏi từ ngân hàng (`quiz_questions`) kèm trọng số điểm (`points`). Tự động tính tổng điểm tối đa (`max_score`).<br>• Cấu hình các tham số khảo thí: Thời lượng `duration_minutes` (> 0), điểm chuẩn đạt `passing_score_percent` (mặc định 70%), và số lượt làm lại tối đa `max_retakes` ($0$ = không giới hạn).<br>• **Quy tắc đóng băng đề thi:** Ngăn chặn sửa đổi danh sách câu hỏi hoặc cấu trúc điểm số khi Quiz đã chuyển sang trạng thái `PUBLISHED` hoặc đã phát sinh lượt làm bài (`quiz_attempts`). |
| **`UC-STU-07`** | **Làm bài kiểm tra trắc nghiệm (Quiz)** | Student | Cao<br>*(Tier 1)* | • **Kiểm soát quyền thi & Mở khóa tuần tự:** Gọi OpenFeign sang Enrollment Service (`GET /internal/enrollments/check?studentId=...&courseId=...&quizId=...`) theo cơ chế **Fail-Closed** để xác thực ghi danh và điều kiện Sequential Lock (`isUnlocked = true` theo `FR-ENROLL-02`).<br>• Kiểm tra số lượt thi đã dùng so với `max_retakes` (`BR-QUIZ-03`).<br>• **Single Active Attempt Enforcement:** Kiểm tra nếu học viên đang có attempt trạng thái `IN_PROGRESS` chưa hết giờ thì trả về phiên thi hiện tại, ngăn chặn gian lận tạo nhiều phiên thi đồng thời.<br>• Khởi tạo bản ghi `quiz_attempts`, tính toán mốc hết giờ cố định tại server: `expires_at = started_at + duration_minutes`.<br>• Xáo trộn ngẫu nhiên thứ tự câu hỏi và phương án (`BR-QUIZ-04`).<br>• **Bảo mật Zero Data Leakage:** Lọc bỏ hoàn toàn các trường nhạy cảm (`is_correct`, `explanation`) khỏi DTO trả về cho học viên khi đang làm bài. |
| **`UC-STU-08`** | **Nộp bài, Chấm điểm & Xem lịch sử làm bài** | Student | Cao<br>*(Tier 2)* | • Tiếp nhận bài nộp chủ động (`/submit`) hoặc tự động khi hết giờ (`/auto-submit` theo `BR-QUIZ-01`). Áp dụng cơ chế **Grace Period** 15 giây bù trừ độ trễ mạng khi kiểm tra `now() <= expires_at + 15s`.<br>• **Xử lý Idempotent Submit:** Chống nộp bài lặp lại (nếu attempt đã `SUBMITTED` hoặc `GRADED` thì trả về kết quả đã chấm trước đó, không chấm lại).<br>• Tự động chấm điểm tức thì theo đáp án chuẩn; xác định kết quả Đạt/Không đạt ($\ge 70\%$ theo `BR-QUIZ-02`).<br>• Tính toán và cập nhật điểm số cao nhất (**Best Score** theo `BR-QUIZ-03`).<br>• Ghi bản ghi Outbox trong cùng transaction để phát hành duy nhất sự kiện **`QUIZ_SUBMITTED`** lên RabbitMQ.<br>• Cho phép học viên tra cứu lịch sử làm bài và xem chi tiết bài thi kèm đáp án đúng và giải thích. |

### 2.2. Nhóm Use Cases Tham gia Phối hợp (Collaborator / Event & Metrics Provider — 2 UCs) {#usecases-collaborator}

| Mã Use Case | Tên Use Case | Primary Service | Vai trò Actor | Độ Phức tạp (Tier) | Trọng tâm Phối hợp Kỹ thuật của Assessment Service |
| :--- | :--- | :--- | :---: | :---: | :--- |
| **`UC-STU-04`** | **Học tập theo mở khóa tuần tự (Sequential Lock)** | Enrollment & Progress Service | Student | Trung bình<br>*(Tier 2)* | **Cung cấp Tín hiệu Hoàn thành Quiz:** Xuất bản sự kiện RabbitMQ `QUIZ_SUBMITTED` mang trạng thái `passed` và `score`. Enrollment Service tiêu thụ sự kiện này để cập nhật read-model `quiz_progress`, qua đó tự động mở khóa bài giảng/quiz kế tiếp trong tiến trình học tuần tự của học viên (`FR-ENROLL-02`). |
| **`UC-INS-10`** | **Xem Dashboard thống kê & Báo cáo** | Instructor Portal / Gateway BFF | Instructor | Trung bình<br>*(Tier 2)* | **Nhà cung cấp Dữ liệu Khảo thí Nội bộ:** Cung cấp Internal OpenFeign Endpoint `GET /internal/quizzes/{id}/analytics` tổng hợp phổ điểm thi (phân bố điểm), tỷ lệ Đạt/Trượt và phân tích tỷ lệ đúng/sai của từng câu hỏi để Giảng viên đánh giá chất lượng đề thi (`FR-ASSESS-06`), đảm bảo nguyên tắc Single Source of Truth. |

---

## 3. Thiết kế Cơ sở Dữ liệu Cấp Dịch vụ (Database Design) {#section-3-database}

Cơ sở dữ liệu độc lập của dịch vụ là **`assessment_db`** (PostgreSQL 16, container `postgres_assess`), tuân thủ triệt để nguyên tắc *Database-per-service* ([ADR-003](../adr/ADR-003.md)). Tuyệt đối không tạo Foreign Key vật lý sang các CSDL khác (`course_db`, `auth_db`, `enrollment_db`).

### 3.1. Sơ đồ Thực thể Quan hệ (Mermaid ERD) {#database-erd}

> **Mô hình Trực quan tương tác:** Toàn bộ sơ đồ CSDL `assessment_db` đã được thiết kế và đồng bộ hóa thành tệp Draw.io tại [`design/services/DES-SRV-05_Assessment_Service.drawio`](./DES-SRV-05_Assessment_Service.drawio). Nhà phát triển có thể mở trực tiếp trong VS Code (thông qua extension *Draw.io Integration*) hoặc import vào [diagrams.net](https://app.diagrams.net/) để xem chi tiết lược đồ bảng, thuộc tính, các phân vùng ranh giới và quan hệ Crow's Foot.

```mermaid
erDiagram
    QUESTION_BANKS ||--o{ QUESTIONS : "contains"
    QUESTIONS ||--o{ ANSWERS : "has"
    QUIZZES ||--o{ QUIZ_QUESTIONS : "includes"
    QUESTIONS ||--o{ QUIZ_QUESTIONS : "referenced_by"
    QUIZZES ||--o{ QUIZ_ATTEMPTS : "attempted_in"
    QUIZ_ATTEMPTS ||--o{ STUDENT_ANSWERS : "records"
    QUESTIONS ||--o{ STUDENT_ANSWERS : "answered_for"

    QUESTION_BANKS {
        uuid id PK
        uuid instructor_id "Indexed"
        varchar name
        text description
        boolean is_deleted "Cờ xóa mềm"
        timestamptz created_at
        timestamptz updated_at
    }

    QUESTIONS {
        uuid id PK
        uuid bank_id FK "Indexed"
        text question_text
        varchar question_type "CHECK Enum"
        text explanation "Lời giải thích đáp án"
        numeric default_points "Mặc định 1.00"
        boolean is_deleted "Cờ xóa mềm"
        timestamptz created_at
        timestamptz updated_at
    }

    ANSWERS {
        uuid id PK
        uuid question_id FK "Indexed"
        text answer_text
        boolean is_correct "Bảo mật nghiêm ngặt"
        integer display_order
        timestamptz created_at
        timestamptz updated_at
    }

    QUIZZES {
        uuid id PK
        uuid course_id "Indexed"
        uuid chapter_id "Indexed"
        varchar title
        text description
        integer duration_minutes "CHECK > 0"
        numeric passing_score_percent "CHECK 0..100"
        integer max_retakes "0 = không giới hạn"
        varchar status "CHECK DRAFT, PUBLISHED, ARCHIVED"
        timestamptz created_at
        timestamptz updated_at
    }

    QUIZ_QUESTIONS {
        uuid id PK
        uuid quiz_id FK "Indexed"
        uuid question_id FK "Indexed"
        integer question_order
        numeric points "Trọng số điểm"
    }

    QUIZ_ATTEMPTS {
        uuid id PK
        uuid quiz_id FK "Indexed"
        uuid student_id "Indexed"
        integer attempt_number "Lượt thi thứ N"
        varchar status "CHECK IN_PROGRESS, SUBMITTED..."
        integer version "Optimistic Locking (@Version)"
        timestamptz started_at
        timestamptz expires_at "Mốc hết giờ tại Server"
        timestamptz submitted_at
        numeric total_score "Điểm đạt được"
        numeric max_score "Tổng điểm tối đa"
        numeric score_percent "Tỷ lệ % điểm đạt"
        boolean passed "Trạng thái Đạt theo BR-QUIZ-02"
        timestamptz created_at
        timestamptz updated_at
    }

    STUDENT_ANSWERS {
        uuid id PK
        uuid attempt_id FK "Indexed"
        uuid question_id FK "Indexed"
        jsonb selected_answer_ids "Mảng UUID phương án chọn"
        boolean is_correct "Kết quả chấm từng câu"
        numeric score_earned "Điểm số đạt được"
        timestamptz answered_at
    }

    OUTBOX_EVENTS {
        uuid id PK
        varchar aggregate_type
        uuid aggregate_id
        varchar event_type "QUIZ_SUBMITTED"
        jsonb payload "Message Envelope 7 trường"
        varchar status "PENDING, PROCESSING, SENT, FAILED"
        timestamptz created_at
        timestamptz processed_at
    }
```

### 3.2. Đặc tả Chi tiết Các Bảng Dữ liệu (Schema Tables) {#database-tables}

#### 3.2.1. Bảng `question_banks`
* **Mô tả:** Nhóm hoặc thư mục ngân hàng câu hỏi do Giảng viên sở hữu để tái sử dụng câu hỏi cho nhiều bài thi khác nhau.

| Tên Cột | Kiểu Dữ liệu | Nullable | Khóa | Mặc định | Ý nghĩa & Ràng buộc nghiệp vụ |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | `UUID` | No | PK | `gen_random_uuid()` | Khóa chính định danh ngân hàng câu hỏi |
| `instructor_id` | `UUID` | No | — | — | Mã giảng viên sở hữu (Logic FK `auth_db.users`) |
| `name` | `VARCHAR(255)`| No | — | — | Tên ngân hàng câu hỏi (ví dụ: "Lập trình Java Cơ bản") |
| `description` | `TEXT` | Yes | — | `NULL` | Mô tả chi tiết về phạm vi kiến thức |
| `is_deleted` | `BOOLEAN` | No | — | `false` | Cờ xóa mềm (Soft Delete) bảo toàn toàn vẹn dữ liệu |
| `created_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm tạo |
| `updated_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm cập nhật cuối cùng |

#### 3.2.2. Bảng `questions`
* **Mô tả:** Chứa nội dung các câu hỏi trắc nghiệm thuộc ngân hàng câu hỏi.

| Tên Cột | Kiểu Dữ liệu | Nullable | Khóa | Mặc định | Ý nghĩa & Ràng buộc nghiệp vụ |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | `UUID` | No | PK | `gen_random_uuid()` | Khóa chính định danh câu hỏi |
| `bank_id` | `UUID` | No | FK | — | Khóa ngoại tham chiếu `question_banks(id)` |
| `question_text` | `TEXT` | No | — | — | Nội dung câu hỏi (hỗ trợ Markdown) |
| `question_type` | `VARCHAR(20)` | No | — | `'SINGLE_CHOICE'` | `CHECK (question_type IN ('SINGLE_CHOICE', 'MULTIPLE_CHOICE', 'TRUE_FALSE'))` |
| `explanation` | `TEXT` | Yes | — | `NULL` | Giải thích chi tiết đáp án (chỉ hiển thị sau khi nộp bài) |
| `default_points`| `NUMERIC(5,2)`| No | — | `1.00` | Điểm số mặc định, `CHECK (default_points > 0)` |
| `is_deleted` | `BOOLEAN` | No | — | `false` | Cờ xóa mềm (Soft Delete) phục vụ tra cứu lịch sử thi cũ |
| `created_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm tạo |
| `updated_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm cập nhật |

#### 3.2.3. Bảng `answers`
* **Mô tả:** Các phương án lựa chọn cho câu hỏi trắc nghiệm.
* **Cảnh báo Bảo mật:** Cột `is_correct` là tài sản bảo mật cao nhất, tuyệt đối không lộ ra client khi học viên đang làm bài.

| Tên Cột | Kiểu Dữ liệu | Nullable | Khóa | Mặc định | Ý nghĩa & Ràng buộc nghiệp vụ |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | `UUID` | No | PK | `gen_random_uuid()` | Khóa chính định danh phương án trả lời |
| `question_id` | `UUID` | No | FK | — | Khóa ngoại tham chiếu `questions(id)` ON DELETE CASCADE |
| `answer_text` | `TEXT` | No | — | — | Nội dung phương án lựa chọn |
| `is_correct` | `BOOLEAN` | No | — | `false` | Cờ xác định đây có phải đáp án đúng hay không |
| `display_order` | `INTEGER` | No | — | `0` | Thứ tự hiển thị mặc định của giảng viên |
| `created_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm tạo |
| `updated_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm cập nhật |

#### 3.2.4. Bảng `quizzes`
* **Mô tả:** Cấu hình đề thi kiểm tra Quiz gắn với một chương mục cụ thể của khóa học.

| Tên Cột | Kiểu Dữ liệu | Nullable | Khóa | Mặc định | Ý nghĩa & Ràng buộc nghiệp vụ |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | `UUID` | No | PK | `gen_random_uuid()` | Khóa chính định danh bài kiểm tra Quiz |
| `course_id` | `UUID` | No | — | — | Mã khóa học chứa bài quiz (Logic FK `course_db.courses`) |
| `chapter_id` | `UUID` | No | — | — | Mã chương mục chứa bài quiz (Logic FK `course_db.chapters`) |
| `title` | `VARCHAR(255)`| No | — | — | Tiêu đề bài kiểm tra (ví dụ: "Quiz Chương 1: Kiến trúc Microservices") |
| `description` | `TEXT` | Yes | — | `NULL` | Hướng dẫn hoặc lưu ý trước khi làm bài |
| `duration_minutes`| `INTEGER` | No | — | `15` | Thời gian làm bài tính bằng phút, `CHECK (duration_minutes > 0)` |
| `passing_score_percent`| `NUMERIC(5,2)`| No | — | `70.00` | Ngưỡng đạt, `CHECK (passing_score_percent >= 0 AND passing_score_percent <= 100)` |
| `max_retakes` | `INTEGER` | No | — | `3` | Số lượt thi lại tối đa, `CHECK (max_retakes >= 0)` (`0` = không giới hạn) |
| `status` | `VARCHAR(20)` | No | — | `'DRAFT'` | `CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))` |
| `created_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm tạo |
| `updated_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm cập nhật |

#### 3.2.5. Bảng `quiz_questions`
* **Mô tả:** Bảng liên kết định nghĩa danh sách câu hỏi được đưa vào bài thi Quiz cụ thể và trọng số điểm của từng câu.
* **Ràng buộc Toàn vẹn:** Cặp `(quiz_id, question_id)` là duy nhất (`UNIQUE`). Khóa ngoại `question_id` áp dụng `ON DELETE RESTRICT` để chặn xóa câu hỏi đang dùng trong đề thi.

| Tên Cột | Kiểu Dữ liệu | Nullable | Khóa | Mặc định | Ý nghĩa & Ràng buộc nghiệp vụ |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | `UUID` | No | PK | `gen_random_uuid()` | Khóa chính bảng liên kết |
| `quiz_id` | `UUID` | No | FK | — | Khóa ngoại tham chiếu `quizzes(id)` ON DELETE CASCADE |
| `question_id` | `UUID` | No | FK | — | Khóa ngoại tham chiếu `questions(id)` ON DELETE RESTRICT |
| `question_order`| `INTEGER` | No | — | `1` | Thứ tự câu hỏi mặc định trong đề thi gốc |
| `points` | `NUMERIC(5,2)`| No | — | `1.00` | Trọng số điểm câu hỏi, `CHECK (points > 0.00)` |

#### 3.2.6. Bảng `quiz_attempts`
* **Mô tả:** Lưu vết mỗi lượt tham gia làm bài thi của học viên, quản lý đồng hồ đếm ngược và kết quả chấm thi cuối cùng.

| Tên Cột | Kiểu Dữ liệu | Nullable | Khóa | Mặc định | Ý nghĩa & Ràng buộc nghiệp vụ |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | `UUID` | No | PK | `gen_random_uuid()` | Khóa chính định danh phiên làm bài |
| `quiz_id` | `UUID` | No | FK | — | Khóa ngoại tham chiếu `quizzes(id)` |
| `student_id` | `UUID` | No | — | — | Mã học viên làm bài (Logic FK `auth_db.users`) |
| `attempt_number`| `INTEGER` | No | — | `1` | Lượt thi thứ mấy của học viên, `CHECK (attempt_number >= 1)` |
| `status` | `VARCHAR(20)` | No | — | `'IN_PROGRESS'` | `CHECK (status IN ('IN_PROGRESS', 'SUBMITTED', 'TIMED_OUT', 'GRADED'))` |
| `version` | `INTEGER` | No | — | `0` | Khóa lạc quan (Optimistic Locking `@Version`) chống xung đột nộp bài |
| `started_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm bắt đầu tính giờ làm bài |
| `expires_at` | `TIMESTAMPTZ` | No | — | — | Thời điểm hết giờ làm bài được khóa cứng tại server |
| `submitted_at` | `TIMESTAMPTZ` | Yes | — | `NULL` | Thời điểm học viên nộp bài hoặc bị tự động thu bài |
| `total_score` | `NUMERIC(5,2)`| Yes | — | `NULL` | Điểm số đạt được sau khi chấm |
| `max_score` | `NUMERIC(5,2)`| Yes | — | `NULL` | Tổng điểm tối đa của đề thi |
| `score_percent` | `NUMERIC(5,2)`| Yes | — | `NULL` | Tỷ lệ % điểm đạt, `CHECK (score_percent >= 0 AND score_percent <= 100)` |
| `passed` | `BOOLEAN` | Yes | — | `NULL` | Đạt tiêu chuẩn hoàn thành bài thi hay không (`BR-QUIZ-02`) |
| `created_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm tạo bản ghi |
| `updated_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm cập nhật |

#### 3.2.7. Bảng `student_answers`
* **Mô tả:** Chi tiết các phương án mà học viên đã chọn cho từng câu hỏi trong phiên làm bài thi.
* **Ràng buộc:** Cặp `(attempt_id, question_id)` là duy nhất (`UNIQUE`).

| Tên Cột | Kiểu Dữ liệu | Nullable | Khóa | Mặc định | Ý nghĩa & Ràng buộc nghiệp vụ |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | `UUID` | No | PK | `gen_random_uuid()` | Khóa chính bản ghi câu trả lời |
| `attempt_id` | `UUID` | No | FK | — | Khóa ngoại tham chiếu `quiz_attempts(id)` ON DELETE CASCADE |
| `question_id` | `UUID` | No | FK | — | Khóa ngoại tham chiếu `questions(id)` |
| `selected_answer_ids`| `JSONB`| No | — | `'[]'::jsonb` | Mảng chứa các UUID phương án học viên đã chọn |
| `is_correct` | `BOOLEAN` | Yes | — | `NULL` | Kết quả đúng/sai sau khi chấm (`NULL` khi đang thi) |
| `score_earned` | `NUMERIC(5,2)`| Yes | — | `NULL` | Điểm đạt được của câu hỏi này (`NULL` khi đang thi) |
| `answered_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm ghi nhận đáp án |

#### 3.2.8. Bảng hạ tầng `outbox_events`
* **Mô tả:** Hiện thực Transactional Outbox Pattern ([ADR-002](../adr/ADR-002.md)) phục vụ xuất bản sự kiện duy nhất `QUIZ_SUBMITTED` lên RabbitMQ trong cùng transaction nghiệp vụ, chống mất mát thông điệp khi xảy ra sự cố mạng.

| Tên Cột | Kiểu Dữ liệu | Nullable | Khóa | Mặc định | Ý nghĩa & Ràng buộc nghiệp vụ |
| :--- | :--- | :---: | :---: | :--- | :--- |
| `id` | `UUID` | No | PK | `gen_random_uuid()` | Khóa chính bản ghi Outbox |
| `aggregate_type`| `VARCHAR(50)` | No | — | `'QUIZ_ATTEMPT'` | Tên thực thể Aggregate gốc |
| `aggregate_id` | `UUID` | No | — | — | Mã định danh của Aggregate (thường là `attempt_id`) |
| `event_type` | `VARCHAR(100)`| No | — | `'QUIZ_SUBMITTED'` | Tên sự kiện miền chuẩn hóa |
| `payload` | `JSONB` | No | — | — | Message Envelope chuẩn 7 trường theo [ADR-001](../adr/ADR-001.md) |
| `status` | `VARCHAR(20)` | No | — | `'PENDING'` | `CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED'))` |
| `created_at` | `TIMESTAMPTZ` | No | — | `CURRENT_TIMESTAMP` | Thời điểm phát sinh sự kiện |
| `processed_at` | `TIMESTAMPTZ` | Yes | — | `NULL` | Thời điểm hoàn tất publish lên RabbitMQ |

### 3.3. Chiến lược Chỉ mục Tối ưu (Indexing Strategy) {#database-indexes}
Để đảm bảo thông lượng làm bài thi đồng thời cao, ngăn ngừa race conditions và phục vụ báo cáo tức thì:

* **Chỉ mục Phục vụ Quản lý Khảo thí (Instructor Side):**
  * `idx_questions_bank_id`: B-Tree Index trên `questions(bank_id)` phục vụ Giảng viên lọc câu hỏi theo ngân hàng.
  * `idx_answers_question_id`: B-Tree Index trên `answers(question_id)` phục vụ load phương án trả lời.
  * `idx_quizzes_course_chapter`: Composite Index trên `quizzes(course_id, chapter_id)` phục vụ hiển thị đề cương bài thi.
  * `idx_quizzes_chapter_id`: B-Tree Index trên `quizzes(chapter_id)` phục vụ Course Service trích xuất nhanh toàn bộ bài Quiz trong một chương mục theo endpoint `/internal/quizzes/by-chapter/{chapterId}`.
  * `idx_quiz_questions_quiz`: B-Tree Index trên `quiz_questions(quiz_id)` phục vụ trích xuất danh sách câu hỏi khi sinh đề thi.
  * `idx_quiz_questions_question_id`: B-Tree Index trên `quiz_questions(question_id)` phục vụ kiểm tra toàn vẹn trước khi xóa câu hỏi (`UC-INS-05`).

* **Chỉ mục Phục vụ Thi Trực tuyến & Concurrency Control (Student Side):**
  * `uq_quiz_attempts_active_student`: Partial Unique Index `CREATE UNIQUE INDEX uq_quiz_attempts_active_student ON quiz_attempts(student_id, quiz_id) WHERE status = 'IN_PROGRESS';` ép duy nhất 01 phiên thi hoạt động tại một thời điểm, triệt tiêu gian lận mở nhiều tab (`UC-STU-07`).
  * `idx_quiz_attempts_student_best`: Composite Index `CREATE INDEX idx_quiz_attempts_student_best ON quiz_attempts(student_id, quiz_id, score_percent DESC);` phục vụ tra cứu điểm số cao nhất (**Best Score** theo `BR-QUIZ-03`) và lịch sử làm bài tức thì.
  * `idx_quiz_attempts_timeout_sweeper`: Partial Index `CREATE INDEX idx_quiz_attempts_timeout_sweeper ON quiz_attempts(expires_at) WHERE status = 'IN_PROGRESS';` hỗ trợ Background Worker quét phát hiện nhanh chóng các phiên thi quá hạn để tự động thu bài (`BR-QUIZ-01`).
  * `idx_student_answers_attempt`: B-Tree Index trên `student_answers(attempt_id)` phục vụ tổng hợp chấm điểm khi nộp bài.

* **Chỉ mục Phục vụ Báo cáo & Hạ tầng Outbox:**
  * `idx_student_answers_analytics`: Composite Index trên `student_answers(question_id, is_correct)` phục vụ câu truy vấn thống kê tỷ lệ đúng/sai từng câu hỏi cho Giảng viên (`UC-INS-10`).
  * `idx_outbox_events_status_created`: Partial Index `CREATE INDEX idx_outbox_events_pending ON outbox_events(created_at) WHERE status = 'PENDING';` hỗ trợ Outbox Poller phát hành sự kiện với chi phí I/O tối thiểu.

---

## 4. Quy tắc Nghiệp vụ & Bất biến Miền (Business Invariants) {#section-4-invariants}

### 4.1. Danh mục Quy tắc Nghiệp vụ Trọng yếu {#business-rules}

* **`BR-QUIZ-01` (Cơ chế thu bài tự động & Quản lý thời gian — Auto-Submit & Server-Side Timeout Sweeper):**
  * **Đồng bộ Thời gian Tầng Server (Server-Authoritative Timer):** Thời điểm bắt đầu (`started_at`) và thời điểm hết hạn (`expires_at = started_at + duration_minutes`) được ấn định tuyệt đối bởi đồng hồ máy chủ (UTC). Giao diện Client chỉ đóng vai trò hiển thị bộ đếm ngược trực quan.
  * **Thu bài Chủ động từ Phía Client (Client-Side Auto-Submit):** Khi đồng hồ đếm ngược trên giao diện về $00:00$, ứng dụng Client lập tức vô hiệu hóa toàn bộ tương tác chọn đáp án, hiển thị thông báo "Hết giờ làm bài" và tự động gửi mảng câu trả lời hiện tại lên endpoint `POST /api/v1/quizzes/attempts/{attemptId}/auto-submit`.
  * **Dung sai Độ trễ Mạng (Network Latency Grace Period):** Hệ thống cho phép khoảng dung sai trễ mạng là **$15$ giây** (`GRACE_PERIOD_SECONDS = 15`). Lời gọi nộp bài được chấp nhận xử lý trạng thái nộp bài thành công (`COMPLETED`) khi và chỉ khi:
    $$\text{NOW}() \le \text{expires\_at} + 15\text{s}$$
  * **Bộ Quét Thu bài Tự động Tầng Server (Server-Side Timeout Sweeper):** Nhằm giải quyết triệt để trường hợp Client bị ngắt kết nối Internet, đóng trình duyệt hoặc cố tình can thiệp mã nguồn để không gửi request nộp bài:
    * Một Background Scheduled Job (`@Scheduled(fixedDelay = 10000)`) quét định kỳ mỗi $10$ giây một lần trên CSDL để tìm các phiên thi thỏa mãn:
      $$\text{status} = \text{'IN\_PROGRESS'} \quad \land \quad \text{expires\_at} < (\text{NOW}() - 15\text{s})$$
    * Hệ thống kích hoạt quy trình chấm bài cưỡng bức: chuyển trạng thái phiên thi sang **`TIMED_OUT`**, ghi nhận thời điểm hoàn thành `completed_at = expires_at`, chấm điểm các câu đã làm, tính điểm $0$ cho các câu chưa trả lời, ghi bản ghi vào `outbox_events` để phát hành sự kiện `QUIZ_SUBMITTED` sang RabbitMQ.

* **`BR-QUIZ-02` (Tiêu chuẩn điểm đạt & Thuật toán chấm điểm — Passing Threshold & Scoring Mechanics):**
  * **Xác định Trạng thái Đạt (Passing Status):** Bài kiểm tra chỉ được ghi nhận kết quả Đạt (`passed = true`) khi và chỉ khi tỷ lệ phần trăm điểm số đạt được so với tổng điểm tối đa của đề thi đạt từ ngưỡng cấu hình chuẩn trở lên:
    $$\text{score\_percent} = \left(\frac{\text{total\_score}}{\text{max\_score}}\right) \times 100 \ge \text{passing\_score\_percent} \quad (\text{Mặc định } \ge 70.00\%)$$
  * Kết quả `passed = true` là điều kiện tiên quyết (Prerequisite) để Enrollment Service ghi nhận hoàn thành bài quiz trong đề cương khóa học theo quy tắc `BR-PROGRESS-02`.
  * **Thuật toán Chấm điểm Câu hỏi Một Lựa chọn (`SINGLE_CHOICE` & `TRUE_FALSE`):**
    * Học viên chỉ được chọn duy nhất $01$ phương án trả lời.
    * Điểm số: Nếu phương án được chọn có `is_correct == true` $\rightarrow \text{score\_earned} = \text{points}$; ngược lại hoặc bỏ trống $\rightarrow \text{score\_earned} = 0.00$.
  * **Thuật toán Chấm điểm Nhiều Lựa chọn (`MULTIPLE_CHOICE` — Chuẩn hóa All-or-Nothing):**
    * Nhằm triệt tiêu hành vi gian lận và xác suất đoán mò (chọn tất cả các ô để vét điểm), hệ thống áp dụng nguyên tắc **All-or-Nothing (Đúng toàn bộ hoặc Không có điểm)**:
      $$\text{selected\_answer\_ids} \equiv \text{correct\_answer\_ids} \iff \text{score\_earned} = \text{points}$$
    * Học viên phải chọn **đúng và đủ 100% tất cả các đáp án đúng**, đồng thời **không được chọn bất kỳ đáp án sai nào**. Nếu chọn thiếu dù chỉ 01 đáp án đúng hoặc chọn thừa bất kỳ đáp án sai nào $\rightarrow \text{score\_earned} = 0.00$ (Hệ thống không áp dụng tính điểm thành phần Partial Credit trong phiên bản MVP).

* **`BR-QUIZ-03` (Chính sách làm lại bài & Điểm số cao nhất — Max Retakes & Best Score Policy):**
  * **Giới hạn Lượt làm bài (`max_retakes`):** Mỗi bài quiz có thông số cấu hình số lượt thi tối đa (`max_retakes \ge 1`). Trường hợp đặc biệt khi `max_retakes = 0`, học viên được phép làm lại bài không giới hạn số lần.
  * **Chính sách Cải thiện Điểm số (Score Improvement Right):** Kể cả khi học viên đã đạt trạng thái Đạt (`passed = true`), học viên **vẫn được toàn quyền sử dụng các lượt làm bài còn lại** (miễn là $\text{attempt\_count} < \text{max\_retakes}$) để cải thiện điểm số cá nhân.
  * **Bảo lưu Điểm số Cao nhất (Best Score Retention):** Hệ thống lưu trữ lịch sử độc lập của toàn bộ các lần làm bài. Điểm số chính thức đại diện cho học viên để đồng bộ sang Enrollment Service là **Điểm số cao nhất (Best Score)** qua mọi lần nộp bài hợp lệ (`COMPLETED` hoặc `TIMED_OUT`):
    $$\text{best\_score} = \max(\text{score\_attempt}_1, \text{score\_attempt}_2, \dots, \text{score\_attempt}_n)$$
  * Nếu điểm số ở lần thi sau thấp hơn lần thi trước, hệ thống luôn bảo lưu giá trị `best_score` cao nhất đã đạt được trước đó; trạng thái `passed = true` một khi đã đạt sẽ không bao giờ bị hạ xuống thành Chưa đạt.
  * Khi xuất bản sự kiện `QUIZ_SUBMITTED`, Message Payload luôn kèm cờ `isBestScoreUpdated: boolean` và giá trị `bestScore` chuẩn xác để Enrollment Service cập nhật bảng điểm mà không cần tính toán lại.

* **`BR-QUIZ-04` (Xáo trộn đề thi chống gian lận & Bảo lưu bản chụp — Anti-Cheat Shuffling & Attempt Snapshot):**
  * Mỗi khi học viên bắt đầu phiên thi (`POST /api/v1/quizzes/{id}/start`), hệ thống áp dụng thuật toán ngẫu nhiên hóa **Fisher-Yates Shuffle**:
    1. Xáo trộn thứ tự xuất hiện của danh sách các câu hỏi trong bài thi.
    2. Xáo trộn thứ tự xuất hiện của các phương án trả lời trong từng câu hỏi.
  * **Bảo lưu Bản chụp Phiên thi (Attempt Snapshot Persistence):** Thứ tự câu hỏi và phương án đã xáo trộn được lưu trữ cố định ngay vào cột `quiz_attempts.shuffled_question_ids (JSONB)` và các bản ghi `attempt_answers.display_order`.
  * Khi học viên tải lại trang trình duyệt (F5) hoặc đổi thiết bị trong thời gian làm bài, hệ thống truy xuất lại đúng bản chụp này $\rightarrow$ **Tuyệt đối không xáo trộn lại giữa chừng**, đảm bảo đề thi của phiên làm việc đó là duy nhất và ổn định.

* **`BR-QUIZ-05` (Tính Đóng băng & Bất biến của Đề thi — Quiz Immutability & Freeze Invariant):**
  * Nhằm bảo vệ tính toàn vẹn dữ liệu lịch sử khảo thí và đảm bảo công bằng cho học viên:
    * Khi một bài Quiz đang ở trạng thái `DRAFT` và chưa có bất kỳ lượt thi nào (`attempt_count == 0`), Giảng viên được toàn quyền thêm, sửa, xóa câu hỏi, thay đổi thứ tự và điểm số.
    * Khi bài Quiz đã chuyển sang trạng thái Xuất bản (**`PUBLISHED`**) HOẶC đã có ít nhất **01 lượt thi phát sinh** trong CSDL (`EXISTS (SELECT 1 FROM quiz_attempts WHERE quiz_id = ...)`):
      * **ĐÓNG BĂNG TOÀN BỘ CẤU HÌNH ĐỀ THI (FROZEN / READ-ONLY):** Nghiêm cấm mọi thao tác thêm/bớt câu hỏi trong đề (`quiz_questions`), nghiêm cấm chỉnh sửa điểm số câu hỏi (`points`), và nghiêm cấm sửa đổi đáp án đúng/sai của câu hỏi gốc (`is_correct`).
      * Mọi yêu cầu cập nhật đề thi đã đóng băng sẽ bị từ chối với mã lỗi HTTP `422 Unprocessable Entity` (`QUIZ_ALREADY_ATTEMPTED` / `QUIZ_FROZEN`).
    * Nếu Giảng viên muốn điều chỉnh đề thi, Giảng viên phải tạo một phiên bản bài thi mới hoặc chỉnh sửa câu hỏi trên bản nháp (Shadow Draft theo quy trình cập nhật khóa học `UC-ADM-02`).

* **`BR-QUIZ-06` (Thẩm định Hợp lệ Cấu hình Câu hỏi & Đề thi — Validation & Integrity Invariants):**
  * **Ràng buộc Tính hợp lệ của Câu hỏi (Question Invariants):**
    * Dạng `SINGLE_CHOICE`: Bắt buộc có tối thiểu $2$ phương án trả lời, trong đó **chính xác duy nhất $01$ phương án** có `is_correct = true` ($\sum \text{is\_correct} == 1$).
    * Dạng `TRUE_FALSE`: Bắt buộc có chính xác $2$ phương án trả lời ("Đúng" và "Sai"), trong đó **chính xác duy nhất $01$ phương án** có `is_correct = true`.
    * Dạng `MULTIPLE_CHOICE`: Bắt buộc có tối thiểu $2$ phương án trả lời, trong đó **phải có ít nhất $01$ phương án đúng** ($\sum \text{is\_correct} \ge 1$) và không được phép toàn bộ là đáp án đúng (phải có ít nhất $01$ phương án sai để tránh câu hỏi vô nghĩa).
    * Điểm số của từng câu hỏi: Bắt buộc $\text{points} > 0.00$ (Mặc định: $1.00$).
  * **Ràng buộc Tính hợp lệ của Đề thi (Quiz Invariants):**
    * Một bài kiểm tra Quiz chỉ đủ điều kiện Xuất bản (`PUBLISH`) khi: Có tối thiểu **$01$ câu hỏi** được gán vào đề, tổng điểm tối đa $\text{max\_score} = \sum \text{points} > 0.00$, thời lượng làm bài $\text{duration\_minutes} \ge 1$, và ngưỡng điểm đạt $\text{passing\_score\_percent} \in [1.00, 100.00]$.

* **`BR-QUIZ-07` (Nguyên tắc Bảo mật Chống Lộ Đề thi Tầng DTO — Zero Data Leakage Invariant):**
  * Đây là bất biến bảo mật tối thượng của Assessment Service:
    * Khi học viên bắt đầu làm bài (`POST /start`) hoặc truy vấn đề thi của phiên đang làm (`GET /attempts/{id}` với `status = 'IN_PROGRESS'`), Response DTO trả về cho Client **TUYỆT ĐỐI KHÔNG ĐƯỢC CHỨA** các trường `is_correct`, `explanation`, hay bất kỳ dấu hiệu nhận biết đáp án đúng nào.
    * Danh sách phương án trả lời gửi xuống Client chỉ bao gồm: `id`, `answer_text`, và thứ tự hiển thị đã xáo trộn `display_order`.
    * Toàn bộ đáp án đúng (`is_correct`) và lời giải thích chi tiết (`explanation`) **chỉ được phép giải mã và xuất hiện trong Response DTO** sau khi phiên làm bài đã chính thức kết thúc (`status` chuyển thành `COMPLETED` hoặc `TIMED_OUT`).

---

### 4.2. Cơ chế Hoạt động của Động cơ Thi Trắc nghiệm (Quiz Engine Mechanics) {#quiz-engine-mechanics}

Động cơ Khảo thí vận hành theo quy trình máy trạng thái (State Machine) khép kín, chuẩn hóa qua 5 giai đoạn:

```mermaid
stateDiagram-v2
    [*] --> IN_PROGRESS: POST /quizzes/{id}/start (Xáo trộn Fisher-Yates, Khóa Active Mutex)
    IN_PROGRESS --> IN_PROGRESS: Client lưu LocalStorage & gửi nhịp tim / cập nhật đáp án
    IN_PROGRESS --> COMPLETED: POST /submit hoặc /auto-submit (NOW <= expires_at + 15s)
    IN_PROGRESS --> TIMED_OUT: Server Sweeper quét phát hiện (NOW > expires_at + 15s)
    COMPLETED --> [*]: Chấm điểm tức thì, Ghi Outbox QUIZ_SUBMITTED, Mở khóa đề thi
    TIMED_OUT --> [*]: Chấm điểm câu đã làm, Ghi Outbox QUIZ_SUBMITTED, Mở khóa đề thi
```

1. **Khởi tạo & Đóng băng Bản chụp (Snapshotting Phase):**
   * Xác thực điều kiện tiên quyết: Gọi OpenFeign sang Enrollment Service kiểm tra quyền học viên, kiểm tra số lượt làm bài còn lại ($\text{attempt\_count} < \text{max\_retakes}$), kiểm tra bài quiz đang ở trạng thái `PUBLISHED`.
   * Áp dụng thuật toán Fisher-Yates xáo trộn câu hỏi và đáp án, lưu cố định bản chụp vào CSDL. Khởi tạo phiên thi với `status = 'IN_PROGRESS'`, ghi nhận `started_at = NOW()` và `expires_at = NOW() + duration_minutes`.
2. **Làm bài & Phòng hộ Mất kết nối (Execution & Resilience Phase):**
   * Trình duyệt Client duy trì trạng thái các câu đã chọn trên bộ nhớ cục bộ (LocalStorage/IndexedDB).
   * Học viên có thể chọn thay đổi phương án trả lời nhiều lần trước khi nộp.
3. **Đóng gói & Chấm điểm Tự động (Grading Phase):**
   * Ngay khi nhận yêu cầu nộp bài hợp lệ, hệ thống đối soát tập hợp câu trả lời của học viên với bảng `question_options` trong CSDL theo cơ chế All-or-Nothing (`BR-QUIZ-02`).
   * Tính toán `total_score`, `score_percent`, và xác định `passed = (score_percent >= passing_score_percent)`.
   * Cập nhật điểm số cao nhất `best_score` của học viên đối với bài quiz (`BR-QUIZ-03`).
4. **Phát hành Sự kiện qua Transactional Outbox (Event Emission Phase):**
   * Trong cùng một Local Database Transaction, chuyển `status = 'COMPLETED'` (hoặc `'TIMED_OUT'`), chèn bản ghi kết quả chấm điểm vào `attempt_answers`, và chèn một bản ghi sự kiện `QUIZ_SUBMITTED` vào bảng `outbox_events` (chuẩn Message Envelope 7 trường theo [ADR-001](../adr/ADR-001.md)).
   * Trả kết quả kèm đáp án đúng và lời giải thích chi tiết cho học viên (`BR-QUIZ-07`).

---

### 4.3. Xử lý Tình huống Biên (Edge Cases) {#edge-cases}

* **Biên 1: Gián đoạn mạng và Dung sai nộp bài (Network Dropout & Grace Period Threshold):**
  * *Tình huống:* Đồng hồ đếm ngược hết giờ khi học viên đang gặp sự cố gián đoạn kết nối mạng nhẹ; request nộp bài đến máy chủ trễ vài giây sau thời điểm `expires_at`.
  * *Xử lý:* Endpoint `POST /submit` và `POST /auto-submit` so sánh mốc thời gian máy chủ:
    * Nếu $\text{NOW}() \le \text{expires\_at} + 15\text{s}$: Hệ thống chấp nhận chấm điểm bình thường, cập nhật trạng thái `COMPLETED`.
    * Nếu $\text{NOW}() > \text{expires\_at} + 15\text{s}$: Yêu cầu nộp bài chủ động bị từ chối; hệ thống chuyển quyền xử lý cho cơ chế Server Sweeper ghi nhận trạng thái `TIMED_OUT` và trả về kết quả đã chấm tự động theo các câu đã lưu vết.
* **Biên 2: Thao tác nộp bài liên tiếp / Trùng lặp (Double-Click Submission & Idempotency):**
  * *Tình huống:* Học viên lo lắng nhấn nút "Nộp bài" nhiều lần liên tiếp, hoặc Client retry gửi lặp request `POST /submit` do timeout mạng giả lập.
  * *Xử lý:* Hệ thống bảo vệ bằng khóa mức bản ghi (Optimistic Locking `@Version` hoặc Trạng thái State Machine):
    * Lời gọi đầu tiên chuyển trạng thái `IN_PROGRESS` $\rightarrow$ `COMPLETED`, thực hiện chấm điểm và commit DB.
    * Lời gọi thứ hai nhận thấy bản ghi `quiz_attempts` đã ở trạng thái `COMPLETED` $\rightarrow$ **Xử lý Idempotent tuyệt đối**: Ngay lập tức trả về HTTP `200 OK` kèm kết quả đã chấm trước đó; tuyệt đối không chấm lại lần hai, không tăng số lượt làm bài và không phát sinh sự kiện Outbox trùng lặp.
* **Biên 3: Gửi ID phương án rác / Trái phép (Invalid or Tampered Answer Options):**
  * *Tình huống:* Học viên am hiểu kỹ thuật can thiệp payload HTTP gửi lên các mã `selected_answer_ids` không tồn tại, hoặc thuộc về câu hỏi khác trong CSDL.
  * *Xử lý:* Tầng Domain Service thực hiện xác thực chéo (Cross-validation): Toàn bộ `selected_answer_ids` gửi lên bắt buộc phải tồn tại trong CSDL và có trường quan hệ logic thuộc đúng `question_id` của câu hỏi tương ứng trong đề thi. Nếu phát hiện bất kỳ ID ngoại lai nào $\rightarrow$ Lập tức từ chối toàn bộ request với HTTP `422 Unprocessable Entity` kèm mã lỗi RFC 7807 `INVALID_ANSWER_SELECTION`.
* **Biên 4: Khôi phục phiên thi đang chạy & Chống gian lận mở nhiều tab (Session Recovery & Anti-Multi-Tab Cheating):**
  * *Tình huống:* Học viên đang làm bài nhưng cố tình mở thêm tab trình duyệt khác để mở lại đề thi, hoặc vô tình tắt tab và bấm vào làm lại bài quiz.
  * *Xử lý:* Hệ thống được bảo vệ bởi Partial Unique Index `uq_quiz_attempts_active_student` trên CSDL (`WHERE status = 'IN_PROGRESS'`):
    * Khi học viên gửi request `POST /api/v1/quizzes/{id}/start`, hệ thống kiểm tra nếu đã tồn tại bản ghi `IN_PROGRESS` chưa hết giờ:
    * Hệ thống **không tạo attempt mới**, không tạo thêm lượt thi, mà trả về chính attempt đang chạy kèm dữ liệu đề thi đã xáo trộn và thời gian còn lại tính theo máy chủ:
      $$\text{remaining\_seconds} = \max(0, \text{expires\_at} - \text{NOW}())$$
    * Cơ chế này vừa hỗ trợ khôi phục phiên làm bài liền mạch (Session Recovery) cho học viên gặp sự cố, vừa triệt tiêu hoàn toàn nguy cơ gian lận mở song song nhiều tab để làm thử đề.
* **Biên 5: Thiết bị mất mạng hoàn toàn hoặc học viên tắt máy khi hết giờ (Client Offline during Timeout Sweeper):**
  * *Tình huống:* Học viên tắt máy tính, tắt trình duyệt hoặc mất kết nối Internet hoàn toàn trong lúc đang thi cho đến khi quá giờ làm bài; Client hoàn toàn không thể gửi request `/auto-submit`.
  * *Xử lý:* Background Sweeper tại Server tự động phát hiện bản ghi quá hạn (`expires_at < NOW() - 15s`), cưỡng chế chuyển trạng thái `TIMED_OUT`, chấm điểm các câu trả lời đã lưu vết tạm thời (nếu có) hoặc tính điểm 0 cho toàn bộ câu hỏi, tính `best_score` và phát hành sự kiện Outbox `QUIZ_SUBMITTED`. Khi học viên đăng nhập lại vào hệ thống ở thời điểm sau đó, học viên sẽ nhìn thấy kết quả thi `TIMED_OUT` và điểm số đã được chốt hoàn tất.

---

## 5. Hợp đồng RESTful API Chính (API Contracts) {#section-5-api}

### 5.1. Danh mục Public REST APIs (`/api/v1/**`) {#api-public-list}
Các API công khai phục vụ Web/Mobile Client đi qua API Gateway, bắt buộc có tiền tố `/api/v1/...` theo [ADR-005](../adr/ADR-005.md) và đã được Gateway thẩm định danh tính qua HTTP Headers:

| Method | Đường dẫn URI | Phân quyền (RBAC) | Tóm tắt Chức năng | Use Cases |
| :--- | :--- | :--- | :--- | :---: |
| `POST` | `/api/v1/instructor/question-banks` | `ROLE_INSTRUCTOR` | Khởi tạo ngân hàng câu hỏi mới của giảng viên | `UC-INS-05` |
| `GET` | `/api/v1/instructor/question-banks` | `ROLE_INSTRUCTOR` | Lấy danh sách ngân hàng câu hỏi (có phân trang & tìm kiếm) | `UC-INS-05` |
| `GET` | `/api/v1/instructor/question-banks/{bankId}` | `ROLE_INSTRUCTOR` | Lấy chi tiết ngân hàng và danh mục câu hỏi thuộc ngân hàng | `UC-INS-05` |
| `POST` | `/api/v1/instructor/questions` | `ROLE_INSTRUCTOR` | Thêm câu hỏi và danh sách phương án lựa chọn vào ngân hàng | `UC-INS-05` |
| `PUT` | `/api/v1/instructor/questions/{id}` | `ROLE_INSTRUCTOR` | Cập nhật nội dung câu hỏi, phương án và giải thích đáp án | `UC-INS-05` |
| `DELETE`| `/api/v1/instructor/questions/{id}` | `ROLE_INSTRUCTOR` | Xóa mềm câu hỏi khỏi ngân hàng (`is_deleted = true`) | `UC-INS-05` |
| `POST` | `/api/v1/instructor/quizzes` | `ROLE_INSTRUCTOR` | Tạo mới cấu hình bài kiểm tra Quiz gắn vào đề cương | `UC-INS-06` |
| `GET` | `/api/v1/instructor/quizzes/{id}` | `ROLE_INSTRUCTOR` | Xem chi tiết cấu hình và danh sách câu hỏi gán trong bài quiz | `UC-INS-06` |
| `PUT` | `/api/v1/instructor/quizzes/{id}` | `ROLE_INSTRUCTOR` | Cập nhật thông số bài quiz (khi chưa đóng băng theo `BR-QUIZ-05`) | `UC-INS-06` |
| `POST` | `/api/v1/instructor/quizzes/{id}/publish` | `ROLE_INSTRUCTOR` | Xuất bản bài quiz để mở quyền làm bài cho học viên | `UC-INS-06` |
| `GET` | `/api/v1/instructor/quizzes/{id}/analytics` | `ROLE_INSTRUCTOR` | Xem báo cáo phổ điểm, tỷ lệ đạt và phân tích câu hỏi khó | `UC-INS-10` |
| `GET` | `/api/v1/quizzes/{id}/overview` | `ROLE_STUDENT` | Xem thông tin giới thiệu bài thi, điều kiện đạt và lượt thi còn lại | `UC-STU-07` |
| `POST` | `/api/v1/quizzes/{id}/start` | `ROLE_STUDENT` | Bắt đầu phiên thi, xáo trộn đề Fisher-Yates, khóa bộ đếm server | `UC-STU-07` |
| `POST` | `/api/v1/quizzes/attempts/{attemptId}/submit` | `ROLE_STUDENT` | Học viên chủ động nộp bài thi (chấm điểm tức thì, Outbox) | `UC-STU-08` |
| `POST` | `/api/v1/quizzes/attempts/{attemptId}/auto-submit`| `ROLE_STUDENT` | Tự động thu bài khi đồng hồ hết giờ (`BR-QUIZ-01`) | `UC-STU-08` |
| `GET` | `/api/v1/quizzes/{id}/attempts` | `ROLE_STUDENT` | Lấy danh sách lịch sử các lần thi của học viên đối với bài quiz | `UC-STU-08` |
| `GET` | `/api/v1/quizzes/attempts/{attemptId}` | `ROLE_STUDENT` | Xem chi tiết kết quả, điểm số và giải thích đáp án sau khi nộp | `UC-STU-08` |

---

### 5.2. Danh mục Internal OpenFeign APIs (`/internal/**`) {#api-internal-list}
Các API nội bộ phục vụ giao tiếp trực tiếp giữa các microservices qua mạng Docker cô lập `lms-app-net`, tuyệt đối không có tiền tố version và bị API Gateway chặn triệt để từ Internet:

| Method | Đường dẫn URI | Caller Service | Mục đích Gọi | Cấu hình Fallback / Timeout ([ADR-003](../adr/ADR-003.md)) |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/internal/quizzes/{id}/summary` | `course-service` | Lấy thông tin tóm tắt bài quiz (tiêu đề, thời lượng, số câu hỏi, điểm tối đa) để dựng đề cương phân cấp | Timeout: 2s, Retry: 2 lần (exponential backoff 500ms). Fallback: Ném `ResourceNotFoundException` nếu không tìm thấy |
| `GET` | `/internal/quizzes/by-chapter/{chapterId}` | `course-service` | Lấy danh sách tóm tắt tất cả các bài quiz thuộc một chương mục để Course Service dựng cấu trúc đề cương phân cấp (`FR-COURSE-14`) | Timeout: 2s, Retry: 2 lần (exponential backoff 500ms). Fallback: Trả về danh sách rỗng `[]` |
| `GET` | `/internal/quizzes/metrics/course/{courseId}` | `course-service` (BFF) | Lấy số liệu khảo thí tổng hợp (tổng lượt thi, tỷ lệ đạt, phổ điểm, câu hỏi khó) phục vụ Dashboard Giảng viên (`UC-INS-10`) | Timeout: 3s, Circuit Breaker kích hoạt khi tỷ lệ lỗi $\ge 50\%$. Fallback: Trả về dữ liệu mặc định 0 |

---

### 5.3. Đặc tả Chi tiết Từng Endpoint Cốt lõi {#api-endpoint-details}

* **Quy chuẩn Tham số Truy vấn Phân trang & Sắp xếp (Standard Pagination & Sorting Query Parameters):**
  * `page`: Số thứ tự trang (Zero-indexed, bắt đầu từ `0`, mặc định: `0`).
  * `size`: Số bản ghi trên mỗi trang (mặc định: `20`, tối đa: `100`).
  * `sort`: Tiêu chí sắp xếp cú pháp `<field>,<direction>` (`asc` hoặc `desc`, ví dụ: `?sort=createdAt,desc` hoặc `?sort=points,asc`).
* **Quy chuẩn Định dạng Thời gian (Timestamp Standard):** Toàn bộ trường ngày giờ (`created_at`, `started_at`, `expires_at`, `submitted_at`, v.v.) trong Request/Response DTO và Message Payload bắt buộc tuân thủ chuẩn **ISO 8601 UTC** (`yyyy-MM-dd'T'HH:mm:ss'Z'`).
* **Quy chuẩn Phản hồi Lỗi (Error Standardization per ADR-009 & RFC 7807 / RFC 9457):** Mọi phản hồi lỗi $4xx$ và $5xx$ bắt buộc mang header `Content-Type: application/problem+json` và cấu trúc chuẩn RFC 7807 / RFC 9457 với các trường mở rộng `code`, `timestamp`, `invalidParams` (nếu có lỗi validation), loại bỏ hoàn toàn dấu vết Stack Trace nội bộ.

#### 5.3.1. Endpoint: `GET /api/v1/quizzes/{id}/overview` (Xem Thông tin Giới thiệu Bài thi — UC-STU-07)
* **Mô tả:** Học viên mở trang bài kiểm tra Quiz từ đề cương khóa học để chuẩn bị làm bài. Hệ thống trả về cấu hình bài thi, số câu hỏi, thời lượng, ngưỡng điểm đạt, số lượt làm lại cho phép, số lượt đã sử dụng, điểm số cao nhất hiện tại và cờ `canStart` xác định học viên có đủ điều kiện bấm bắt đầu hay không.
* **Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-User-Id: <student_uuid>`
  * `X-User-Roles: ROLE_STUDENT`
* **Response Thành công (HTTP 200 OK):**
```json
{
  "success": true,
  "data": {
    "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
    "title": "Quiz Chương 1: Kiến trúc Microservices & Phân vùng Dịch vụ",
    "description": "Bài kiểm tra đánh giá mức độ nắm vững các nguyên tắc phân vùng dữ liệu và giao tiếp hướng sự kiện.",
    "durationMinutes": 15,
    "passingScorePercent": 70.00,
    "totalQuestions": 10,
    "maxScore": 10.00,
    "maxRetakes": 3,
    "attemptsUsed": 1,
    "remainingRetakes": 2,
    "bestScore": 60.00,
    "hasPassed": false,
    "canStart": true,
    "activeAttemptId": null
  }
}
```
* **Response Lỗi (HTTP 404 Not Found — Chuẩn hóa RFC 7807, RFC 9457 & ADR-009):**
```json
{
  "type": "https://api.lms.com/errors/quiz-not-found",
  "title": "Quiz Not Found",
  "status": 404,
  "detail": "Không tìm thấy bài kiểm tra với mã định danh ID: 9fa85f64-5717-4562-b3fc-2c963f66afa6.",
  "instance": "/api/v1/quizzes/9fa85f64-5717-4562-b3fc-2c963f66afa6/overview",
  "code": "QUIZ_NOT_FOUND",
  "timestamp": "2026-09-15T10:00:00Z"
}
```

---

#### 5.3.2. Endpoint: `POST /api/v1/quizzes/{id}/start` (Bắt đầu Phiên Làm bài — UC-STU-07)
* **Mô tả:** Học viên bấm nút "Bắt đầu làm bài". Hệ thống kiểm tra điều kiện tiên quyết (gọi OpenFeign sang Enrollment Service xác thực ghi danh và khóa tuần tự), kiểm tra số lượt làm lại, khởi tạo phiên thi `quiz_attempts`, áp dụng thuật toán Fisher-Yates xáo trộn câu hỏi và đáp án (`BR-QUIZ-04`).
* **Cơ chế Khôi phục Phiên thi Đang chạy (Idempotent Session Recovery):** Nếu học viên đã có phiên thi đang ở trạng thái `IN_PROGRESS` và chưa hết giờ $\rightarrow$ Hệ thống không tạo attempt mới mà trả về chính attempt đó kèm trường `remainingSeconds` tính theo đồng hồ máy chủ.
* **Nguyên tắc Bảo mật Tối đa (BR-QUIZ-07):** Payload trả về **TUYỆT ĐỐI KHÔNG CHỨA** các trường `is_correct` và `explanation`.
* **Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-User-Id: <student_uuid>`
  * `X-User-Roles: ROLE_STUDENT`
* **Request Body:** Không có (`None` / Empty Body).
* **Response Thành công (HTTP 200 OK):**
```json
{
  "success": true,
  "data": {
    "attemptId": "4c3b2a1d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
    "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
    "attemptNumber": 2,
    "durationMinutes": 15,
    "startedAt": "2026-09-15T10:00:00Z",
    "expiresAt": "2026-09-15T10:15:00Z",
    "remainingSeconds": 900,
    "totalQuestions": 2,
    "questions": [
      {
        "questionId": "111e4567-e89b-12d3-a456-426614174001",
        "questionText": "Nguyên tắc Transactional Outbox Pattern giải quyết vấn đề gì?",
        "questionType": "SINGLE_CHOICE",
        "points": 1.00,
        "displayOrder": 1,
        "answers": [
          {
            "answerId": "aaa11111-e89b-12d3-a456-426614174001",
            "answerText": "Đồng bộ giao dịch giữa ghi CSDL và xuất bản sự kiện Message Broker",
            "displayOrder": 1
          },
          {
            "answerId": "bbb22222-e89b-12d3-a456-426614174002",
            "answerText": "Tăng tốc độ truy vấn cơ sở dữ liệu quan hệ",
            "displayOrder": 2
          }
        ]
      },
      {
        "questionId": "222e4567-e89b-12d3-a456-426614174002",
        "questionText": "Những phương án nào sau đây là giải pháp chống mất gói tin trong kiến trúc Event-Driven?",
        "questionType": "MULTIPLE_CHOICE",
        "points": 2.00,
        "displayOrder": 2,
        "answers": [
          {
            "answerId": "ccc33333-e89b-12d3-a456-426614174003",
            "answerText": "Transactional Outbox Pattern kết hợp Debezium/Poller",
            "displayOrder": 1
          },
          {
            "answerId": "ddd44444-e89b-12d3-a456-426614174004",
            "answerText": "Cấu hình RabbitMQ Publisher Confirms và Quorum Queues",
            "displayOrder": 2
          },
          {
            "answerId": "eee55555-e89b-12d3-a456-426614174005",
            "answerText": "Sử dụng giao thức UDP thay cho AMQP",
            "displayOrder": 3
          }
        ]
      }
    ]
  }
}
```
* **Response Lỗi Tiêu chuẩn (HTTP 403 Forbidden — Chuẩn hóa RFC 7807, RFC 9457 & ADR-009):**
```json
{
  "type": "https://api.lms.com/errors/forbidden",
  "title": "Access Denied",
  "status": 403,
  "detail": "Học viên chưa ghi danh khóa học hoặc bài kiểm tra đang bị khóa theo tiến trình học tuần tự.",
  "instance": "/api/v1/quizzes/9fa85f64-5717-4562-b3fc-2c963f66afa6/start",
  "code": "NOT_ENROLLED",
  "timestamp": "2026-09-15T10:00:00Z"
}
```
* **Response Lỗi Hết Lượt Thi (HTTP 422 Unprocessable Entity — Chuẩn hóa RFC 7807, RFC 9457 & ADR-009):**
```json
{
  "type": "https://api.lms.com/errors/max-retakes-reached",
  "title": "Max Retakes Reached",
  "status": 422,
  "detail": "Bạn đã sử dụng hết 3/3 lượt thi cho phép của bài kiểm tra này.",
  "instance": "/api/v1/quizzes/9fa85f64-5717-4562-b3fc-2c963f66afa6/start",
  "code": "MAX_RETAKES_REACHED",
  "timestamp": "2026-09-15T10:00:00Z"
}
```

---

#### 5.3.3. Endpoint: `POST /api/v1/quizzes/attempts/{attemptId}/submit` (Nộp bài thi Chủ động — UC-STU-08)
* **Mô tả:** Học viên chủ động xác nhận nộp bài. Hệ thống kiểm tra dung sai trễ mạng Grace Period 15s (`NOW() <= expires_at + 15s`), so khớp đáp án theo thuật toán All-or-Nothing (`BR-QUIZ-02`), xác định kết quả Đạt/Chưa đạt, cập nhật Best Score (`BR-QUIZ-03`), chuyển trạng thái attempt sang **`GRADED`**, ghi bản ghi Outbox phát hành sự kiện `QUIZ_SUBMITTED`, và mở khóa toàn bộ đáp án đúng kèm giải thích.
* **Xử lý Idempotent (Chống Double-Click):** Nếu attempt đã ở trạng thái `GRADED`, hệ thống trả về kết quả đã chấm trước đó kèm mã HTTP `200 OK`, tuyệt đối không chấm lại hay ghi thêm event Outbox.
* **Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-User-Id: <student_uuid>`
  * `X-User-Roles: ROLE_STUDENT`
* **Request Body:**
```json
{
  "answers": [
    {
      "questionId": "111e4567-e89b-12d3-a456-426614174001",
      "selectedAnswerIds": [
        "aaa11111-e89b-12d3-a456-426614174001"
      ]
    },
    {
      "questionId": "222e4567-e89b-12d3-a456-426614174002",
      "selectedAnswerIds": [
        "ccc33333-e89b-12d3-a456-426614174003",
        "ddd44444-e89b-12d3-a456-426614174004"
      ]
    }
  ]
}
```
* **Response Thành công (HTTP 200 OK):**
```json
{
  "success": true,
  "data": {
    "attemptId": "4c3b2a1d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
    "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
    "attemptNumber": 2,
    "status": "GRADED",
    "totalScore": 3.00,
    "maxScore": 3.00,
    "scorePercent": 100.00,
    "passingScorePercent": 70.00,
    "passed": true,
    "bestScore": 100.00,
    "isBestScoreUpdated": true,
    "submittedAt": "2026-09-15T10:12:30Z",
    "reviewDetails": [
      {
        "questionId": "111e4567-e89b-12d3-a456-426614174001",
        "questionText": "Nguyên tắc Transactional Outbox Pattern giải quyết vấn đề gì?",
        "questionType": "SINGLE_CHOICE",
        "isCorrect": true,
        "points": 1.00,
        "scoreEarned": 1.00,
        "selectedAnswerIds": [
          "aaa11111-e89b-12d3-a456-426614174001"
        ],
        "correctAnswerIds": [
          "aaa11111-e89b-12d3-a456-426614174001"
        ],
        "explanation": "Transactional Outbox đảm bảo tính nhất quán cuối cùng giữa database local và message broker."
      },
      {
        "questionId": "222e4567-e89b-12d3-a456-426614174002",
        "questionText": "Những phương án nào sau đây là giải pháp chống mất gói tin trong kiến trúc Event-Driven?",
        "questionType": "MULTIPLE_CHOICE",
        "isCorrect": true,
        "points": 2.00,
        "scoreEarned": 2.00,
        "selectedAnswerIds": [
          "ccc33333-e89b-12d3-a456-426614174003",
          "ddd44444-e89b-12d3-a456-426614174004"
        ],
        "correctAnswerIds": [
          "ccc33333-e89b-12d3-a456-426614174003",
          "ddd44444-e89b-12d3-a456-426614174004"
        ],
        "explanation": "Outbox Pattern và RabbitMQ Publisher Confirms/Quorum Queues bảo vệ toàn vẹn thông điệp."
      }
    ]
  }
}
```
* **Response Lỗi Gửi Đáp án Không Hợp lệ (HTTP 422 Unprocessable Entity — Chuẩn hóa RFC 7807, RFC 9457 & ADR-009):**
```json
{
  "type": "https://api.lms.com/errors/invalid-answer-selection",
  "title": "Invalid Answer Selection",
  "status": 422,
  "detail": "Phương án trả lời '99999999-e89b-12d3-a456-426614174999' không thuộc về câu hỏi tương ứng trong đề thi.",
  "instance": "/api/v1/quizzes/attempts/4c3b2a1d-5e6f-7a8b-9c0d-1e2f3a4b5c6d/submit",
  "code": "INVALID_ANSWER_SELECTION",
  "timestamp": "2026-09-15T10:15:00Z"
}
```

---

#### 5.3.4. Endpoint: `POST /api/v1/quizzes/attempts/{attemptId}/auto-submit` (Tự động Thu bài khi Hết giờ — BR-QUIZ-01)
* **Mô tả:** Được kích hoạt tự động từ Client khi đồng hồ đếm ngược về $00:00$. Hệ thống chuyển trạng thái attempt sang **`TIMED_OUT`**, chấm điểm các câu đã trả lời, cho điểm $0$ các câu chưa làm, ghi bản ghi Outbox phát hành sự kiện `QUIZ_SUBMITTED` và trả về kết quả kèm lời giải thích.
* **Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-User-Id: <student_uuid>`
  * `X-User-Roles: ROLE_STUDENT`
* **Request Body:** Tương tự như `POST /submit`, chứa danh sách các câu đã trả lời được lưu trong LocalStorage trước khi hết giờ.
* **Response Thành công (HTTP 200 OK):**
```json
{
  "success": true,
  "data": {
    "attemptId": "4c3b2a1d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
    "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
    "attemptNumber": 2,
    "status": "TIMED_OUT",
    "totalScore": 1.00,
    "maxScore": 3.00,
    "scorePercent": 33.33,
    "passingScorePercent": 70.00,
    "passed": false,
    "bestScore": 100.00,
    "isBestScoreUpdated": false,
    "isAutoSubmitted": true,
    "submittedAt": "2026-09-15T10:15:00Z"
  }
}
```

---

#### 5.3.5. Endpoint: `GET /api/v1/quizzes/{id}/attempts` (Lịch sử Các Lần Thi của Học viên — UC-STU-08)
* **Mô tả:** Lấy danh sách lịch sử toàn bộ các lần làm bài thi của học viên đối với bài Quiz cụ thể kèm phân trang, hiển thị điểm số từng lần thi, trạng thái Đạt/Chưa đạt và giá trị Best Score chính thức.
* **Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-User-Id: <student_uuid>`
  * `X-User-Roles: ROLE_STUDENT`
* **Query Parameters:** `page=0&size=20&sort=attemptNumber,desc`
* **Response Thành công (HTTP 200 OK):**
```json
{
  "success": true,
  "data": {
    "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
    "maxRetakes": 3,
    "remainingRetakes": 1,
    "bestScore": 100.00,
    "hasPassed": true,
    "attempts": [
      {
        "attemptId": "4c3b2a1d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
        "attemptNumber": 2,
        "status": "GRADED",
        "totalScore": 3.00,
        "maxScore": 3.00,
        "scorePercent": 100.00,
        "passed": true,
        "startedAt": "2026-09-15T10:00:00Z",
        "submittedAt": "2026-09-15T10:12:30Z"
      },
      {
        "attemptId": "1a2b3c4d-5e6f-7a8b-9c0d-0e1f2a3b4c5d",
        "attemptNumber": 1,
        "status": "GRADED",
        "totalScore": 1.80,
        "maxScore": 3.00,
        "scorePercent": 60.00,
        "passed": false,
        "startedAt": "2026-09-14T15:00:00Z",
        "submittedAt": "2026-09-14T15:14:20Z"
      }
    ]
  },
  "pagination": {
    "page": 0,
    "size": 20,
    "totalElements": 2,
    "totalPages": 1,
    "last": true
  }
}
```

---

#### 5.3.6. Endpoint: `GET /api/v1/quizzes/attempts/{attemptId}` (Xem Chi tiết Kết quả & Lời giải Bài thi — UC-STU-08)
* **Mô tả:** Học viên xem lại chi tiết một lần làm bài cụ thể từ trang lịch sử thi. Trả về toàn bộ câu hỏi của lần thi đó, phương án học viên đã chọn, điểm đạt được của từng câu, đáp án đúng và lời giải thích chi tiết (`BR-QUIZ-07`).
* **Cảnh báo Bảo mật (In-Progress Guard):** Nếu attempt đang ở trạng thái `IN_PROGRESS` $\rightarrow$ Từ chối với HTTP `403 Forbidden` (`ATTEMPT_STILL_IN_PROGRESS`). Endpoint này chỉ mở khóa toàn diện khi `status IN ('GRADED', 'TIMED_OUT')`.
* **Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-User-Id: <student_uuid>`
  * `X-User-Roles: ROLE_STUDENT`
* **Response Thành công (HTTP 200 OK):**
```json
{
  "success": true,
  "data": {
    "attemptId": "4c3b2a1d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
    "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
    "attemptNumber": 2,
    "status": "GRADED",
    "totalScore": 3.00,
    "maxScore": 3.00,
    "scorePercent": 100.00,
    "passingScorePercent": 70.00,
    "passed": true,
    "startedAt": "2026-09-15T10:00:00Z",
    "submittedAt": "2026-09-15T10:12:30Z",
    "reviewDetails": [
      {
        "questionId": "111e4567-e89b-12d3-a456-426614174001",
        "questionText": "Nguyên tắc Transactional Outbox Pattern giải quyết vấn đề gì?",
        "questionType": "SINGLE_CHOICE",
        "points": 1.00,
        "scoreEarned": 1.00,
        "isCorrect": true,
        "selectedAnswerIds": [
          "aaa11111-e89b-12d3-a456-426614174001"
        ],
        "correctAnswerIds": [
          "aaa11111-e89b-12d3-a456-426614174001"
        ],
        "explanation": "Transactional Outbox đảm bảo tính nhất quán cuối cùng giữa database local và message broker."
      }
    ]
  }
}
```

---

#### 5.3.7. Endpoint: `POST /api/v1/instructor/questions` (Tạo Câu hỏi Trắc nghiệm — UC-INS-05)
* **Mô tả:** Giảng viên tạo mới câu hỏi vào Ngân hàng câu hỏi cá nhân. Hệ thống tự động xác thực các bất biến miền theo `BR-QUIZ-06`:
  * `SINGLE_CHOICE` & `TRUE_FALSE`: Phải có đúng duy nhất $01$ phương án `isCorrect = true`.
  * `MULTIPLE_CHOICE`: Phải có ít nhất $01$ phương án đúng và ít nhất $01$ phương án sai.
* **Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-User-Id: <instructor_uuid>`
  * `X-User-Roles: ROLE_INSTRUCTOR`
* **Request Body:**
```json
{
  "bankId": "550e8400-e29b-41d4-a716-446655440000",
  "questionText": "Những phương thức truyền thông nào sau đây thuộc giao tiếp đồng bộ (Synchronous)?",
  "questionType": "SINGLE_CHOICE",
  "defaultPoints": 1.00,
  "explanation": "OpenFeign/REST là lời gọi đồng bộ chặn I/O; RabbitMQ và Kafka là giao tiếp bất đồng bộ.",
  "answers": [
    {
      "answerText": "Spring Cloud OpenFeign qua HTTP REST",
      "isCorrect": true,
      "displayOrder": 1
    },
    {
      "answerText": "RabbitMQ Topic Exchange",
      "isCorrect": false,
      "displayOrder": 2
    },
    {
      "answerText": "Apache Kafka Event Stream",
      "isCorrect": false,
      "displayOrder": 3
    }
  ]
}
```
* **Response Thành công (HTTP 201 Created):**
```json
{
  "success": true,
  "data": {
    "questionId": "333e4567-e89b-12d3-a456-426614174003",
    "bankId": "550e8400-e29b-41d4-a716-446655440000",
    "questionText": "Những phương thức truyền thông nào sau đây thuộc giao tiếp đồng bộ (Synchronous)?",
    "questionType": "SINGLE_CHOICE",
    "defaultPoints": 1.00,
    "answersCount": 3,
    "createdAt": "2026-09-15T10:20:00Z"
  }
}
```
* **Response Lỗi Vi phạm Bất biến (HTTP 422 Unprocessable Entity — Chuẩn hóa RFC 7807, RFC 9457 & ADR-009):**
```json
{
  "type": "https://api.lms.com/errors/invalid-question-options",
  "title": "Invalid Question Configuration",
  "status": 422,
  "detail": "Câu hỏi dạng SINGLE_CHOICE chỉ được phép có duy nhất 01 đáp án đúng (isCorrect = true).",
  "instance": "/api/v1/instructor/questions",
  "code": "INVALID_QUESTION_OPTIONS",
  "timestamp": "2026-09-15T10:20:00Z"
}
```

---

#### 5.3.8. Endpoint: `POST /api/v1/instructor/quizzes` (Thiết lập Bài kiểm tra Quiz — UC-INS-06)
* **Mô tả:** Giảng viên tạo mới bài kiểm tra Quiz gắn vào đề cương Chương mục của khóa học, thiết lập thời lượng làm bài, ngưỡng điểm đạt, số lượt thi lại tối đa và gán danh sách câu hỏi từ ngân hàng kèm trọng số điểm của từng câu.
* **Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-User-Id: <instructor_uuid>`
  * `X-User-Roles: ROLE_INSTRUCTOR`
* **Request Body:**
```json
{
  "courseId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "chapterId": "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
  "title": "Quiz Chương 1: Tổng quan Kiến trúc Microservices",
  "description": "Yêu cầu hoàn thành đạt từ 70% trở lên để mở khóa bài học tiếp theo.",
  "durationMinutes": 15,
  "passingScorePercent": 70.00,
  "maxRetakes": 3,
  "questionAssignments": [
    {
      "questionId": "111e4567-e89b-12d3-a456-426614174001",
      "questionOrder": 1,
      "points": 1.00
    },
    {
      "questionId": "222e4567-e89b-12d3-a456-426614174002",
      "questionOrder": 2,
      "points": 2.00
    }
  ]
}
```
* **Response Thành công (HTTP 201 Created):**
```json
{
  "success": true,
  "data": {
    "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
    "courseId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
    "chapterId": "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
    "title": "Quiz Chương 1: Tổng quan Kiến trúc Microservices",
    "status": "DRAFT",
    "durationMinutes": 15,
    "passingScorePercent": 70.00,
    "maxRetakes": 3,
    "totalQuestions": 2,
    "maxScore": 3.00,
    "createdAt": "2026-09-15T10:30:00Z"
  }
}
```

---

#### 5.3.9. Endpoint: `POST /api/v1/instructor/quizzes/{id}/publish` (Xuất bản Bài kiểm tra Quiz — UC-INS-06)
* **Mô tả:** Giảng viên xuất bản bài quiz để mở quyền thi cho học viên. Hệ thống thẩm định `BR-QUIZ-06` (phải có $\ge 1$ câu hỏi, tổng điểm $\text{maxScore} > 0.00$). Sau khi xuất bản thành công, trạng thái chuyển sang `PUBLISHED` và kích hoạt bất biến đóng băng đề thi `BR-QUIZ-05`.
* **Headers:**
  * `Authorization: Bearer <JWT>`
  * `X-User-Id: <instructor_uuid>`
  * `X-User-Roles: ROLE_INSTRUCTOR`
* **Request Body:** Không có (`None` / Empty Body).
* **Response Thành công (HTTP 200 OK):**
```json
{
  "success": true,
  "data": {
    "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
    "title": "Quiz Chương 1: Tổng quan Kiến trúc Microservices",
    "status": "PUBLISHED",
    "totalQuestions": 2,
    "maxScore": 3.00,
    "publishedAt": "2026-09-15T10:35:00Z"
  }
}
```
* **Response Lỗi (HTTP 422 Unprocessable Entity — Chuẩn hóa RFC 7807, RFC 9457 & ADR-009):**
```json
{
  "type": "https://api.lms.com/errors/invalid-quiz-config",
  "title": "Invalid Quiz State For Publishing",
  "status": 422,
  "detail": "Bài kiểm tra phải có tối thiểu 01 câu hỏi và tổng điểm lớn hơn 0 trước khi xuất bản.",
  "instance": "/api/v1/instructor/quizzes/9fa85f64-5717-4562-b3fc-2c963f66afa6/publish",
  "code": "INVALID_QUIZ_CONFIGURATION",
  "timestamp": "2026-09-15T10:35:00Z"
}
```

---

#### 5.3.10. Endpoint: `GET /internal/quizzes/{id}/summary` (OpenFeign Lấy Tóm tắt Bài Quiz)
* **Mô tả:** Course Service gọi sang Assessment Service để lấy metadata tóm tắt bài Quiz nhằm dựng đề cương chi tiết của khóa học (`UC-INS-02`, `UC-STU-02`).
* **Caller:** `course-service`
* **Response Thành công (HTTP 200 OK):**
```json
{
  "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
  "title": "Quiz Chương 1: Tổng quan Kiến trúc Microservices",
  "status": "PUBLISHED",
  "durationMinutes": 15,
  "passingScorePercent": 70.00,
  "totalQuestions": 2,
  "maxScore": 3.00
}
```

---

#### 5.3.11. Endpoint: `GET /internal/quizzes/metrics/course/{courseId}` (OpenFeign Metrics Khảo thí Khóa học — UC-INS-10)
* **Mô tả:** Course Service BFF gọi để lấy số liệu tổng hợp kết quả khảo thí của toàn bộ học viên trong khóa học phục vụ Dashboard Giảng viên (`UC-INS-10`).
* **Caller:** `course-service` (BFF Aggregator)
* **Response Thành công (HTTP 200 OK):**
```json
{
  "courseId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
  "totalAttempts": 1540,
  "totalPassed": 1180,
  "passRatePercent": 76.62,
  "averageScorePercent": 78.45,
  "scoreDistribution": {
    "0-49%": 120,
    "50-69%": 240,
    "70-89%": 680,
    "90-100%": 500
  },
  "hardestQuestions": [
    {
      "questionId": "222e4567-e89b-12d3-a456-426614174002",
      "incorrectRatePercent": 42.50
    }
  ]
}
```

---

#### 5.3.12. Endpoint: `GET /internal/quizzes/by-chapter/{chapterId}` (OpenFeign Lấy Danh sách Quiz theo Chương mục — UC-INS-02, FR-COURSE-14)
* **Mô tả:** Course Service gọi để lấy danh mục tóm tắt toàn bộ các bài Quiz thuộc về một Chương mục cụ thể (`chapter_id`) nhằm dựng đầy đủ cấu trúc đề cương phân cấp đa tầng (Chương mục $\rightarrow$ Bài học & Quiz) cho khóa học (`FR-COURSE-14`).
* **Caller:** `course-service`
* **Response Thành công (HTTP 200 OK):**
```json
{
  "chapterId": "c1b2c3d4-e5f6-7a8b-9c0d-1e2f3a4b5c6d",
  "quizzes": [
    {
      "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
      "title": "Quiz Chương 1: Tổng quan Kiến trúc Microservices",
      "status": "PUBLISHED",
      "durationMinutes": 15,
      "passingScorePercent": 70.00,
      "totalQuestions": 10,
      "maxScore": 10.00
    }
  ]
}
```
* **Cấu hình Fallback:** Nếu Assessment Service gián đoạn hoặc chương mục chưa có bài thi nào, Fallback trả về mảng rỗng `[]` để Course Service tiếp tục dựng đề cương các bài học bình thường mà không gây gián đoạn toàn bộ trang.

---

## 6. Giao tiếp Liên Dịch vụ & Xử lý Bất đồng bộ (Inter-service Communication) {#section-6-communication}

### 6.1. Sự kiện Xuất bản qua RabbitMQ (Published Events) {#events-published}
Tuân thủ nghiêm ngặt danh mục 15 Domain Events chính thức của hệ sinh thái ([ADR-001](../adr/ADR-001.md), [DES-001](../DES-001.md) §3.2) và nguyên tắc Transactional Outbox Pattern ([ADR-002](../adr/ADR-002.md)), Assessment Service chịu trách nhiệm xuất bản duy nhất **01 sự kiện chính thức**:

| Tên Sự Kiện Domain | Routing Key ([ADR-001](../adr/ADR-001.md)) | Khi Nào Phát Ra? | Consumers Tiêu Thụ (Đăng ký nhận) |
| :--- | :--- | :--- | :--- |
| **`QUIZ_SUBMITTED`** | `assessment.quiz.submitted` | Sau khi chấm điểm bài thi xong (`GRADED` hoặc `TIMED_OUT`) và commit giao dịch CSDL thành công | • **`Enrollment Service`** (cập nhật bảng read-model `quiz_progress`, tính lại % tiến độ và xét điều kiện cấp chứng chỉ `BR-PROGRESS-02`)<br>• **`Notification Service`** (gửi email/thông báo chúc mừng hoặc thông báo kết quả thi cho học viên) |

> [!IMPORTANT]
> **Quy định Bất biến về Danh mục Sự kiện (Event Catalog Invariant):**
> Tuyệt đối **KHÔNG sinh thêm bất kỳ sự kiện nào ngoài danh mục** như `QUIZ_PASSED` hay `QUIZ_FAILED`. Trạng thái đạt hay không đạt của bài thi được thể hiện trực tiếp qua trường boolean `passed` nằm trong payload ECST (Event-Carried State Transfer) của sự kiện `QUIZ_SUBMITTED`.

* **Cấu hình Hạ tầng Message Broker (RabbitMQ Topology):**
  * **Exchange Name:** `lms.events` (Topic Exchange, durable, auto-delete: false).
  * **Publisher Confirms:** Kích hoạt chế độ `spring.rabbitmq.publisher-confirm-type = correlated` và `publisher-returns = true` bảo đảm Outbox Poller nhận được ACK từ RabbitMQ trước khi đánh dấu `status = 'SENT'`.
  * **Outbox Poller Worker Chống Race Condition ([ADR-002](../adr/ADR-002.md)):** Một Background Scheduled Job (`@Scheduled(fixedDelay = 5000)`) quét định kỳ các bản ghi có `status = 'PENDING'` trong bảng `outbox_events` (tối đa 50 bản ghi/lần quét thông qua partial index `idx_outbox_events_pending`). Khi chạy trên cụm nhiều container replica, worker áp dụng mệnh đề khóa hàng `SELECT ... FOR UPDATE SKIP LOCKED` để các instance phân chia xử lý độc lập mà không gây trùng lặp message. Sau khi nhận ACK xác nhận từ RabbitMQ Broker, worker cập nhật nguyên tử `status = 'SENT', processed_at = NOW()`.
  * **Chính sách Tự động Dọn dẹp Outbox (Pruning Policy per [ADR-002](../adr/ADR-002.md)):** Định kỳ hàng tuần vào lúc 02:00 AM Chủ Nhật, một Cron Job (`@Scheduled(cron = "0 0 2 * * SUN")`) tự động dọn dẹp các bản ghi Outbox có `status = 'SENT'` đã hoàn tất xử lý quá 7 ngày (`processed_at < NOW() - INTERVAL '7 days'`) nhằm chống phình CSDL (Table Bloat Prevention).
* **Cấu trúc Message Envelope chuẩn 7 trường của `QUIZ_SUBMITTED`:**
```json
{
  "eventId": "f1e2d3c4-b5a6-7890-1234-56789abcdef0",
  "eventType": "QUIZ_SUBMITTED",
  "occurredAt": "2026-09-15T10:12:30Z",
  "producer": "assessment-service",
  "version": "1.0",
  "correlationId": "c9d8e7f6-a5b4-3c2d-1e0f-9a8b7c6d5e4f",
  "payload": {
    "attemptId": "4c3b2a1d-5e6f-7a8b-9c0d-1e2f3a4b5c6d",
    "quizId": "9fa85f64-5717-4562-b3fc-2c963f66afa6",
    "courseId": "3fa85f64-5717-4562-b3fc-2c963f66afa6",
    "studentId": "987e6543-e21b-43d2-b654-426614174111",
    "studentEmail": "thanh.dinh@example.com",
    "attemptNumber": 2,
    "score": 100.00,
    "maxScore": 100.00,
    "passed": true,
    "bestScore": 100.00,
    "isBestScoreUpdated": true,
    "isAutoSubmitted": false,
    "submittedAt": "2026-09-15T10:12:30Z"
  }
}
```

---

### 6.2. Sự kiện Lắng nghe từ RabbitMQ (Subscribed Events) {#events-subscribed}
* **Trạng thái Tiêu thụ Sự kiện:** **Không có (None — Pure Event Producer)**.
* **Nguyên tắc Phân định Biên Kiến trúc:**
  * Assessment Service đóng vai trò là một **Producer thuần túy** trong kiến trúc Event-Driven của hệ thống. Dịch vụ không đăng ký lắng nghe bất kỳ Domain Event nào từ RabbitMQ.
  * Toàn bộ điều kiện cần thiết trước khi bắt đầu bài thi (xác thực học viên đã ghi danh, kiểm tra khóa tuần tự của bài thi Quiz) đều được xử lý đồng bộ theo thời gian thực (Real-time Synchronous) thông qua lời gọi OpenFeign sang Enrollment Service (`GET /internal/enrollments/check`).
  * Do không có Consumer Queue, Assessment Service không cần duy trì bảng `consumed_events` và không cần cấu hình Dead-Letter Queue (DLQ) cho chiều tiêu thụ.

---

### 6.3. Lời gọi Đồng bộ OpenFeign Ra Ngoài (Outbound REST Calls) {#openfeign-outbound}
Tuân thủ nguyên tắc đồ thị phụ thuộc phi chu trình (Acyclic Dependencies Principle — DAG per [DES-001](../DES-001.md) §3.1) và mẫu thiết kế Resilience Pattern ([ADR-003](../adr/ADR-003.md)), Assessment Service chỉ thực hiện duy nhất 01 lời gọi đồng bộ ra ngoài:

| Service Được Gọi | Endpoint Được Gọi | Mục Đích Gọi | Cấu Hình Resilience4j & Fallback Behavior |
| :--- | :--- | :--- | :--- |
| **`enrollment-service`**<br>*(Port nội bộ `8083`)* | `GET /internal/enrollments/check`<br>`?studentId={studentId}`<br>`&courseId={courseId}`<br>`&quizId={quizId}` | Thẩm định điều kiện tiên quyết trước khi mở đề thi (`POST /start`):<br>1. Học viên đã ghi danh khóa học (`isEnrolled == true`).<br>2. Bài quiz đã được mở khóa theo tiến trình học tuần tự (`isUnlocked == true` per `UC-STU-04`). | **Timeout:** Connect: 1s, Read: 2s.<br>**Retry:** Tối đa 2 lần (Exponential Backoff: 200ms, 400ms).<br>**Circuit Breaker (`assessmentToEnrollment`):**<br>• Sliding Window Size: 10 calls.<br>• Failure Rate Threshold: 50%.<br>• Wait Duration in Open State: 10s.<br>**Triết lý Fallback (Fail-Closed):**<br>Tuyệt đối không áp dụng Fail-Open. Nếu Enrollment Service gặp sự cố hoặc Circuit Breaker mở, hệ thống ném `EnrollmentServiceUnavailableException` $\rightarrow$ ControllerAdvice chuyển đổi thành HTTP `503 Service Unavailable` (`ENROLLMENT_SERVICE_UNAVAILABLE`). |

* **Cấu trúc DTO Nhận diện Phản hồi từ Enrollment Service (`EnrollmentCheckResponse`):**
```json
{
  "isEnrolled": true,
  "enrollmentStatus": "ACTIVE",
  "progressPercent": 75.00,
  "isUnlocked": true,
  "lockedReason": null,
  "enrolledAt": "2026-09-10T08:00:00Z"
}
```

> [!WARNING]
> **Tuyệt đối cấm tạo Lời gọi Đồng bộ Chiều ngược lại (No Circular Call):**
> Enrollment Service tuyệt đối không được phép gọi đồng bộ ngược lại sang Assessment Service để hỏi điểm. Mọi dữ liệu điểm số của học viên được đẩy sang Enrollment Service thuần túy qua sự kiện bất đồng bộ `QUIZ_SUBMITTED` để cập nhật bảng read-model `quiz_progress`, bảo vệ tuyệt đối tính độc lập và chống nghẽn đường truyền I/O.

---

### 6.4. Tích hợp Lưu trữ Đối tượng MinIO S3 (Object Storage Integration) {#minio-storage}
* **Trạng thái Tích hợp:** **Không có (None — Direct Storage Out-of-Scope)**.
* **Nguyên tắc Kiến trúc:**
  * Assessment Service chỉ quản lý siêu dữ liệu (Metadata), văn bản câu hỏi dạng Markdown và cấu hình các phương án lựa chọn dạng text/JSON trong CSDL quan hệ `assessment_db`. Dịch vụ **không trực tiếp phát hành hay quản lý tệp nhị phân lớn** trên cụm lưu trữ MinIO S3.
  * Trường hợp câu hỏi trắc nghiệm có chứa hình ảnh minh họa hoặc sơ đồ kiến trúc:
    * Giảng viên tải hình ảnh lên MinIO S3 bucket `lms-public-assets` thông qua phân hệ Quản lý Khóa học (`Course & Content Service` theo `UC-INS-03` / [ADR-007](../adr/ADR-007.md)).
    * Assessment Service chỉ lưu trữ đường dẫn URL tĩnh của hình ảnh đó lồng trực tiếp bên trong văn bản Markdown của trường `question_text` (ví dụ: `![Diagram](https://cdn.lms.com/assets/diagram.png)`). Do đó, dịch vụ hoàn toàn không cần cấp Pre-signed URL.

---

### 6.5. Sơ đồ Tuần tự Thực thi Phiên Thi & Đối soát Phân định Mã lỗi {#sequence-and-error-audit}

Khớp 100% với **Sequence Diagram 3.3.3** trong [DES-001](../DES-001.md), phân định rõ ràng giữa các kịch bản lỗi phân quyền/nghiệp vụ (`403`, `422`) và lỗi hạ tầng mạng (`503`):

```mermaid
sequenceDiagram
    autonumber
    actor S as Học viên (Client)
    participant GW as API Gateway
    participant ASM as Assessment Service
    participant ENR as Enrollment Service (Downstream)
    participant MQ as RabbitMQ (lms.events)

    Note over S,ASM: Giai đoạn 1: Khởi tạo phiên thi tính giờ (UC-STU-07)
    S->>GW: POST /api/v1/quizzes/{id}/start
    GW->>ASM: Forward startQuiz(studentId, quizId)
    ASM->>ENR: GET /internal/enrollments/check?studentId=...&courseId=...&quizId=... (OpenFeign)
    
    alt Kịch bản 1.1: Chưa ghi danh khóa học
        ENR-->>ASM: 200 OK (isEnrolled: false, isUnlocked: false)
        ASM-->>GW: 403 Forbidden (type: /errors/forbidden, code: NOT_ENROLLED)
        GW-->>S: 403 Forbidden ("Học viên chưa ghi danh khóa học này")
    else Kịch bản 1.2: Bị khóa theo tiến trình học tuần tự (UC-STU-04)
        ENR-->>ASM: 200 OK (isEnrolled: true, isUnlocked: false)
        ASM-->>GW: 403 Forbidden (type: /errors/forbidden, code: QUIZ_LOCKED)
        GW-->>S: 403 Forbidden ("Vui lòng hoàn thành các bài học trước để mở khóa bài thi")
    else Kịch bản 1.3: Enrollment Service gián đoạn / Circuit Breaker OPEN (Fail-Closed)
        ENR--xASM: Connection Timeout / CallNotPermittedException
        ASM-->>GW: 503 Service Unavailable (type: /errors/enrollment-service-unavailable)
        GW-->>S: 503 Service Unavailable ("Dịch vụ kiểm tra ghi danh tạm thời gián đoạn, vui lòng thử lại sau")
    else Kịch bản 1.4: Đã ghi danh & Đã mở khóa hợp lệ
        ENR-->>ASM: 200 OK (isEnrolled: true, isUnlocked: true)
        ASM->>ASM: Kiểm tra số lượt thi đã dùng so với maxRetakes (BR-QUIZ-03)
        alt Đã hết lượt thi cho phép
            ASM-->>GW: 422 Unprocessable Entity (type: /errors/max-retakes-reached)
            GW-->>S: 422 Unprocessable Entity ("Bạn đã sử dụng hết số lượt làm bài cho phép")
        else Còn lượt thi hợp lệ (Khởi tạo thành công)
            ASM->>ASM: Xáo trộn câu hỏi & đáp án (Fisher-Yates Shuffle per BR-QUIZ-04)
            ASM->>ASM: Khởi tạo quiz_attempts (expires_at = NOW + duration, snapshot lưu CSDL)
            ASM-->>GW: 200 OK (attemptId, durationMinutes, questions KHÔNG CÓ is_correct)
            GW-->>S: 200 OK (Bắt đầu đồng hồ đếm ngược)
        end
    end

    Note over S,MQ: Giai đoạn 2: Nộp bài & Tự động chấm điểm (UC-STU-08)
    alt Học viên chủ động nộp bài
        S->>GW: POST /api/v1/quizzes/attempts/{attemptId}/submit (answers)
        GW->>ASM: Forward submit
    else Hết giờ làm bài (BR-QUIZ-01)
        S->>GW: POST /api/v1/quizzes/attempts/{attemptId}/auto-submit (answers)
        GW->>ASM: Forward autoSubmit
    end

    ASM->>ASM: Chấm điểm All-or-Nothing, so khớp Passing Score (BR-QUIZ-02)
    ASM->>ASM: Cập nhật Best Score (BR-QUIZ-03)
    ASM->>ASM: Lưu bản ghi Outbox (QUIZ_SUBMITTED) trong cùng DB transaction (ADR-002)
    ASM-->>GW: 200 OK (score, passed, bestScore, reviewDetails mở khóa đáp án & giải thích)
    GW-->>S: 200 OK (Hiển thị kết quả chi tiết)

    Note over ASM,MQ: Giai đoạn 3: Xuất bản sự kiện bất đồng bộ qua Transactional Outbox
    ASM->>MQ: Outbox Poller publish QUIZ_SUBMITTED (ECST payload qua lms.events)
```

#### Bảng Đối soát Phân định Bản chất Mã lỗi (Error Code Audit Matrix):

| Tình Huống Kích Hoạt | Lớp Xử Lý / Bắt Lỗi | HTTP Status | RFC 7807 Type Slug | Bản Chất Kiến Trúc |
| :--- | :--- | :---: | :--- | :--- |
| Học viên chưa ghi danh khóa học | Tầng kiểm soát OpenFeign (`AccessGuard`) | **`403 Forbidden`** | `/errors/forbidden` (`NOT_ENROLLED`) | **Bảo mật / Phân quyền:** Người dùng không có quyền truy cập đề thi. |
| Bài quiz chưa mở theo học tuần tự | Tầng kiểm soát OpenFeign (`SequentialGuard`) | **`403 Forbidden`** | `/errors/forbidden` (`QUIZ_LOCKED`) | **Quy tắc Nghiệp vụ:** Chưa hoàn thành bài học trước (`UC-STU-04`). |
| Học viên cố truy cập bài thi của người khác | Tầng phân quyền sở hữu tài nguyên | **`403 Forbidden`** | `/errors/forbidden` | **Bảo mật:** Vi phạm nguyên tắc bảo mật dữ liệu cá nhân. |
| Đã dùng hết số lượt thi cho phép | Tầng nghiệp vụ Assessment Service | **`422 Unprocessable`** | `/errors/max-retakes-reached` | **Quy tắc Nghiệp vụ:** Vi phạm điều kiện số lượt thi `BR-QUIZ-03`. |
| Sửa bài thi đã xuất bản hoặc đã có người thi | Tầng nghiệp vụ Assessment Service | **`422 Unprocessable`** | `/errors/quiz-frozen` | **Bất biến Miền:** Vi phạm quy tắc đóng băng đề thi `BR-QUIZ-05`. |
| Gửi ID phương án không thuộc câu hỏi | Tầng kiểm định dữ liệu câu trả lời | **`422 Unprocessable`** | `/errors/invalid-answer-selection` | **Toàn vẹn Dữ liệu:** Can thiệp payload trái phép (Edge Case 3). |
| Mạng chập chờn khi gọi Enrollment Service | OpenFeign Client / `FeignException.ServiceUnavailable` | **`503 Service Unavailable`** | `/errors/enrollment-service-unavailable` | **Hạ tầng / Resilience:** Dịch vụ phụ thuộc gặp sự cố, áp dụng Fail-Closed. |
| Circuit Breaker OPEN khi gọi Enrollment | Resilience4j `CallNotPermittedException` | **`503 Service Unavailable`** | `/errors/circuit-breaker-open` | **Hạ tầng / Ngắt mạch:** Ngăn chặn sự cố sập dây chuyền (Cascading Failure). |

---

## 7. Bảo mật, Bộ nhớ đệm & Khả năng Phục hồi (NFR & Resilience) {#section-7-nfr}

### 7.1. Bảo mật & Phân quyền Truy cập (Security, RBAC & Zero Data Leakage) {#security-rbac}

#### 7.1.1. Xác thực Stateless JWT & Cách ly Mạng Zero Trust ([ADR-008](../adr/ADR-008.md)) {#security-jwt-zerotrust}
* **Cơ chế Thẩm thực Ủy quyền (Stateless Gateway Authentication):**
  * API Gateway chịu trách nhiệm giải mã, kiểm tra chữ ký số mật mã của Access Token JWT và trích xuất danh tính người dùng.
  * Khi chuyển tiếp request vào Assessment Service (cổng `8084`), Gateway đính kèm các HTTP Headers an toàn:
    * `X-User-Id`: UUID của người dùng hiện tại (ví dụ: `987e6543-e21b-43d2-b654-426614174111`).
    * `X-User-Roles`: Danh sách vai trò cách nhau bởi dấu phẩy (ví dụ: `ROLE_STUDENT`, `ROLE_INSTRUCTOR`, `ROLE_ADMIN`).
  * `AssessmentServiceSecurityFilter` chặn bắt các headers này để thiết lập `SecurityContextHolder` trong luồng xử lý Spring Security mà không cần truy vấn ngược lại CSDL hay Auth Service.
* **Cách ly Mạng Ba Tầng Zero-Trust (Docker Network Topology):**
  * Container `assessment-service` chỉ gia nhập 02 mạng nội bộ cô lập:
    1. `lms-app-net` (`172.20.0.0/16`): Giao tiếp với API Gateway, gọi OpenFeign sang `enrollment-service`, và kết nối Message Broker RabbitMQ.
    2. `lms-data-net` (`172.28.0.0/16`): Kết nối bảo mật đến CSDL PostgreSQL `assessment_db` và cụm Redis Cache. Tuyệt đối không mở port CSDL (5432) ra ngoài Host máy chủ vật lý theo [ADR-008](../adr/ADR-008.md).
  * Chặn tuyệt đối kết nối từ dải mạng Internet hoặc `lms-edge-net` trực tiếp vào Assessment Service.
* **Bảo vệ Endpoints Nội bộ (`/internal/**`):**
  * Mọi endpoint bắt đầu bằng `/internal/**` (ví dụ: `GET /internal/quizzes/.../summary`) bị API Gateway từ chối phục vụ (chặn từ mép mạng).
  * Tại cấu hình Spring Security của Assessment Service, bộ lọc `InternalIpFilter` xác minh nguồn gốc request bắt buộc thuộc dải mạng nội bộ `lms-app-net`, từ chối bất kỳ gói tin nào không hợp lệ bằng mã lỗi HTTP `403 Forbidden`.

#### 7.1.2. Phân quyền Phương thức (Method-Level RBAC per Endpoints) {#security-rbac-methods}
Áp dụng cơ chế `@EnableMethodSecurity` và kiểm soát chặt chẽ bằng tiền tố `@PreAuthorize`:
* **Nhóm Giảng viên (`ROLE_INSTRUCTOR`):**
  * Có quyền truy cập đầy đủ các API quản lý đề cương khảo thí: CRUD Ngân hàng câu hỏi (`/api/v1/instructor/questions/**`), CRUD Bài thi Quiz (`/api/v1/instructor/quizzes/**`), Gán câu hỏi vào bài thi, và Xuất bản bài thi (`POST /api/v1/instructor/quizzes/{id}/publish`).
* **Nhóm Học viên (`ROLE_STUDENT`):**
  * Có quyền truy cập các API phục vụ học tập và khảo thí: Tra cứu thông tin tổng quan bài thi (`GET /api/v1/quizzes/{id}/overview`), Bắt đầu phiên thi tính giờ (`POST /api/v1/quizzes/{id}/start`), Nộp bài thi chủ động (`POST /api/v1/quizzes/attempts/{attemptId}/submit`), Thu bài tự động khi hết giờ (`POST /api/v1/quizzes/attempts/{attemptId}/auto-submit`), Tra cứu lịch sử các lượt thi (`GET /api/v1/quizzes/{id}/attempts`), và Xem chi tiết bài đã thi (`GET /api/v1/quizzes/attempts/{attemptId}`).
* **Nhóm Quản trị viên (`ROLE_ADMIN`):**
  * Kế thừa toàn bộ quyền tra cứu của cả hai nhóm trên để phục vụ công tác thanh tra chất lượng học liệu, kiểm duyệt đề thi, và xử lý khiếu nại phúc khảo điểm số của học viên toàn sàn.

#### 7.1.3. Kiểm tra Quyền Sở hữu Tài nguyên (Resource Ownership Verification) {#security-ownership}
Nhằm ngăn ngừa triệt để lỗ hổng Bảo mật Đối tượng Trực tiếp Không an toàn (IDOR — Insecure Direct Object Reference), tầng Service bắt buộc kiểm định tính chính chủ của tài nguyên:
1. **Kiểm tra Quyền Sở hữu của Giảng viên (Instructor Ownership Check):**
   * Khi thực hiện chỉnh sửa/xóa câu hỏi (`Question`) hoặc bài thi (`Quiz`), Service kiểm tra:
     ```java
     if (!quiz.getInstructorId().equals(currentUserId) && !currentUserRoles.contains("ROLE_ADMIN")) {
         throw new ForbiddenOperationException("Bạn không có quyền chỉnh sửa bài thi của giảng viên khác.");
     }
     ```
2. **Kiểm tra Quyền Sở hữu của Học viên (Student Ownership Check):**
   * Khi học viên gọi API nộp bài hoặc tra cứu kết quả/lịch sử của một phiên thi (`QuizAttempt`), Service kiểm tra:
     ```java
     if (!attempt.getStudentId().equals(currentUserId) && !currentUserRoles.contains("ROLE_ADMIN")) {
         throw new ForbiddenOperationException("Bạn không có quyền truy cập hoặc can thiệp phiên thi của học viên khác.");
     }
     ```

#### 7.1.4. Bảo mật Chống Lộ Đề thi & Đáp án (Zero Data Leakage Security Architecture) {#security-zero-leakage}
Khảo thí trắc nghiệm trực tuyến đòi hỏi tính bảo mật tuyệt đối về dữ liệu câu hỏi và đáp án đúng. Assessment Service áp dụng nguyên tắc **Zero Data Leakage** xuyên suốt các lớp kiến trúc:
* **Tách biệt DTO Độc lập theo Từng Giai đoạn Vòng đời Phiên thi:**
  * **Giai đoạn Đang thi (`IN_PROGRESS`):** Endpoint `POST /start` và `GET /attempts/{attemptId}` (khi chưa nộp) bắt buộc serialize qua `QuizTakingResponse`:
    ```java
    public record QuizTakingAnswerDto(
        UUID answerId, 
        String answerText
    ) {} // TUYỆT ĐỐI KHÔNG CÓ trường isCorrect!

    public record QuizTakingQuestionDto(
        UUID questionId, 
        String questionText, 
        String questionType, 
        Double points, 
        List<QuizTakingAnswerDto> answers
    ) {} // TUYỆT ĐỐI KHÔNG CÓ trường explanation!
    ```
  * **Giai đoạn Đã Chấm điểm (`GRADED` hoặc `TIMED_OUT`):** Chỉ sau khi giao dịch chấm điểm commit thành công và trạng thái phiên thi đã chốt, API mới mở khóa DTO `QuizAttemptReviewResponse` chứa đầy đủ các trường: `isCorrect`, `userSelected`, `explanation`, và `pointsAwarded`.
* **Kháng Lỗ hổng Trích xuất Dữ liệu Mạng (Network Inspection Proof):**
  * Dù học viên có sử dụng công cụ DevTools (F12), Charles Proxy, Postman hay can thiệp HTTP response payload, dữ liệu về đáp án đúng và lời giải giải thích đều không tồn tại trong gói tin mạng truyền tải.
* **Bảo vệ Snapshots Thứ tự Ngẫu nhiên (Persistent Attempt Snapshot):**
  * Thứ tự câu hỏi và thứ tự các phương án trả lời được sinh ngẫu nhiên qua thuật toán Fisher-Yates Shuffle (`BR-QUIZ-04`) tại thời điểm `POST /start` và được lưu cứng thành mảng JSON vào cột `quiz_attempts.question_snapshots`. Tránh việc tính toán lại ngẫu nhiên ở các lần truy vấn tiếp theo, triệt tiêu nguy cơ học viên F5 trình duyệt để thay đổi đề thi.

#### 7.1.5. Chống Tua Giờ Máy Khách & Quyền Thẩm định Thời gian (Server-Side Time Authority) {#security-time-authority}
* **Vô hiệu hóa Can thiệp Đồng hồ Trình duyệt (Client Clock Manipulation Resistance):**
  * Đồng hồ đếm ngược hiển thị trên trình duyệt (Web/Mobile UI) chỉ đóng vai trò hỗ trợ trải nghiệm người dùng (UX Countdown Timer).
  * Toàn bộ thẩm quyền quyết định bài thi có hợp lệ hay đã quá hạn hoàn toàn thuộc về máy chủ:
    $$\text{isExpired} = (\text{currentTimeUTC} > \text{expiresAt} + 15\text{s})$$
  * Thời gian `currentTimeUTC` được lấy từ hệ thống máy chủ đồng bộ qua giao thức NTP (Network Time Protocol), lưu trữ dạng UTC Timestamp (`TIMESTAMP WITH TIME ZONE`). Việc học viên thay đổi giờ hệ thống trên máy tính cá nhân hoàn toàn không ảnh hưởng đến kết quả thẩm định.
* **Thời gian Ân hạn Mạng (Network Latency Grace Period):**
  * Máy chủ cấp dung sai tối đa **15 giây** (`BR-QUIZ-01`) khi tiếp nhận `POST /submit` nhằm bù đắp độ trễ truyền gói tin qua mạng Internet công cộng hoặc hiện tượng giật lag đường truyền.

---

### 7.2. Chiến lược Bộ nhớ đệm Redis & Tối ưu Thông lượng (Redis Caching Strategy) {#redis-caching}

Assessment Service là dịch vụ có lưu lượng truy cập mang tính chất đột biến (Traffic Burst), đặc biệt khi một lớp học có hàng trăm học viên cùng mở đề thi hoặc cùng nộp bài tại thời điểm kết thúc giờ thi. Dịch vụ ứng dụng cụm Redis Cache theo mô hình **Cache-Aside kết hợp Distributed Mutex** để đạt độ trễ $< 5\text{ms}$ và bảo vệ CSDL PostgreSQL.

#### 7.2.1. Cấu hình Phân bổ Khóa Bộ đệm (Key Patterns & TTL) {#redis-keys-ttl}

| Key Pattern | Cấu trúc Dữ liệu | TTL | Mục Đích Sử Dụng | Chiến Lược Làm Mới & Invalidation |
| :--- | :---: | :---: | :--- | :--- |
| `assessment:quiz:overview:{quizId}` | String (JSON) | 30 phút | Lưu đệm siêu dữ liệu bài thi (`QuizOverviewResponse`) cho học viên xem trước khi quyết định bấm "Bắt đầu làm bài" | **Cache-Aside:** Evict ngay lập tức (`@CacheEvict`) khi Giảng viên cập nhật cấu hình Quiz hoặc Xuất bản bài thi (`PUBLISHED`). |
| `assessment:quiz:questions-bank:{quizId}` | String (JSON) | 1 giờ | Lưu đệm danh sách câu hỏi và đáp án gốc của đề thi đã `PUBLISHED`, phục vụ thuật toán Fisher-Yates xáo trộn siêu tốc trên RAM mà không cần JOIN 4 bảng CSDL | **Write-On-Publish:** Tải lên cache khi Quiz chuyển trạng thái `PUBLISHED`. Evict khi Quiz bị đóng băng hoặc xóa. |
| `assessment:lock:start:{studentId}:{quizId}` | String (UUID) | 10 giây | Distributed Lock ngăn chặn Race Condition khi học viên click liên tiếp nhiều lần nút "Bắt đầu làm bài" (`POST /start`) | Tự giải phóng ngay sau khi Transaction tạo attempt commit thành công, hoặc tự hết hạn sau 10 giây. |
| `assessment:lock:submit:{attemptId}` | String (UUID) | 15 giây | Distributed Lock ngăn chặn Double-Submit đồng thời trên cùng một phiên thi (Idempotency Guard) | Tự giải phóng sau khi chấm điểm và lưu kết quả thành công, hoặc tự hết hạn sau 15 giây. |

#### 7.2.2. Khóa Phân tán Redis Mutex Chống Race Condition Khi Bắt đầu & Nộp bài {#redis-distributed-lock}
* **Chống Tạo Trùng Phiên Thi (Start Quiz Mutex):**
  * Khi nhận request `POST /api/v1/quizzes/{id}/start`, hệ thống thực thi lệnh nguyên tử:
    ```bash
    SET assessment:lock:start:{studentId}:{quizId} {requestId} NX EX 10
    ```
  * Nếu không lấy được khóa (trả về `nil`): Nghĩa là request trước đó của học viên đang được xử lý. Service từ chối xử lý song song và trả về HTTP `409 Conflict` (`ACTIVE_ATTEMPT_EXISTS`) hoặc chuyển tiếp vào cơ chế Session Recovery (nếu phiên trước đã tạo xong).
* **Bảo vệ Tính Đơn định Khi Nộp Bài (Submit Quiz Mutex & Replay Idempotency):**
  * Khi nhận request nộp bài `POST /submit` hoặc `POST /auto-submit`, Service thiết lập khóa:
    ```bash
    SET assessment:lock:submit:{attemptId} {requestId} NX EX 15
    ```
  * **Xử lý Nộp lại Cùng Payload (Idempotent Replay):** Nếu attempt đã ở trạng thái `GRADED`, Service trả về ngay kết quả đã chấm trước đó kèm HTTP `200 OK` (không chấm lại, không trừ điểm, không ném lỗi 500).
  * **Xử lý Nộp Bài Đồng thời Khác Payload:** Nếu khóa đang bị chiếm giữ hoặc attempt đã đóng mà payload gửi lên khác biệt, Service ném ngoại lệ `AttemptAlreadySubmittedException` trả về HTTP `409 Conflict` (`ATTEMPT_ALREADY_SUBMITTED`).

#### 7.2.3. Khả năng Chịu lỗi Redis (Fail-Open Graceful Degradation Policy) {#redis-resilience}
Trong trường hợp hạ tầng Redis gặp sự cố (mất kết nối, timeout hoặc cụm Redis khởi động lại):
* Toàn bộ thao tác đọc Cache bài thi (`assessment:quiz:overview:*` và `assessment:quiz:questions-bank:*`) được bọc bởi Fallback Logic: Khi Redis timeout ($> 500\text{ms}$), hệ thống tự động truy vấn trực tiếp từ CSDL PostgreSQL.
* Đối với Distributed Lock: Nếu Redis mất kết nối hoàn toàn, hệ thống fallback dựa vào **Partial Unique Index** `uq_quiz_attempts_active_student` và cơ chế Khóa bi quan hàng CSDL (`SELECT ... FOR UPDATE` trên bảng `quiz_attempts`) để bảo toàn tính toàn vẹn dữ liệu.
* Ghi log cảnh báo `WARN: Redis Cache Unavailable. Falling back to DB querying & Pessimistic Locks` và tăng counter cảnh báo Prometheus `lms_redis_fallback_total`. Tuyệt đối không làm gián đoạn bài thi của học viên.

---

### 7.3. Cấu hình Luồng Ảo Java 21 & Xử lý Đồng thời (Virtual Threads per ADR-007) {#virtual-threads}

Assessment Service được xây dựng trên nền tảng **Java 21 LTS** và **Spring Boot 3.3.x**, kích hoạt luồng ảo (Virtual Threads — Project Loom) nhằm tối ưu hóa năng lực xử lý đồng thời cho các tác vụ nghẽn I/O (I/O-Bound Operations):

```properties
# Kích hoạt Project Loom trên toàn bộ Web Server (Tomcat Embedded)
spring.threads.virtual.enabled=true
```

#### 7.3.1. Lợi ích Kiến trúc đối với Kịch bản Khảo thí:
* **Hấp thụ Xung đột Lưu lượng Giờ Cao điểm (Traffic Spike Handling):**
  * Vào cuối giờ thi của một đợt kiểm tra lớn, hàng nghìn học viên đồng loạt gửi request nộp bài (`POST /submit`). Trong mô hình truyền thống Thread-per-Request với Platform Threads, hệ thống dễ rơi vào tình trạng cạn kiệt Thread Pool (Thread Starvation).
  * Với Virtual Threads, việc gọi đồng bộ OpenFeign sang Enrollment Service để kiểm tra quyền, ghi nhận Outbox xuống PostgreSQL, hoặc gọi Redis diễn ra trên các luồng ảo có chi phí bộ nhớ cực thấp (~vài KB/thread thay vì 1MB/thread), giúp hệ thống duy trì thông lượng tối đa mà không bị nghẽn (No Thread Blocking Overhead).
* **Tối ưu Hóa I/O-bound OpenFeign Client:**
  * Lời gọi HTTP sang `enrollment-service` (`GET /internal/enrollments/check`) dù có độ trễ 200ms - 500ms cũng không chiếm dụng tài nguyên CPU, giải phóng Carrier Thread để phục vụ các yêu cầu tính toán chấm điểm khác.

#### 7.3.2. Quy tắc An toàn Chống Treo Luồng (Thread Pinning Prevention):
* **Triệt tiêu Từ khóa `synchronized` trong Vùng Gọi I/O:**
  * Tuyệt đối không sử dụng khối `synchronized` bao quanh các phương thức gọi CSDL, Feign Client, Redis hoặc RabbitMQ để tránh việc Virtual Thread bị ghim chặt vào Carrier Thread (Thread Pinning).
  * Thay thế toàn bộ bằng `java.util.concurrent.locks.ReentrantLock` khi cần đồng bộ hóa tài nguyên cục bộ trong bộ nhớ.
* **Điều chỉnh Kích thước HikariCP Connection Pool:**
  * Virtual Threads cho phép tạo ra hàng chục nghìn luồng, nhưng số lượng kết nối vật lý tới PostgreSQL bị giới hạn bởi phần cứng. Cấu hình Connection Pool `HikariCP` duy trì ở mức tối ưu (`maximum-pool-size: 30`, `connection-timeout: 30000ms`) kết hợp chỉ số `leak-detection-threshold: 2000ms` để phát hiện rò rỉ kết nối.

---

### 7.4. Khả năng Quan sát & Đo lường Giám sát (Observability & Actuator per ADR-004) {#observability-metrics}

Tuân thủ quyết định kiến trúc [ADR-004](../adr/ADR-004.md), Assessment Service phơi bày các chỉ số vận hành và điểm cuối giám sát sức khỏe thông qua **Spring Boot Actuator** tích hợp Prometheus:

* **Actuator Endpoints Phơi bày qua Cổng 8084 (Chỉ truy cập nội bộ):**
  * `GET /actuator/health`: Cung cấp chi tiết trạng thái Liveness và Readiness của 4 thành phần phụ thuộc cốt lõi:
    * `db`: Kiểm tra kết nối CSDL PostgreSQL `assessment_db`.
    * `rabbit`: Kiểm tra kết nối Message Broker RabbitMQ (`lms.events`).
    * `redis`: Kiểm tra cụm cache Redis.
    * `outboxBacklog`: Chỉ báo tùy biến cảnh báo nếu số lượng bản ghi Outbox có `status = 'PENDING'` vượt quá 100 bản ghi.
  * `GET /actuator/prometheus`: Điểm cuối thu thập dữ liệu định kỳ của Prometheus Scraper (chu kỳ 15 giây/lần).

#### Danh mục Custom Prometheus Metrics Phục vụ Đo lường Khảo thí:

| Metric Tên Gọi | Kiểu Metric | Labels (Thẻ Định danh) | Ý Nghĩa Vận Hành & Mục Tiêu Giám Sát |
| :--- | :---: | :--- | :--- |
| `lms_quiz_attempts_total` | Counter | `quiz_id`, `status` (`PASSED`, `FAILED`, `TIMED_OUT`) | Đếm tổng số lượt nộp bài thi thành công, phân loại theo kết quả thi để theo dõi quy mô khảo thí |
| `lms_quiz_active_attempts` | Gauge | `quiz_id` | Đo số lượng phiên thi đang diễn ra đồng thời (`IN_PROGRESS`), phục vụ dự báo tải đột biến |
| `lms_quiz_score_percent` | Histogram | `quiz_id`, `le` (`0.4`, `0.6`, `0.7`, `0.85`, `1.0`) | Phân phối phổ điểm của học viên, giúp phát hiện đề thi quá khó hoặc quá dễ theo thời gian thực |
| `lms_quiz_duration_seconds` | Histogram | `quiz_id` | Thời gian thực tế học viên hoàn thành bài thi so với thời lượng tối đa cho phép |
| `lms_outbox_pending_events` | Gauge | `service` (`assessment-service`) | Đo số lượng sự kiện chờ phát hành trong bảng `outbox_events` ([ADR-002](../adr/ADR-002.md)). Kích hoạt cảnh báo P1 nếu giá trị $> 100$ liên tục trong 2 phút |
| `lms_feign_enrollment_call_duration_seconds` | Histogram | `status` (`success`, `fallback`, `error`) | Đo lường độ trễ mạng và tỷ lệ thành công của lời gọi OpenFeign sang Enrollment Service |

---

### 7.5. Khả năng Chịu lỗi & Từ điển Mã lỗi RFC 7807 (Problem Details per ADR-009) {#resilience-errors}

Toàn bộ các phản hồi lỗi từ Assessment Service đều được chuyển đổi nhất quán thành định dạng chuẩn quốc tế **RFC 7807 / RFC 9457** (`application/problem+json`) theo quyết định kiến trúc [ADR-009](../adr/ADR-009.md).

#### 7.5.1. Cơ chế Hiện thực hóa Tập trung qua Spring Framework 6 (`ProblemDetail`)
Triển khai bộ điều phối `@RestControllerAdvice` kế thừa `ResponseEntityExceptionHandler` (tận dụng hỗ trợ gốc của **Spring Framework 6 / Spring Boot 3.3.4+**):
* **Lớp nền tảng Spring 6:** Sử dụng `org.springframework.http.ProblemDetail`.
* **Trường mở rộng bắt buộc:** Sử dụng `ProblemDetail.setProperty("code", ...)` và `ProblemDetail.setProperty("timestamp", ...)` để đính kèm Business Error Code dạng `SCREAMING_SNAKE_CASE` và thời gian ISO-8601 UTC.
* **Header Giao vận:** Tự động đính kèm `Content-Type: application/problem+json` cho mọi phản hồi lỗi $4xx$ và $5xx$.
* **Bảo mật An toàn:** Tuyệt đối ẩn hoàn toàn dấu vết Stack Trace nội bộ khi phản hồi cho Client; chỉ ghi nhật ký chi tiết vào Server Log kèm `correlationId` để phục vụ truy vết sự cố.

```java
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(AssessmentException.class)
    public ProblemDetail handleAssessmentException(AssessmentException ex, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(ex.getHttpStatus(), ex.getMessage());
        problem.setType(URI.create("https://api.lms.com/errors/" + ex.getErrorCode().toLowerCase().replace('_', '-')));
        problem.setTitle(ex.getTitle());
        problem.setInstance(URI.create(request.getRequestURI()));
        // Đính kèm các trường mở rộng bắt buộc theo ADR-009:
        problem.setProperty("code", ex.getErrorCode());
        problem.setProperty("timestamp", Instant.now().toString());
        return problem;
    }
}
```

#### 7.5.2. Cấu trúc Response Lỗi Chuẩn Mực (ADR-009 / RFC 7807 / RFC 9457)

* **Response Lỗi Nghiệp vụ:**
```json
{
  "type": "https://api.lms.com/errors/max-retakes-reached",
  "title": "Unprocessable Entity",
  "status": 422,
  "detail": "Bạn đã sử dụng hết 3/3 lượt làm bài cho phép của bài thi này.",
  "instance": "/api/v1/quizzes/9fa85f64-5717-4562-b3fc-2c963f66afa6/start",
  "code": "MAX_RETAKES_REACHED",
  "timestamp": "2026-09-15T10:00:00Z"
}
```

* **Response Lỗi Xác thực Dữ liệu (Bean Validation `@Valid`):**
```json
{
  "type": "https://api.lms.com/errors/validation-failed",
  "title": "Validation Failed",
  "status": 400,
  "detail": "Dữ liệu cấu hình câu hỏi hoặc bài thi gửi lên không thỏa mãn ràng buộc.",
  "instance": "/api/v1/instructor/questions",
  "code": "VALIDATION_FAILED",
  "timestamp": "2026-09-15T10:20:00Z",
  "invalidParams": [
    {
      "field": "answers",
      "message": "Danh sách phương án lựa chọn phải có tối thiểu 2 đáp án",
      "rejectedValue": "[]"
    }
  ]
}
```

#### 7.5.3. Bảng Từ điển Mã lỗi Toàn diện (Error Code Dictionary)

Bảng dưới đây thống kê đầy đủ 100% các mã lỗi nghiệp vụ, bảo mật và hạ tầng của Assessment Service, loại bỏ mọi sự mơ hồ và đảm bảo tính tương thích tuyệt đối cho đội ngũ Frontend và Backend:

| Mã Lỗi Java / Enum | HTTP Status | URI Type (`ADR-009`) | Mô Tả Chi Tiết Ngữ Cảnh & Nguyên Nhân | Biện Pháp Khắc Phục Khuyến Nghị |
| :--- | :---: | :--- | :--- | :--- |
| `NOT_ENROLLED` | **`403`** | `https://api.lms.com/errors/not-enrolled` | Học viên chưa ghi danh khóa học, không được phép truy cập hoặc làm bài thi | Điều hướng học viên đến trang ghi danh khóa học (`POST /api/v1/courses/{id}/enroll`). |
| `QUIZ_LOCKED` | **`403`** | `https://api.lms.com/errors/quiz-locked` | Bài thi bị khóa do học viên chưa hoàn thành các bài học trước trong lộ trình học tuần tự (`UC-STU-04`) | Hướng dẫn học viên hoàn thành các bài học/quiz tiền đề để mở khóa bài thi. |
| `FORBIDDEN_OPERATION` | **`403`** | `https://api.lms.com/errors/forbidden` | Cố tình truy cập hoặc thao tác trên tài nguyên không thuộc quyền sở hữu (Giảng viên sửa quiz người khác, hoặc Học viên xem bài thi người khác) | Kiểm tra lại quyền đăng nhập hoặc từ chối truy cập. |
| `QUIZ_NOT_FOUND` | **`404`** | `https://api.lms.com/errors/quiz-not-found` | Không tìm thấy mã bài thi Quiz trong hệ thống theo `quizId` chỉ định | Kiểm tra lại tính chính xác của mã `quizId`. |
| `QUESTION_NOT_FOUND` | **`404`** | `https://api.lms.com/errors/question-not-found` | Không tìm thấy câu hỏi trong ngân hàng câu hỏi theo `questionId` chỉ định | Kiểm tra lại mã câu hỏi hoặc làm mới danh sách ngân hàng câu hỏi. |
| `ATTEMPT_NOT_FOUND` | **`404`** | `https://api.lms.com/errors/attempt-not-found` | Không tìm thấy phiên làm bài thi tương ứng với `attemptId` yêu cầu | Kiểm tra lại mã phiên thi hoặc lịch sử các lượt thi của học viên. |
| `ACTIVE_ATTEMPT_EXISTS` | **`409`** | `https://api.lms.com/errors/active-attempt-exists` | Học viên đang có một phiên thi khác ở trạng thái `IN_PROGRESS` cho cùng bài Quiz (vi phạm partial unique index `uq_quiz_attempts_active_student`) | Trình duyệt Client khôi phục phiên thi cũ (Session Recovery) thay vì tạo phiên mới. |
| `ATTEMPT_ALREADY_SUBMITTED` | **`409`** | `https://api.lms.com/errors/attempt-already-submitted` | Phiên làm bài đã được nộp và chấm điểm trước đó (`GRADED` hoặc `TIMED_OUT`) nhưng client gửi payload nộp bài xung đột | Dừng việc nộp lại, điều hướng học viên sang trang xem kết quả chi tiết. |
| `QUIZ_NOT_PUBLISHED` | **`422`** | `https://api.lms.com/errors/quiz-not-published` | Bài thi đang ở trạng thái `DRAFT`, học viên không thể bấm bắt đầu làm bài | Chờ Giảng viên hoàn tất biên soạn và xuất bản bài thi. |
| `MAX_RETAKES_REACHED` | **`422`** | `https://api.lms.com/errors/max-retakes-reached` | Học viên đã dùng hết số lượt làm bài tối đa được cấu hình trong `max_retakes` theo quy tắc `BR-QUIZ-03` | Khóa nút làm lại, học viên chỉ được quyền xem lại lịch sử các lượt thi trước. |
| `QUIZ_FROZEN` | **`422`** | `https://api.lms.com/errors/quiz-frozen` | Không thể chỉnh sửa hoặc xóa câu hỏi / bài thi đã xuất bản hoặc đã có ít nhất một lượt thi (quy tắc đóng băng đề thi `BR-QUIZ-05`) | Giảng viên phải tạo bản sao mới (Clone Quiz) nếu muốn thay đổi cấu trúc đề thi. |
| `ATTEMPT_EXPIRED` | **`422`** | `https://api.lms.com/errors/attempt-expired` | Thời gian làm bài đã hết vượt quá dung sai Grace Period 15 giây cho phép (`BR-QUIZ-01`) | Hệ thống từ chối nộp chủ động; kích hoạt cơ chế thu bài tự động `POST /auto-submit`. |
| `INVALID_ANSWER_SELECTION` | **`422`** | `https://api.lms.com/errors/invalid-answer-selection` | Phương án trả lời gửi lên không thuộc danh mục đáp án hợp lệ của câu hỏi trong đề thi (Edge Case 3) | Kiểm tra lại mã `answerId` gửi lên, ngăn chặn hành vi can thiệp trái phép payload. |
| `INVALID_QUIZ_CONFIGURATION` | **`422`** | `https://api.lms.com/errors/invalid-quiz-config` | Cấu hình bài thi không hợp lệ theo `BR-QUIZ-06` (điểm đạt ngoài khoảng 0-100%, câu hỏi thiếu đáp án đúng, hoặc quiz chưa có câu hỏi nào) | Giảng viên kiểm tra lại số lượng câu hỏi và đáp án đúng trước khi lưu hoặc xuất bản. |
| `RATE_LIMIT_EXCEEDED` | **`429`** | `https://api.lms.com/errors/rate-limit-exceeded` | Học viên gửi quá nhiều yêu cầu bắt đầu bài thi hoặc nộp bài trong khoảng thời gian ngắn | Tạm dừng thao tác và thử lại sau số giây được chỉ định trong header `Retry-After`. |
| `ENROLLMENT_SERVICE_UNAVAILABLE` | **`503`** | `https://api.lms.com/errors/enrollment-service-unavailable` | Lỗi kết nối hoặc timeout khi gọi OpenFeign sang Enrollment Service (triết lý Fail-Closed) | Thử lại sau ít phút hoặc liên hệ quản trị viên kiểm tra sức khỏe cụm dịch vụ ghi danh. |
| `CIRCUIT_BREAKER_OPEN` | **`503`** | `https://api.lms.com/errors/circuit-breaker-open` | Circuit Breaker của Resilience4j đang mở, ngắt kết nối tạm thời để bảo vệ hệ thống chống sập dây chuyền | Hệ thống đang tự động cách ly lỗi, tự động thử lại ở trạng thái Half-Open sau 10 giây. |
