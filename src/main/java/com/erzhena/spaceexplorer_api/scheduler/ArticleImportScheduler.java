package com.erzhena.spaceexplorer_api.scheduler;

import com.erzhena.spaceexplorer_api.service.ArticleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

// Как это работает: нужны три части
//
// 1. @EnableScheduling, главный выключатель (SchedulingConfig.java)
//      @Configuration
//      @EnableScheduling
//      @ConditionalOnProperty(name = "app.scheduling.enabled", havingValue = "true", matchIfMissing = true)
//      public class SchedulingConfig { }
//
// Без @EnableScheduling Spring просто игнорирует все @Scheduled. Аннотация @ConditionalOnProperty позволяет включить расписание через настройку:
//  - в application.yaml стоит app.scheduling.enabled: true, то есть расписание включено;
//  - в application-test.yaml стоит false, поэтому во время тестов никто не ходит в настоящий SNAPI.
//
// 2. @Component, регистрация бина. Spring ищет методы с @Scheduled только в своих бинах. Обычный new ArticleImportScheduler() никто бы не запускал.
//
// 3. @Scheduled, само расписание
// @Scheduled(fixedDelayString = "${app.import.interval}")
// Интервал берётся из application.yaml: PT15M : P = period, T = time, 15M = 15 минут.
@Component
public class ArticleImportScheduler {

    private static final Logger log = LoggerFactory.getLogger(ArticleImportScheduler.class);

    private final ArticleService service;

    public ArticleImportScheduler(ArticleService service) {
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${app.import.interval}")
    public void importArticles() {
        int saved = service.importFromSnapi(20);
        log.info("Scheduled import finished: {} articles saved", saved);
    }
    // Что будет при ошибке
    // Если SNAPI недоступен, вылетит SnapiUnavailableException. Здесь, в отличие от контроллера (любого):
    //       - никакого 503 нет: клиента, которому его вернуть, тоже нет;
    //       - Spring ловит исключение сам и пишет его в лог как ERROR со стектрейсом;
    //       - расписание не ломается: через 15 минут будет новая попытка.
    // Отдельно ловить ошибку в коде не обязательно.
}