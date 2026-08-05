package com.retailmind.server.service;

import com.retailmind.server.dto.agent.AgentTaskEventResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Service
public class AgentTaskSseService {

    private static final long SSE_TIMEOUT_MILLIS = 30L * 60L * 1000L;

    private final Map<Long, CopyOnWriteArrayList<SseEmitter>> emitters =
            new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long taskId) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MILLIS);
        emitters.computeIfAbsent(taskId, ignored -> new CopyOnWriteArrayList<>())
                .add(emitter);

        emitter.onCompletion(() -> remove(taskId, emitter));
        emitter.onTimeout(() -> remove(taskId, emitter));
        emitter.onError(error -> remove(taskId, emitter));

        try {
            emitter.send(SseEmitter.event()
                    .name("connected")
                    .data(Map.of(
                            "taskId", taskId,
                            "connectedAt", LocalDateTime.now().toString()
                    )));
        } catch (IOException exception) {
            remove(taskId, emitter);
        }
        return emitter;
    }

    public void send(AgentTaskEventResponse event) {
        List<SseEmitter> taskEmitters = emitters.get(event.taskId());
        if (taskEmitters == null || taskEmitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : taskEmitters) {
            try {
                emitter.send(SseEmitter.event()
                        .name(event.eventType())
                        .data(event));
            } catch (IOException | IllegalStateException exception) {
                remove(event.taskId(), emitter);
            }
        }
    }

    @Scheduled(fixedDelayString = "${retailmind.phase7.agent-sse-heartbeat-ms:25000}")
    public void heartbeat() {
        emitters.forEach((taskId, taskEmitters) -> {
            for (SseEmitter emitter : taskEmitters) {
                try {
                    emitter.send(SseEmitter.event()
                            .name("heartbeat")
                            .data(Map.of(
                                    "taskId", taskId,
                                    "time", LocalDateTime.now().toString()
                            )));
                } catch (IOException | IllegalStateException exception) {
                    remove(taskId, emitter);
                }
            }
        });
    }

    private void remove(Long taskId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> taskEmitters = emitters.get(taskId);
        if (taskEmitters == null) {
            return;
        }
        taskEmitters.remove(emitter);
        if (taskEmitters.isEmpty()) {
            emitters.remove(taskId, taskEmitters);
        }
    }
}
