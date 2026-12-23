package com.collab.editor.config;

import com.collab.editor.conflict.ConflictResolutionStrategy;
import com.collab.editor.conflict.LastWriteWinsStrategy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.collab.editor.conflict.OperationalTransformStrategy;
@Configuration
public class StrategyConfig {

    @Bean
    public ConflictResolutionStrategy conflictResolutionStrategy(
            @Value("${editor.conflict-strategy:lww}") String name) {
        return switch (name) {
            case "lww" -> new LastWriteWinsStrategy();
            case "ot" -> new OperationalTransformStrategy();
            default -> throw new IllegalStateException(
                    "Unknown editor.conflict-strategy: " + name);
        };
    }
}