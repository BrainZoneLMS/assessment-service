-- ============================================================================
-- Flyway Database Migration: V1__init_assessment_schema.sql
-- Service  : Assessment Service (DES-SRV-05)
-- Database : assessment_db (PostgreSQL 16+)
-- Reference: DES-SRV-05_Assessment_Service.dbml & DES-SRV-05_Assessment_Service.md
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ============================================================================
-- 1. NGÂN HÀNG CÂU HỎI TRẮC NGHIỆM (UC-INS-05)
-- ============================================================================
CREATE TABLE question_banks (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    instructor_id UUID NOT NULL,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE question_banks IS 'Ngân hàng câu hỏi trắc nghiệm của Giảng viên (UC-INS-05)';
COMMENT ON COLUMN question_banks.id IS 'Khóa chính UUID định danh ngân hàng câu hỏi';
COMMENT ON COLUMN question_banks.instructor_id IS 'Logical FK -> auth_db.users (Giảng viên sở hữu)';
COMMENT ON COLUMN question_banks.name IS 'Tên ngân hàng câu hỏi';
COMMENT ON COLUMN question_banks.description IS 'Mô tả chi tiết phạm vi kiến thức';
COMMENT ON COLUMN question_banks.is_deleted IS 'Cờ xóa mềm (Soft delete) bảo toàn toàn vẹn dữ liệu';
COMMENT ON COLUMN question_banks.created_at IS 'Thời điểm khởi tạo ngân hàng câu hỏi';
COMMENT ON COLUMN question_banks.updated_at IS 'Thời điểm cập nhật thông tin cuối cùng';

CREATE INDEX idx_question_banks_instructor ON question_banks (instructor_id);

-- ============================================================================
-- 2. CÂU HỎI TRẮC NGHIỆM ĐA ĐỊNH DẠNG
-- ============================================================================
CREATE TABLE questions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    bank_id UUID NOT NULL,
    question_text TEXT NOT NULL,
    question_type VARCHAR(20) NOT NULL DEFAULT 'SINGLE_CHOICE',
    explanation TEXT,
    default_points NUMERIC(5, 2) NOT NULL DEFAULT 1.00,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_questions_bank FOREIGN KEY (bank_id) 
        REFERENCES question_banks(id) ON DELETE CASCADE,
    CONSTRAINT chk_questions_type CHECK (question_type IN ('SINGLE_CHOICE', 'MULTIPLE_CHOICE', 'TRUE_FALSE')),
    CONSTRAINT chk_questions_default_points CHECK (default_points > 0.00)
);

COMMENT ON TABLE questions IS 'Nội dung câu hỏi trắc nghiệm đa định dạng';
COMMENT ON COLUMN questions.id IS 'Khóa chính UUID định danh câu hỏi';
COMMENT ON COLUMN questions.bank_id IS 'Khóa ngoại tham chiếu question_banks.id (CASCADE)';
COMMENT ON COLUMN questions.question_text IS 'Nội dung câu hỏi (hỗ trợ Markdown)';
COMMENT ON COLUMN questions.question_type IS 'Loại câu hỏi: SINGLE_CHOICE, MULTIPLE_CHOICE, TRUE_FALSE';
COMMENT ON COLUMN questions.explanation IS 'Giải thích chi tiết đáp án (chỉ hiển thị sau khi nộp bài)';
COMMENT ON COLUMN questions.default_points IS 'Điểm số mặc định (> 0.00, mặc định 1.00)';
COMMENT ON COLUMN questions.is_deleted IS 'Cờ xóa mềm (Soft delete) phục vụ tra cứu lịch sử thi cũ';
COMMENT ON COLUMN questions.created_at IS 'Thời điểm tạo câu hỏi';
COMMENT ON COLUMN questions.updated_at IS 'Thời điểm cập nhật câu hỏi';

CREATE INDEX idx_questions_bank_id ON questions (bank_id);

-- ============================================================================
-- 3. PHƯƠNG ÁN TRẢ LỜI (Zero Data Leakage Security - BR-QUIZ-07)
-- ============================================================================
CREATE TABLE answers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id UUID NOT NULL,
    answer_text TEXT NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_answers_question FOREIGN KEY (question_id) 
        REFERENCES questions(id) ON DELETE CASCADE,
    CONSTRAINT chk_answers_display_order CHECK (display_order >= 0)
);

