package com.erzhena.spaceexplorer_api.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// @EnableScheduling, главный выключатель (SchedulingConfig.java)
// Без @EnableScheduling Spring просто игнорирует все @Scheduled. Аннотация @ConditionalOnProperty позволяет включить расписание через настройку:
//  - в application.yaml стоит app.scheduling.enabled: true, то есть расписание включено;
//  - в application-test.yaml стоит false, поэтому во время тестов никто не ходит в настоящий SNAPI.
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}