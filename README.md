# BrainZone LMS — Assessment Service

[![Java 21](https://img.shields.io/badge/Java-21%20LTS-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.4-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2023.0.3-blue.svg)](https://spring.io/projects/spring-cloud)
[![Virtual Threads](https://img.shields.io/badge/Loom-Virtual%20Threads-blueviolet.svg)](https://openjdk.org/projects/loom/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-blue.svg)](https://www.postgresql.org/)
[![Flyway](https://img.shields.io/badge/Flyway-Database%20Migration-red.svg)](https://flywaydb.org/)
[![Docker](https://img.shields.io/badge/Docker-Ready-2496ED.svg)](https://www.docker.com/)

---

## 1. Giới Thiệu Chung (Overview)

**Assessment Service** là dịch vụ đảm nhiệm toàn bộ quy trình khảo sát năng lực và thi trắc nghiệm trực tuyến trong nền tảng học tập **BrainZone LMS**.

Dịch vụ được thiết kế chuyên biệt để phục vụ hàng chục nghìn lượt nộp bài đồng thời, hỗ trợ giảng viên xây dựng ngân hàng câu hỏi, thiết lập đề thi thông minh, kiểm soát thời gian làm bài chính xác ở phía máy chủ và chấm điểm tự động tức thì.

### Thông số dịch vụ:
- **Tên dịch vụ:** `assessment-service`
- **Cổng dịch vụ mặc định:** `8084`
- **Cơ sở dữ liệu:** PostgreSQL (`assessment_db`)
- **Tích hợp liên dịch vụ:** Giao tiếp đồng bộ qua OpenFeign tới `enrollment-service` (Port `8083`) để xác thực quyền truy cập bài thi của học viên.

---

## 2. Tính Năng Nổi Bật & Quy Tắc Nghiệp Vụ (Key Features & Business Logic)

### 2.1. Động Cơ Thi Trắc Nghiệm Thông Minh (Smart Quiz Engine)
* **Quản trị ngân hàng câu hỏi (Question Bank):** Hỗ trợ lưu trữ, phân loại câu hỏi theo chủ đề, mức độ khó và thang điểm linh hoạt.
* **Cấu hình đề thi đa dạng:** Cho phép thiết lập thời lượng làm bài, điểm chuẩn đạt (Passing Score), tỷ lệ câu hỏi lấy từ ngân hàng, và số lần học viên được phép thi lại (`maxRetakes`).

### 2.2. Kiểm Soát Thời Gian Chuẩn Phía Máy Chủ (Server-authoritative Timer)
* Thời gian bắt đầu và kết thúc của mỗi phiên làm bài được lưu trữ và kiểm soát độc lập tại máy chủ nhằm loại bỏ hoàn toàn tình trạng tua ngược đồng hồ của trình duyệt/thiết bị người dùng.
* **Tự động thu bài khi hết giờ:** Khi thời gian làm bài đếm ngược về 0, hệ thống tự động khóa phiên làm bài, thu thập các câu trả lời hiện tại và kích hoạt chấm điểm ngay lập tức.

### 2.3. Cơ Chế Chống Gian Lận (Anti-Cheat & Zero Data Leakage)
* **Xáo trộn ngẫu nhiên (Randomized Shuffle):** Mỗi lượt làm bài của từng học viên sẽ có thứ tự câu hỏi và thứ tự đáp án (A, B, C, D) được xáo trộn ngẫu nhiên.
* **Bảo mật đề thi tuyệt đối (Zero Data Leakage):** Trong suốt quá trình học viên đang làm bài, API phản hồi chỉ cung cấp nội dung câu hỏi và các lựa chọn trả lời, **tuyệt đối không gửi kèm trường đáp án đúng (`is_correct`)**. Đáp án chi tiết và giải thích chỉ được công bố sau khi học viên đã nộp bài thành công.

### 2.4. Tự Động Chấm Điểm & Chính Sách Thi Lại (Auto-Grading & Retake Policy)
* **Chấm điểm tức thì:** Hệ thống so khớp câu trả lời của học viên với bộ đáp án chuẩn ngay khi nộp bài để tính toán tổng điểm và tỷ lệ phần trăm đạt.
* **Tiêu chuẩn đạt (Passing Grade):** Mặc định học viên cần đạt tối thiểu $\ge 70\%$ điểm số để hoàn thành bài Quiz.
* **Bảo toàn điểm cao nhất (Best Score):** Nếu học viên làm bài nhiều lần, hệ thống lưu vết toàn bộ lịch sử các lần thi nhưng sẽ tự động ghi nhận điểm cao nhất vào kết quả tiến độ chung của khóa học.

---

## 3. Kiến Trúc Kỹ Thuật (Architecture & Tech Stack)

Dịch vụ áp dụng các tiêu chuẩn công nghệ hiện đại nhằm tối ưu hóa thông lượng và độ tin cậy:

* **Java 21 LTS & Virtual Threads (Project Loom):** Kích hoạt cơ chế luồng ảo (`spring.threads.virtual.enabled: true`) giúp xử lý đồng thời hàng nghìn kết nối I/O nộp bài trắc nghiệm với mức chiếm dụng bộ nhớ RAM tối thiểu.
* **Spring Boot 3.3.4 & Spring Cloud OpenFeign:** Xây dựng RESTful API chuẩn mực, hỗ trợ gọi liên dịch vụ an toàn và tường minh.
* **PostgreSQL 16 & Flyway:** Quản lý vòng đời lược đồ cơ sở dữ liệu qua các script di chuyển cấu trúc bảng phiên bản hóa, đảm bảo tính nhất quán trên mọi môi trường triển khai.
* **HikariCP Connection Pool:** Cấu hình kích thước pool tối ưu (`maximum-pool-size: 20`) nhằm ngăn chặn tình trạng cạn kiệt tài nguyên kết nối cơ sở dữ liệu khi chịu tải cao.
* **Tối Ưu Garbage Collection (ZGC):** Container chạy trên nền **Eclipse Temurin 21** với cờ `-XX:+UseZGC` giúp giảm thiểu độ trễ dừng ứng dụng (Stop-The-World) xuống dưới mức millisecond.
* **Transactional Outbox Pattern:** Chuẩn bị sẵn bảng ghi sự kiện Outbox (`outbox_events`) hỗ trợ phát tán sự kiện hoàn thành bài thi sang các dịch vụ khác thông qua Message Broker trong tương lai.

---

## 4. Cấu Trúc Thư Mục (Project Structure)

```text
assessment-service/
├── .github/
│   └── workflows/
│       └── ci.yml                        # Quy trình tích hợp liên tục (CI)
├── src/
│   ├── main/
│   │   ├── java/com/brainzone/assessment/
│   │   │   ├── client/                   # Giao tiếp liên dịch vụ qua OpenFeign (EnrollmentClient)
│   │   │   ├── controller/               # Bộ điều khiển REST API (AssessmentPingController, ...)
│   │   │   ├── dto/response/             # DTO trả về kết quả
│   │   │   ├── entity/                   # Các thực thể JPA (Quiz, Question, Answer, QuizAttempt, ...)
│   │   │   ├── enums/                    # Các tập giá trị chuẩn (AttemptStatus, QuestionType, ...)
│   │   │   └── AssessmentServiceApplication.java # Điểm khởi chạy ứng dụng Spring Boot
│   │   └── resources/
│   │       ├── db/migration/             # Bản di chuyển cơ sở dữ liệu Flyway (V1__init_assessment_schema.sql)
│   │       └── application.yml           # Cấu hình tham số dịch vụ
│   └── test/                             # Bộ kiểm thử đơn vị và tích hợp
├── Dockerfile                            # Tệp đóng gói Docker nhiều giai đoạn (Multi-stage)
├── pom.xml                               # Quản lý thư viện phụ thuộc Maven
└── README.md
```

---

## 5. Mô Hình Dữ Liệu Cốt Lõi (Core Data Model)

Hệ thống quản lý dữ liệu thông qua các bảng quan hệ chặt chẽ:

* **`question_banks`:** Ngân hàng đề thi theo từng bộ môn hoặc chủ đề đào tạo.
* **`questions`:** Danh mục câu hỏi trắc nghiệm kèm mô tả, mức độ khó và điểm số.
* **`answers`:** Các lựa chọn trả lời tương ứng với từng câu hỏi.
* **`quizzes`:** Đề thi chính thức kèm quy định về thời gian làm bài, điểm chuẩn đạt và số lần thi lại.
* **`quiz_questions`:** Ánh xạ câu hỏi vào đề thi kèm thứ tự hiển thị.
* **`quiz_attempts`:** Phiên làm bài cụ thể của học viên, lưu trữ thời gian bắt đầu, thời gian kết thúc, tổng điểm và trạng thái nộp bài.
* **`student_answers`:** Lựa chọn cụ thể của học viên cho từng câu hỏi trong mỗi phiên thi.
* **`outbox_events`:** Lưu vết sự kiện phục vụ mô hình kiến trúc hướng sự kiện (Event-Driven).

---

## 6. Danh Mục API Chính (API Endpoints)

| Phương Thức | Đường Dẫn | Chức Năng | Đối Tượng Sử Dụng |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/assessments/ping` | Kiểm tra tình trạng hoạt động của service và xác minh kết nối đến Enrollment Service | Giám sát / Khách |
| `GET` | `/actuator/health` | Kiểm tra độ sẵn sàng của ứng dụng và kết nối cơ sở dữ liệu | Vận hành hệ thống |
| `GET` | `/actuator/prometheus` | Cung cấp số liệu đo lường hiệu năng phục vụ giám sát Prometheus/Grafana | Vận hành hệ thống |

---

## 7. Cấu Hình & Biến Môi Trường (Environment Variables)

Hệ thống hỗ trợ cấu hình linh hoạt thông qua [application.yml](src/main/resources/application.yml) hoặc ghi đè bằng các biến môi trường:

| Tên Biến | Giá Trị Mặc Định | Mô Tả |
| :--- | :--- | :--- |
| `SERVER_PORT` | `8084` | Cổng HTTP lắng nghe của dịch vụ |
| `DB_HOST` | `localhost` | Địa chỉ máy chủ PostgreSQL |
| `DB_PORT` | `5432` | Cổng kết nối PostgreSQL |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://localhost:5432/assessment_db` | Chuỗi kết nối JDBC tới cơ sở dữ liệu |
| `DB_USER` | `postgres` | Tài khoản đăng nhập cơ sở dữ liệu |
| `DB_PASSWORD` | `postgres` | Mật khẩu truy cập cơ sở dữ liệu |
| `ENROLLMENT_SERVICE_URL` | `http://localhost:8083` | Địa chỉ mạng kết nối sang Enrollment Service |

---

## 8. Hướng Dẫn Cài Đặt & Khởi Chạy (Getting Started)

### 8.1. Yêu Cầu Môi Trường
- **Java Development Kit (JDK):** Java 21 LTS trở lên.
- **Apache Maven:** 3.9+ (hoặc sử dụng wrapper `mvnw` có sẵn trong mã nguồn).
- **PostgreSQL:** 16+ với cơ sở dữ liệu đã tạo sẵn tên `assessment_db`.

### 8.2. Khởi Chạy Trực Tiếp
```bash
# 1. Điều hướng vào thư mục dự án
cd D:\BrainZone\assessment-service

# 2. Biên dịch mã nguồn và tải dependencies
./mvnw clean compile

# 3. Khởi chạy ứng dụng
./mvnw spring-boot:run
```

Kiểm tra trạng thái hoạt động:
```bash
curl http://localhost:8084/api/v1/assessments/ping
```

### 8.3. Khởi Chạy Bằng Docker
Dịch vụ được cấu hình build Docker nhiều giai đoạn, giúp tạo image kích thước nhẹ và an toàn:
```bash
# 1. Xây dựng Docker Image
docker build -t brainzone/assessment-service:latest .

# 2. Khởi chạy Container
docker run -d \
  --name assessment-service \
  -p 8084:8084 \
  -e DB_HOST=host.docker.internal \
  -e DB_USER=postgres \
  -e DB_PASSWORD=postgres \
  -e ENROLLMENT_SERVICE_URL=http://host.docker.internal:8083 \
  brainzone/assessment-service:latest
```

### 8.4. Kiểm Thử Hệ Thống (Testing)
```bash
./mvnw clean test
```

---

## 9. Tích Hợp Liên Tục (CI/CD)

Quy trình kiểm thử tự động được thiết lập thông qua GitHub Actions (`.github/workflows/ci.yml`):
- Tự động kích hoạt khi có commit mới được đưa lên nhánh `main` hoặc `develop`.
- Thiết lập môi trường Java 21 Temurin.
- Tự động kiểm tra cú pháp, biên dịch mã nguồn và đóng gói sản phẩm.