COMMENT ON TABLE answers IS 'Phương án trả lời (Zero Data Leakage Security)';
COMMENT ON COLUMN answers.id IS 'Khóa chính UUID định danh phương án trả lời';
COMMENT ON COLUMN answers.question_id IS 'Khóa ngoại tham chiếu questions.id (CASCADE)';
COMMENT ON COLUMN answers.answer_text IS 'Nội dung phương án trả lời';
COMMENT ON COLUMN answers.is_correct IS 'Bảo mật tuyệt đối: ẩn hoàn toàn ở DTO khi đang thi (BR-QUIZ-07)';
COMMENT ON COLUMN answers.display_order IS 'Thứ tự hiển thị gốc của giảng viên (xáo trộn bởi Fisher-Yates)';
COMMENT ON COLUMN answers.created_at IS 'Thời điểm tạo phương án';
COMMENT ON COLUMN answers.updated_at IS 'Thời điểm cập nhật phương án';

CREATE INDEX idx_answers_question_id ON answers (question_id);

-- ============================================================================
-- 4. CẤU HÌNH BÀI THI QUIZ THEO CHƯƠNG (UC-INS-06)
-- ============================================================================
CREATE TABLE quizzes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    course_id UUID NOT NULL,
    chapter_id UUID NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    duration_minutes INTEGER NOT NULL DEFAULT 15,
    passing_score_percent NUMERIC(5, 2) NOT NULL DEFAULT 70.00,
    max_retakes INTEGER NOT NULL DEFAULT 3,
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_quizzes_duration CHECK (duration_minutes > 0),
    CONSTRAINT chk_quizzes_passing_score CHECK (passing_score_percent >= 0.00 AND passing_score_percent <= 100.00),
    CONSTRAINT chk_quizzes_max_retakes CHECK (max_retakes >= 0),
    CONSTRAINT chk_quizzes_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'ARCHIVED'))
);

COMMENT ON TABLE quizzes IS 'Cấu hình đề thi trắc nghiệm theo chương mục (UC-INS-06)';
COMMENT ON COLUMN quizzes.id IS 'Khóa chính UUID định danh bài kiểm tra Quiz';
COMMENT ON COLUMN quizzes.course_id IS 'Logical FK -> course_db.courses';
COMMENT ON COLUMN quizzes.chapter_id IS 'Logical FK -> course_db.chapters';
COMMENT ON COLUMN quizzes.title IS 'Tiêu đề bài kiểm tra trắc nghiệm';
COMMENT ON COLUMN quizzes.description IS 'Hướng dẫn hoặc lưu ý trước khi làm bài';
COMMENT ON COLUMN quizzes.duration_minutes IS 'Thời gian làm bài tính bằng phút (> 0, mặc định 15)';
COMMENT ON COLUMN quizzes.passing_score_percent IS 'Ngưỡng điểm đạt chuẩn (0.00 đến 100.00, mặc định 70.00%)';
COMMENT ON COLUMN quizzes.max_retakes IS 'Số lượt làm lại tối đa (0 = không giới hạn, mặc định 3)';
COMMENT ON COLUMN quizzes.status IS 'Trạng thái: DRAFT, PUBLISHED, ARCHIVED';
COMMENT ON COLUMN quizzes.created_at IS 'Thời điểm tạo bài quiz';
COMMENT ON COLUMN quizzes.updated_at IS 'Thời điểm cập nhật bài quiz';

CREATE INDEX idx_quizzes_course_chapter ON quizzes (course_id, chapter_id);
CREATE INDEX idx_quizzes_chapter_id ON quizzes (chapter_id);

-- ============================================================================
-- 5. CẤU TRÚC ĐỀ THI & TRỌNG SỐ ĐIỂM
-- ============================================================================
CREATE TABLE quiz_questions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    quiz_id UUID NOT NULL,
    question_id UUID NOT NULL,
    question_order INTEGER NOT NULL DEFAULT 1,
    points NUMERIC(5, 2) NOT NULL DEFAULT 1.00,

    CONSTRAINT fk_quiz_questions_quiz FOREIGN KEY (quiz_id) 
        REFERENCES quizzes(id) ON DELETE CASCADE,
    CONSTRAINT fk_quiz_questions_question FOREIGN KEY (question_id) 
        REFERENCES questions(id) ON DELETE RESTRICT,
    CONSTRAINT uk_quiz_questions_quiz_question UNIQUE (quiz_id, question_id),
    CONSTRAINT chk_quiz_questions_order CHECK (question_order >= 1),
    CONSTRAINT chk_quiz_questions_points CHECK (points > 0.00)
);

COMMENT ON TABLE quiz_questions IS 'Bảng liên kết cấu trúc đề thi & trọng số điểm (Chặn xóa câu hỏi khi đang dùng)';
COMMENT ON COLUMN quiz_questions.id IS 'Khóa chính UUID bảng liên kết';
COMMENT ON COLUMN quiz_questions.quiz_id IS 'Khóa ngoại tham chiếu quizzes.id (CASCADE)';
COMMENT ON COLUMN quiz_questions.question_id IS 'Khóa ngoại tham chiếu questions.id (ON DELETE RESTRICT)';
COMMENT ON COLUMN quiz_questions.question_order IS 'Thứ tự câu hỏi trong đề gốc (>= 1)';
COMMENT ON COLUMN quiz_questions.points IS 'Trọng số điểm của câu hỏi này trong đề (> 0.00, mặc định 1.00)';

