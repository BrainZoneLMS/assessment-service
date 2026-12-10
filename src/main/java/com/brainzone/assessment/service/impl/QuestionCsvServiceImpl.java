package com.brainzone.assessment.service.impl;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.brainzone.assessment.dto.request.CreateAnswerRequest;
import com.brainzone.assessment.dto.request.CreateQuestionRequest;
import com.brainzone.assessment.dto.response.CsvQuestionUploadResponse;
import com.brainzone.assessment.dto.response.CsvQuestionUploadResponse.CsvOptionItem;
import com.brainzone.assessment.dto.response.CsvQuestionUploadResponse.CsvQuestionItem;
import com.brainzone.assessment.dto.response.CsvQuestionUploadResponse.CsvRowError;
import com.brainzone.assessment.dto.response.QuestionResponse;
import com.brainzone.assessment.enums.QuestionType;
import com.brainzone.assessment.exception.AssessmentException;
import com.brainzone.assessment.service.QuestionCsvService;
import com.brainzone.assessment.service.QuestionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuestionCsvServiceImpl implements QuestionCsvService {

    private static final BigDecimal MIN_POINTS = new BigDecimal("0.25");
    private static final BigDecimal DEFAULT_POINTS = new BigDecimal("1.0");
    private static final String INVALID_CSV_CODE = "INVALID_CSV_FILE";

    private final QuestionService questionService;

    @Override
    public CsvQuestionUploadResponse uploadQuestionsCsv(UUID instructorId, MultipartFile file, UUID bankId) {
        validateUploadedFile(file);

        String rawContent = readUtf8Content(file);
        List<String> rawLines = splitCsvLines(rawContent);
        if (rawLines.size() < 2) {
            throw new AssessmentException(
                    INVALID_CSV_CODE,
                    HttpStatus.BAD_REQUEST,
                    "File CSV không hợp lệ",
                    "File CSV rỗng hoặc thiếu dòng dữ liệu câu hỏi.");
        }

        List<String> headers = parseCsvLine(rawLines.get(0)).stream()
                .map(h -> cleanStr(h).toLowerCase(Locale.ROOT))
                .toList();

        ColumnIndex cols = resolveColumns(headers);
        if (cols.content() == -1) {
            throw new AssessmentException(
                    INVALID_CSV_CODE,
                    HttpStatus.BAD_REQUEST,
                    "Thiếu cột bắt buộc",
                    "File CSV thiếu cột 'Nội Dung Câu Hỏi' (hoặc question_text / content).");
        }

        List<CsvQuestionItem> validQuestions = new ArrayList<>();
        List<CsvRowError> rowErrors = new ArrayList<>();
        int savedCount = 0;

        for (int i = 1; i < rawLines.size(); i++) {
            int rowNumber = i + 1;
            List<String> rowCols = parseCsvLine(rawLines.get(i));
            if (rowCols.isEmpty() || rowCols.stream().allMatch(String::isBlank)) {
                continue;
            }

            List<String> errors = new ArrayList<>();
            CsvQuestionItem item = parseRow(rowNumber, rowCols, cols, bankId, errors);
            if (!errors.isEmpty()) {
                rowErrors.add(CsvRowError.builder()
                        .rowNumber(rowNumber)
                        .messages(errors)
                        .build());
                continue;
            }

            if (bankId != null) {
                CreateQuestionRequest createReq = CreateQuestionRequest.builder()
                        .bankId(bankId)
                        .questionText(item.getQuestionText())
                        .questionType(item.getQuestionType())
                        .defaultPoints(item.getDefaultPoints())
                        .explanation(item.getExplanation())
                        .answers(item.getAnswers())
                        .build();
                QuestionResponse created = questionService.createQuestion(instructorId, createReq);
                item.setId(created.getId().toString());
                savedCount++;
            }

            validQuestions.add(item);
        }

        if (validQuestions.isEmpty()) {
            String firstError = rowErrors.isEmpty()
                    ? "Không tìm thấy câu hỏi hợp lệ trong file CSV."
                    : String.format("Dòng %d: %s", rowErrors.get(0).getRowNumber(),
                            String.join("; ", rowErrors.get(0).getMessages()));
            throw new AssessmentException(
                    INVALID_CSV_CODE,
                    HttpStatus.BAD_REQUEST,
                    "Dữ liệu CSV không hợp lệ",
                    firstError);
        }

        log.info("Instructor {} parsed CSV: total={}, valid={}, invalid={}, saved={}",
                instructorId, validQuestions.size() + rowErrors.size(), validQuestions.size(), rowErrors.size(), savedCount);

        return CsvQuestionUploadResponse.builder()
                .totalRows(validQuestions.size() + rowErrors.size())
                .validCount(validQuestions.size())
                .invalidCount(rowErrors.size())
                .savedCount(savedCount)
                .questions(validQuestions)
                .errors(rowErrors)
                .build();
    }

    private void validateUploadedFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AssessmentException(
                    INVALID_CSV_CODE,
                    HttpStatus.BAD_REQUEST,
                    "Thiếu file CSV",
                    "Vui lòng chọn file .csv có dữ liệu để tải lên.");
        }
        String fileName = file.getOriginalFilename();
        String contentType = file.getContentType();
        boolean hasCsvExt = fileName != null && fileName.toLowerCase(Locale.ROOT).endsWith(".csv");
        boolean hasCsvMime = contentType != null && (contentType.contains("csv") || contentType.equals("text/plain"));
        if (!hasCsvExt && !hasCsvMime) {
            throw new AssessmentException(
                    INVALID_CSV_CODE,
                    HttpStatus.BAD_REQUEST,
                    "Định dạng file không hỗ trợ",
                    "Chỉ hỗ trợ tải lên file định dạng .csv.");
        }
    }

    private String readUtf8Content(MultipartFile file) {
        try {
            return new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new AssessmentException(
                    INVALID_CSV_CODE,
                    HttpStatus.BAD_REQUEST,
                    "Không thể đọc file CSV",
                    "Không thể đọc nội dung file CSV tải lên.");
        }
    }

    private ColumnIndex resolveColumns(List<String> headers) {
        return new ColumnIndex(
                findCol(headers, List.of("module", "chương", "mã module", "học phần")),
                findCol(headers, List.of("loại câu hỏi", "question_type", "loại", "type")),
                findCol(headers, List.of("nội dung câu hỏi", "nội dung", "question_text", "question", "câu hỏi", "content")),
                findCol(headers, List.of("điểm số", "điểm", "point", "points", "default_points", "score")),
                findCol(headers, List.of("phương án a", "đáp án a", "option_a", "option a", "a")),
                findCol(headers, List.of("phương án b", "đáp án b", "option_b", "option b", "b")),
                findCol(headers, List.of("phương án c", "đáp án c", "option_c", "option c", "c")),
                findCol(headers, List.of("phương án d", "đáp án d", "option_d", "option d", "d")),
                findCol(headers, List.of("đáp án đúng", "correct_answer", "correct answer", "correct", "đáp án")),
                findCol(headers, List.of("giải thích chi tiết", "giải thích", "explanation", "explain")),
                findCol(headers, List.of("độ khó", "mức độ", "difficulty", "level"))
        );
    }

    private int findCol(List<String> headers, List<String> candidates) {
        for (int i = 0; i < headers.size(); i++) {
            String col = headers.get(i);
            if (candidates.stream().anyMatch(kw -> col.equals(kw.toLowerCase(Locale.ROOT)))) {
                return i;
            }
        }
        for (int i = 0; i < headers.size(); i++) {
            String col = headers.get(i);
            if (candidates.stream().anyMatch(kw -> kw.length() > 1 && col.contains(kw.toLowerCase(Locale.ROOT)))) {
                return i;
            }
        }
        return -1;
    }

    private CsvQuestionItem parseRow(
            int rowNumber,
            List<String> rowCols,
            ColumnIndex cols,
            UUID bankId,
            List<String> errors) {

        String moduleVal = getCell(rowCols, cols.module());
        if (moduleVal.isBlank()) {
            moduleVal = "Module 1";
        }

        String contentVal = getCell(rowCols, cols.content());
        if (contentVal.isBlank()) {
            errors.add("Nội dung câu hỏi không được để trống.");
        }

        QuestionType questionType = resolveQuestionType(getCell(rowCols, cols.type()));
        String uiType = switch (questionType) {
            case MULTIPLE_CHOICE -> "multiple";
            case TRUE_FALSE -> "boolean";
            case SINGLE_CHOICE -> "single";
        };

        BigDecimal pointsVal = parsePoints(getCell(rowCols, cols.points()), errors);
        String difficulty = resolveDifficulty(getCell(rowCols, cols.difficulty()));
        String explanationVal = getCell(rowCols, cols.explanation());

        Set<String> correctTokens = Arrays.stream(getCell(rowCols, cols.correct()).toUpperCase(Locale.ROOT).split("[,;|\\s]+"))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .collect(java.util.stream.Collectors.toSet());

        List<CsvOptionItem> options = buildOptions(rowCols, cols, questionType, correctTokens, errors);
        List<CreateAnswerRequest> answers = new ArrayList<>();
        for (int idx = 0; idx < options.size(); idx++) {
            CsvOptionItem opt = options.get(idx);
            answers.add(CreateAnswerRequest.builder()
                    .answerText(opt.getText())
                    .isCorrect(opt.isCorrect())
                    .displayOrder(idx + 1)
                    .build());
        }

        return CsvQuestionItem.builder()
                .id("QB-CSV-" + rowNumber)
                .bankId(bankId)
                .module(moduleVal)
                .type(uiType)
                .difficulty(difficulty)
                .points(pointsVal)
                .defaultPoints(pointsVal)
                .content(contentVal)
                .questionText(contentVal)
                .questionType(questionType)
                .options(options)
                .answers(answers)
                .explanation(explanationVal)
                .rowNumber(rowNumber)
                .isValid(errors.isEmpty())
                .build();
    }

    private List<CsvOptionItem> buildOptions(
            List<String> rowCols,
            ColumnIndex cols,
            QuestionType questionType,
            Set<String> correctTokens,
            List<String> errors) {

        List<CsvOptionItem> options = new ArrayList<>();
        if (questionType == QuestionType.TRUE_FALSE) {
            String optA = getCell(rowCols, cols.optA());
            String optB = getCell(rowCols, cols.optB());
            if (optA.isBlank()) optA = "Đúng";
            if (optB.isBlank()) optB = "Sai";

            boolean aCorrect = correctTokens.contains("A") || correctTokens.contains("1")
                    || correctTokens.contains("ĐÚNG") || correctTokens.contains("TRUE");
            boolean bCorrect = correctTokens.contains("B") || correctTokens.contains("2")
                    || correctTokens.contains("SAI") || correctTokens.contains("FALSE");

            if (!aCorrect && !bCorrect) {
                errors.add("Câu hỏi Đúng/Sai cần chỉ định đáp án đúng (A/B hoặc Đúng/Sai).");
            } else if (aCorrect && bCorrect) {
                errors.add("Câu hỏi Đúng/Sai chỉ được có 1 đáp án đúng.");
            }

            options.add(CsvOptionItem.builder().text(optA).isCorrect(aCorrect).build());
            options.add(CsvOptionItem.builder().text(optB).isCorrect(bCorrect).build());
            return options;
        }

        Map<String, String> labeledOptions = new LinkedHashMap<>();
        putIfPresent(labeledOptions, "A", getCell(rowCols, cols.optA()));
        putIfPresent(labeledOptions, "B", getCell(rowCols, cols.optB()));
        putIfPresent(labeledOptions, "C", getCell(rowCols, cols.optC()));
        putIfPresent(labeledOptions, "D", getCell(rowCols, cols.optD()));

        if (labeledOptions.size() < 2) {
            errors.add("Câu hỏi trắc nghiệm cần tối thiểu 2 phương án trả lời.");
        }

        int correctCount = 0;
        for (Map.Entry<String, String> entry : labeledOptions.entrySet()) {
            boolean isCorrect = correctTokens.contains(entry.getKey())
                    || correctTokens.contains(entry.getValue().toUpperCase(Locale.ROOT));
            if (isCorrect) {
                correctCount++;
            }
            options.add(CsvOptionItem.builder()
                    .text(entry.getValue())
                    .isCorrect(isCorrect)
                    .build());
        }

        if (correctCount == 0) {
            errors.add("Chưa xác định được đáp án đúng (cột Đáp Án Đúng phải ghi A, B, C hoặc D).");
        }
        if (questionType == QuestionType.SINGLE_CHOICE && correctCount > 1) {
            errors.add("Câu hỏi SINGLE_CHOICE chỉ được có 1 đáp án đúng.");
        }

        return options;
    }

    private void putIfPresent(Map<String, String> map, String label, String val) {
        if (!val.isBlank()) {
            map.put(label, val);
        }
    }

    private QuestionType resolveQuestionType(String raw) {
        String upper = raw.toUpperCase(Locale.ROOT);
        if (upper.contains("MULTIPLE") || upper.contains("NHIỀU")) {
            return QuestionType.MULTIPLE_CHOICE;
        }
        if (upper.contains("TRUE") || upper.contains("FALSE") || upper.contains("BOOLEAN") || upper.contains("ĐÚNG")) {
            return QuestionType.TRUE_FALSE;
        }
        return QuestionType.SINGLE_CHOICE;
    }

    private BigDecimal parsePoints(String raw, List<String> errors) {
        if (raw.isBlank()) {
            return DEFAULT_POINTS;
        }
        try {
            BigDecimal val = new BigDecimal(raw);
            if (val.compareTo(MIN_POINTS) < 0) {
                errors.add("Điểm tối thiểu của câu hỏi là 0.25.");
                return DEFAULT_POINTS;
            }
            return val;
        } catch (NumberFormatException ex) {
            errors.add("Giá trị điểm không hợp lệ: " + raw);
            return DEFAULT_POINTS;
        }
    }

    private String resolveDifficulty(String raw) {
        String lower = raw.toLowerCase(Locale.ROOT);
        if (lower.contains("dễ") || lower.contains("easy")) {
            return "easy";
        }
        if (lower.contains("khó") || lower.contains("hard")) {
            return "hard";
        }
        return "medium";
    }

    private String getCell(List<String> row, int idx) {
        if (idx < 0 || idx >= row.size()) {
            return "";
        }
        return cleanStr(row.get(idx));
    }

    private String cleanStr(String val) {
        return val == null ? "" : val.trim();
    }

    static List<String> splitCsvLines(String csvRaw) {
        String cleanRaw = csvRaw.startsWith("\uFEFF") ? csvRaw.substring(1) : csvRaw;
        List<String> lines = new ArrayList<>();
        StringBuilder curLine = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < cleanRaw.length(); i++) {
            char ch = cleanRaw.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < cleanRaw.length() && cleanRaw.charAt(i + 1) == '"') {
                    curLine.append("\"\"");
                    i++;
                } else {
                    inQuotes = !inQuotes;
                    curLine.append(ch);
                }
            } else if ((ch == '\n' || ch == '\r') && !inQuotes) {
                if (ch == '\r' && i + 1 < cleanRaw.length() && cleanRaw.charAt(i + 1) == '\n') {
                    i++;
                }
                if (!curLine.toString().trim().isEmpty()) {
                    lines.add(curLine.toString());
                }
                curLine.setLength(0);
            } else {
                curLine.append(ch);
            }
        }

        if (!curLine.toString().trim().isEmpty()) {
            lines.add(curLine.toString());
        }
        return lines;
    }

    static List<String> parseCsvLine(String textLine) {
        List<String> result = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < textLine.length(); i++) {
            char ch = textLine.charAt(i);
            if (ch == '"') {
                if (inQuotes && i + 1 < textLine.length() && textLine.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (ch == ',' && !inQuotes) {
                result.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        result.add(cur.toString().trim());
        return result;
    }

    private record ColumnIndex(
            int module,
            int type,
            int content,
            int points,
            int optA,
            int optB,
            int optC,
            int optD,
            int correct,
            int explanation,
            int difficulty) {
    }
}
