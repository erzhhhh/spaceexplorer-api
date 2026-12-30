package com.erzhena.spaceexplorer_api.controller;

import com.erzhena.spaceexplorer_api.config.SecurityConfig;
import com.erzhena.spaceexplorer_api.exception.SnapiUnavailableException;
import com.erzhena.spaceexplorer_api.service.ArticleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Что делает @WebMvcTest - он запускает не всё приложение, а только маленький кусок: контроллер и то, что рядом с ним
// (GlobalExceptionHandler, фильтры). Так тесты работают быстро.
// SecurityConfig в этот кусок не попадает. Это класс с @Configuration, а такие @WebMvcTest пропускает, тогда Spring ставит
// охранника по умолчанию, у которого правило одно: «не пускать никого».
// @Import(SecurityConfig.class) говорит тесту: «возьми ещё и наши правила». Теперь в тесте охранник тот же, что и в настоящем
// приложении: статьи открыты, избранное требует пропуск.
@WebMvcTest(ImportController.class)
@Import(SecurityConfig.class)
class ImportControllerTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    ArticleService service;

    @Test
    void importArticlesReturnsNumberOfSavedArticles() {
        // The service reports 5 saved articles
        when(service.importFromSnapi(20)).thenReturn(5);

        // Send POST /api/articles/import
        assertThat(mvc.post().uri("/api/admin/import").header("X-Api-Key", "local-dev-key"))
                .hasStatusOk()
                .bodyText().isEqualTo("5");

        // The controller called the service with limit 20
        verify(service).importFromSnapi(20);
    }

    @Test
    void importArticlesReturns503WhenSnapiIsUnavailable() {
        when(service.importFromSnapi(20)).thenThrow(
                new SnapiUnavailableException("SNAPI down", new RuntimeException())
        );

        assertThat(mvc.post().uri("/api/admin/import").header("X-Api-Key", "local-dev-key"))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .bodyJson()
                .extractingPath("$.title").isEqualTo("News source unavailable");
    }
}