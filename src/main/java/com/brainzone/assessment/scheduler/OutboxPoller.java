package com.brainzone.assessment.scheduler;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.brainzone.assessment.config.RabbitMqConfig;
import com.brainzone.assessment.entity.OutboxEvent;
import com.brainzone.assessment.enums.OutboxStatus;
import com.brainzone.assessment.event.QuizSubmittedEventFactory;
import com.brainzone.assessment.repository.OutboxEventRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Transactional Outbox Poller (ADR-002, DES-SRV-05 §6.1):
 * Quét định kỳ mỗi 5 giây tối đa 50 sự kiện PENDING, publish lên RabbitMQ Topic Exchange `lms.events`
 * với routing key CHÍNH XÁC `assessment.quiz.submitted`, và cập nhật trạng thái PENDING -> SENT.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class OutboxPoller {

    private static final int MAX_RETRY_COUNT = 5;

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void pollAndPublishPendingEvents() {
        List<OutboxEvent> pendingEvents = outboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING);
        if (pendingEvents.isEmpty()) {
            return;
        }

        log.debug("OutboxPoller picked up {} PENDING events", pendingEvents.size());
        for (OutboxEvent event : pendingEvents) {
            publishSingleEvent(event);
        }
    }

    private void publishSingleEvent(OutboxEvent event) {
        try {
            MessageProperties props = new MessageProperties();
            props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
            props.setContentEncoding(StandardCharsets.UTF_8.name());
            props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
            props.setMessageId(event.getId() != null ? event.getId().toString() : null);

            Message message = new Message(event.getPayload().getBytes(StandardCharsets.UTF_8), props);

            rabbitTemplate.send(
                    RabbitMqConfig.LMS_EVENTS_EXCHANGE,
                    QuizSubmittedEventFactory.ROUTING_KEY_QUIZ_SUBMITTED,
                    message
            );

            event.setStatus(OutboxStatus.SENT);
            event.setProcessedAt(Instant.now());
            event.setLastError(null);
            outboxEventRepository.save(event);

            log.info("Published outbox event id={} (type={}) to exchange={} routingKey={}",
                    event.getId(), event.getEventType(),
                    RabbitMqConfig.LMS_EVENTS_EXCHANGE, QuizSubmittedEventFactory.ROUTING_KEY_QUIZ_SUBMITTED);
        } catch (Exception ex) {
            int retries = (event.getRetryCount() != null ? event.getRetryCount() : 0) + 1;
            event.setRetryCount(retries);
            event.setLastError(ex.getMessage());
            if (retries >= MAX_RETRY_COUNT) {
                event.setStatus(OutboxStatus.FAILED);
                log.error("Outbox event id={} exhausted {} retries and marked FAILED: {}",
                        event.getId(), MAX_RETRY_COUNT, ex.getMessage(), ex);
            } else {
                log.warn("Failed to publish outbox event id={} (attempt {}/{}): {}",
                        event.getId(), retries, MAX_RETRY_COUNT, ex.getMessage());
            }
            outboxEventRepository.save(event);
        }
    }
}