CREATE INDEX idx_quiz_questions_quiz ON quiz_questions (quiz_id);
CREATE INDEX idx_quiz_questions_question_id ON quiz_questions (question_id);

-- ============================================================================
-- 6. PHIÊN LÀM BÀI (Server-Authoritative Countdown - UC-STU-07..08)
-- ============================================================================
CREATE TABLE quiz_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    quiz_id UUID NOT NULL,
    student_id UUID NOT NULL,
    attempt_number INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL DEFAULT 'IN_PROGRESS',
    shuffled_question_ids JSONB,
    version INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    submitted_at TIMESTAMPTZ,
    total_score NUMERIC(5, 2),
    max_score NUMERIC(5, 2),
    score_percent NUMERIC(5, 2),
    passed BOOLEAN,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_quiz_attempts_quiz FOREIGN KEY (quiz_id) 
        REFERENCES quizzes(id) ON DELETE CASCADE,
    CONSTRAINT chk_quiz_attempts_number CHECK (attempt_number >= 1),
    CONSTRAINT chk_quiz_attempts_status CHECK (status IN ('IN_PROGRESS', 'SUBMITTED', 'TIMED_OUT', 'GRADED')),
    CONSTRAINT chk_quiz_attempts_score_percent CHECK (score_percent IS NULL OR (score_percent >= 0.00 AND score_percent <= 100.00)),
    CONSTRAINT chk_quiz_attempts_total_score CHECK (total_score IS NULL OR total_score >= 0.00),
    CONSTRAINT chk_quiz_attempts_max_score CHECK (max_score IS NULL OR max_score >= 0.00)
);

COMMENT ON TABLE quiz_attempts IS 'Phiên làm bài & Đếm ngược Server-Authoritative (UC-STU-07..08)';
COMMENT ON COLUMN quiz_attempts.id IS 'Khóa chính UUID định danh phiên làm bài';
COMMENT ON COLUMN quiz_attempts.quiz_id IS 'Khóa ngoại tham chiếu quizzes.id (CASCADE)';
COMMENT ON COLUMN quiz_attempts.student_id IS 'Logical FK -> auth_db.users (Học viên làm bài)';
COMMENT ON COLUMN quiz_attempts.attempt_number IS 'Lượt thi thứ N của học viên (>= 1)';
COMMENT ON COLUMN quiz_attempts.status IS 'Trạng thái: IN_PROGRESS, SUBMITTED, TIMED_OUT, GRADED';
COMMENT ON COLUMN quiz_attempts.shuffled_question_ids IS 'Mảng JSONB UUID thứ tự câu hỏi đã xáo trộn Fisher-Yates cố định cho phiên (BR-QUIZ-04)';
COMMENT ON COLUMN quiz_attempts.version IS 'Khóa lạc quan (Optimistic Locking @Version) chống xung đột đồng thời';
COMMENT ON COLUMN quiz_attempts.started_at IS 'Thời điểm bắt đầu tính giờ làm bài';
COMMENT ON COLUMN quiz_attempts.expires_at IS 'Thời điểm khóa cứng hết giờ do server ấn định (BR-QUIZ-01)';
COMMENT ON COLUMN quiz_attempts.submitted_at IS 'Thời điểm nộp bài hoặc bị server tự động thu bài';
COMMENT ON COLUMN quiz_attempts.total_score IS 'Điểm đạt được sau khi chấm';
COMMENT ON COLUMN quiz_attempts.max_score IS 'Tổng điểm tối đa của đề thi';
COMMENT ON COLUMN quiz_attempts.score_percent IS 'Tỷ lệ % điểm đạt (0.00 đến 100.00)';
COMMENT ON COLUMN quiz_attempts.passed IS 'Đạt chuẩn hoàn thành >= 70% (BR-QUIZ-02)';
COMMENT ON COLUMN quiz_attempts.created_at IS 'Thời điểm tạo bản ghi phiên làm bài';
COMMENT ON COLUMN quiz_attempts.updated_at IS 'Thời điểm cập nhật phiên làm bài';

CREATE INDEX idx_quiz_attempts_student_quiz ON quiz_attempts (student_id, quiz_id);
CREATE INDEX idx_quiz_attempts_quiz ON quiz_attempts (quiz_id);
CREATE INDEX idx_quiz_attempts_student_best ON quiz_attempts (student_id, quiz_id, score_percent DESC);
CREATE INDEX idx_quiz_attempts_timeout_sweeper ON quiz_attempts (expires_at) WHERE status = 'IN_PROGRESS';
-- Partial Unique Index: Ép duy nhất 01 phiên thi hoạt động tại một thời điểm (Single Active Attempt Enforcement)
CREATE UNIQUE INDEX uq_quiz_attempts_active_student ON quiz_attempts (student_id, quiz_id) WHERE status = 'IN_PROGRESS';

