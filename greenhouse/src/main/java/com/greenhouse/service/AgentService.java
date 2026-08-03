package com.greenhouse.service;

import com.greenhouse.dto.response.CommandResponse;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public interface AgentService {

    CommandResponse execute(String text);

    CommandResponse execute(String text, String sessionId);

    void stream(String text, List<Map<String, String>> history, String greenhouseId,
                Consumer<String> onChunk, Runnable onDone, Consumer<String> onError);
}
