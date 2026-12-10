package com.brainzone.assessment.service;

import java.time.Duration;
import java.util.Collections;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

/**
 * Khóa phân tán Redis phòng thủ chiều sâu cho startQuiz và submitQuiz (P2):
 * - assessment:lock:start:{studentId}:{quizId}
 * - assessment:lock:submit:{attemptId}
 *
 * Áp dụng cơ chế Fail-Open: nếu Redis sập hoặc timeout, tự động nhường quyền kiểm soát về
 * PostgreSQL Partial Unique Index `uq_quiz_attempts_active_student` và `@Version` Optimistic Locking.
 */
@Service
@Slf4j
public class AssessmentDistributedLockService {

    public static final Duration START_LOCK_TTL = Duration.ofSeconds(10);
    public static final Duration SUBMIT_LOCK_TTL = Duration.ofSeconds(15);

    private static final String RELEASE_LOCK_LUA =
            "if redis.call('get', KEYS[1]) == ARGV[1] then " +
            "  return redis.call('del', KEYS[1]) " +
            "else " +
            "  return 0 " +
            "end";

    private final RedisScript<Long> releaseScript = new DefaultRedisScript<>(RELEASE_LOCK_LUA, Long.class);
    private final StringRedisTemplate redisTemplate;

    @Autowired
    public AssessmentDistributedLockService(ObjectProvider<StringRedisTemplate> redisTemplateProvider) {
        this.redisTemplate = redisTemplateProvider != null ? redisTemplateProvider.getIfAvailable() : null;
    }

    public AssessmentDistributedLockService(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public static String startLockKey(UUID studentId, UUID quizId) {
        return "assessment:lock:start:" + studentId + ":" + quizId;
    }

    public static String submitLockKey(UUID attemptId) {
        return "assessment:lock:submit:" + attemptId;
    }

    public LockHandle tryAcquire(String key, Duration ttl) {
        if (redisTemplate == null) {
            log.debug("RedisTemplate not configured; Fail-Open active for lock key={}", key);
            return LockHandle.failOpen();
        }

        String token = UUID.randomUUID().toString();
        try {
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(key, token, ttl);
            if (Boolean.TRUE.equals(acquired)) {
                return LockHandle.acquired(key, token);
            }
            if (Boolean.FALSE.equals(acquired)) {
                log.warn("Distributed lock contention on key={}", key);
                return LockHandle.contended();
            }
            // Kết quả null bất thường -> Fail-Open về PostgreSQL constraint
            log.warn("Indeterminate Redis lock result for key={}; Fail-Open active.", key);
            return LockHandle.failOpen();
        } catch (Exception ex) {
            log.warn("Redis unavailable during lock acquire for key={}. Fail-Open to PostgreSQL uq_quiz_attempts_active_student: {}",
                    key, ex.getMessage());
            return LockHandle.failOpen();
        }
    }

    public void release(LockHandle handle) {
        if (handle == null || !handle.acquired() || redisTemplate == null) {
            return;
        }
        try {
            redisTemplate.execute(releaseScript, Collections.singletonList(handle.key()), handle.token());
        } catch (Exception ex) {
            log.warn("Redis unavailable during lock release for key={}: {}", handle.key(), ex.getMessage());
        }
    }

    public record LockHandle(boolean canProceed, boolean acquired, String key, String token) {
        public static LockHandle acquired(String key, String token) {
            return new LockHandle(true, true, key, token);
        }

        public static LockHandle contended() {
            return new LockHandle(false, false, null, null);
        }

        public static LockHandle failOpen() {
            return new LockHandle(true, false, null, null);
        }
    }
}