-- ============================================================================
-- 7. CHI TIẾT ĐÁP ÁN & ĐIỂM SỐ TỪNG CÂU
-- ============================================================================
CREATE TABLE student_answers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    attempt_id UUID NOT NULL,
    question_id UUID NOT NULL,
    selected_answer_ids JSONB NOT NULL DEFAULT '[]'::jsonb,
    is_correct BOOLEAN,
    score_earned NUMERIC(5, 2),
    answered_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_student_answers_attempt FOREIGN KEY (attempt_id) 
        REFERENCES quiz_attempts(id) ON DELETE CASCADE,
    CONSTRAINT fk_student_answers_question FOREIGN KEY (question_id) 
        REFERENCES questions(id) ON DELETE RESTRICT,
    CONSTRAINT uk_student_answers_attempt_question UNIQUE (attempt_id, question_id),
    CONSTRAINT chk_student_answers_score_earned CHECK (score_earned IS NULL OR score_earned >= 0.00)
);

COMMENT ON TABLE student_answers IS 'Chi tiết phương án chọn & Điểm số từng câu của học viên';
COMMENT ON COLUMN student_answers.id IS 'Khóa chính UUID định danh câu trả lời';
COMMENT ON COLUMN student_answers.attempt_id IS 'Khóa ngoại tham chiếu quiz_attempts.id (CASCADE)';
COMMENT ON COLUMN student_answers.question_id IS 'Khóa ngoại tham chiếu questions.id (RESTRICT)';
COMMENT ON COLUMN student_answers.selected_answer_ids IS 'Mảng JSONB UUID các phương án học viên đã chọn';
COMMENT ON COLUMN student_answers.is_correct IS 'NULL khi đang thi (Bảo mật Zero Data Leakage), true/false sau khi nộp';
COMMENT ON COLUMN student_answers.score_earned IS 'Điểm đạt được của câu hỏi sau chấm (>= 0.00)';
COMMENT ON COLUMN student_answers.answered_at IS 'Thời điểm ghi nhận/cập nhật đáp án';

CREATE INDEX idx_student_answers_attempt ON student_answers (attempt_id);
CREATE INDEX idx_student_answers_analytics ON student_answers (question_id, is_correct);

-- ============================================================================
-- 8. TRANSACTIONAL OUTBOX (ADR-002)
-- ============================================================================
CREATE TABLE outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(50) NOT NULL DEFAULT 'QUIZ_ATTEMPT',
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(100) NOT NULL DEFAULT 'QUIZ_SUBMITTED',
    payload JSONB NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    retry_count INTEGER NOT NULL DEFAULT 0,
    last_error TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMPTZ,

    CONSTRAINT chk_outbox_events_status CHECK (status IN ('PENDING', 'PROCESSING', 'SENT', 'FAILED')),
    CONSTRAINT chk_outbox_events_retry_count CHECK (retry_count >= 0)
);

COMMENT ON TABLE outbox_events IS 'Transactional Outbox Pattern cho sự kiện nộp bài thi (ADR-002)';
COMMENT ON COLUMN outbox_events.id IS 'Khóa chính UUID định danh sự kiện outbox';
COMMENT ON COLUMN outbox_events.aggregate_type IS 'Loại aggregate: QUIZ_ATTEMPT';
COMMENT ON COLUMN outbox_events.aggregate_id IS 'Mã định danh aggregate: attempt_id phát sinh sự kiện';
COMMENT ON COLUMN outbox_events.event_type IS 'Tên sự kiện domain: QUIZ_SUBMITTED (RabbitMQ)';
COMMENT ON COLUMN outbox_events.payload IS 'Message Envelope chuẩn 7 trường per ADR-001';
COMMENT ON COLUMN outbox_events.status IS 'Trạng thái: PENDING, PROCESSING, SENT, FAILED';
COMMENT ON COLUMN outbox_events.retry_count IS 'Số lần thử lại xuất bản RabbitMQ chống Poison Message';
COMMENT ON COLUMN outbox_events.last_error IS 'Chi tiết lỗi ngoại lệ gửi gần nhất';
COMMENT ON COLUMN outbox_events.created_at IS 'Thời điểm phát sinh sự kiện';
COMMENT ON COLUMN outbox_events.processed_at IS 'Thời điểm publish thành công sang RabbitMQ';

CREATE INDEX idx_outbox_events_status_created ON outbox_events (status, created_at);
-- Partial Index: Tối ưu cho Outbox Poller quét các sự kiện PENDING
CREATE INDEX idx_outbox_events_pending ON outbox_events (created_at) 
    WHERE status = 'PENDING';
