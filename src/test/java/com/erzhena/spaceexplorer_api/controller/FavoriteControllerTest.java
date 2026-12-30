package com.erzhena.spaceexplorer_api.controller;

import com.erzhena.spaceexplorer_api.config.SecurityConfig;
import com.erzhena.spaceexplorer_api.dto.*;
import com.erzhena.spaceexplorer_api.exception.ArticleNotFoundException;
import com.erzhena.spaceexplorer_api.exception.FavoriteAlreadyExistsException;
import com.erzhena.spaceexplorer_api.exception.FavoriteNotFoundException;
import com.erzhena.spaceexplorer_api.service.FavoriteService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

// Что делает @WebMvcTest - он запускает не всё приложение, а только маленький кусок: контроллер и то, что рядом с ним
// (GlobalExceptionHandler, фильтры). Так тесты работают быстро.
// SecurityConfig в этот кусок не попадает. Это класс с @Configuration, а такие @WebMvcTest пропускает, тогда Spring ставит
// охранника по умолчанию, у которого правило одно: «не пускать никого».
// @Import(SecurityConfig.class) говорит тесту: «возьми ещё и наши правила». Теперь в тесте охранник тот же, что и в настоящем
// приложении: статьи открыты, избранное требует пропуск.
@WebMvcTest(FavoriteController.class)
@Import(SecurityConfig.class)
class FavoriteControllerTest {

    private static final FavoriteResponse FAVORITE = new FavoriteResponse(
            7L,
            "Read later",
            Instant.parse("2026-09-05T12:00:00Z"),
            new ArticleResponse(
                    1L,
                    "Starship launch",
                    "https://example.com/1",
                    "https://example.com/1.jpg",
                    "NASA",
                    "Summary",
                    Instant.parse("2026-09-01T10:00:00Z")
            )
    );

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    FavoriteService service;

    @Test
    void getByOffsetReturnsFavoritesAsJson() {
        when(service.getByOffset(any())).thenReturn(new SliceResponse<>(List.of(FAVORITE), 0, 20, true));

        // Зачем добавили with(jwt())?
        // Потому что избранное теперь закрыто: без пропуска охранник не пускает запрос к контроллеру.
        // Что было бы без with(jwt()): тест отправляет GET /api/favorites. Охранник видит, что пропуска нет, и сразу
        // отвечает 401. До FavoriteController запрос не доходит.
        // Тест ждал 200 со списком избранного, а получил 401 и упал. Проверить логику избранного тест уже не может: до
        // неё просто не добраться.
        //
        //  Что делает with(jwt())
        //  Прикладывает к запросу фальшивый пропуск, который охранник принимает без проверки. Запрос проходит дальше,
        //  доходит до контроллера, и тест проверяет то, ради чего написан: что FavoriteController правильно отдаёт список,
        //  создаёт запись, отвечает 404 и так далее.
        //  Почему пропуск фальшивый, а не настоящий? FavoriteControllerTest проверяет избранное, а не охранника. Ему всё
        //  равно, как устроен пропуск, ему нужно только пройти. Фальшивый пропуск — самый короткий способ это сделать.
        //  Охранника проверяет отдельный тест, SecurityConfigTest. Там пропуска настоящие: подписанные, поддельные,
        //  просроченные. Каждый тест проверяет своё.
        //  Если коротко: with(jwt()) — это «я вошла», чтобы тест смог дойти до избранного.
        assertThat(mvc.get().uri("/api/favorites").with(jwt()))
                .hasStatusOk()
                .bodyJson()
                .isStrictlyEqualTo("""
                        {
                          "content": [
                            {
                              "id": 7,
                              "note": "Read later",
                              "createdAt": "2026-09-05T12:00:00Z",
                              "article": {
                                "id": 1,
                                "title": "Starship launch",
                                "url": "https://example.com/1",
                                "imageUrl": "https://example.com/1.jpg",
                                "newsSite": "NASA",
                                "summary": "Summary",
                                "publishedAt": "2026-09-01T10:00:00Z"
                              }
                            }
                          ],
                          "page": 0,
                          "size": 20,
                          "last": true
                        }
                        """);
    }

    @Test
    void getByOffsetUsesDefaultPagingAndSorting() {
        when(service.getByOffset(any())).thenReturn(new SliceResponse<>(List.of(), 0, 20, true));

        assertThat(mvc.get().uri("/api/favorites").with(jwt())).hasStatusOk();

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(service).getByOffset(captor.capture());
        assertThat(captor.getValue().getPageSize()).isEqualTo(20);
        assertThat(captor.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt", "id"));
    }

    @Test
    void getByIdReturnsFavorite() {
        when(service.getById(7L)).thenReturn(FAVORITE);

        assertThat(mvc.get().uri("/api/favorites/7").with(jwt()))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.note").isEqualTo("Read later");
    }

    @Test
    void getByIdReturns404WhenMissing() {
        when(service.getById(99L)).thenThrow(new FavoriteNotFoundException(99L));

        assertThat(mvc.get().uri("/api/favorites/99").with(jwt()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Favorite 99 not found");
    }

    @Test
    void createReturns201WithLocation() {
        when(service.create(new CreateFavoriteRequest(1L, "Read later"))).thenReturn(FAVORITE);

        assertThat(mvc.post().uri("/api/favorites").with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"articleId": 1, "note": "Read later"}
                        """))
                .hasStatus(HttpStatus.CREATED)
                .hasHeader("Location", "http://localhost/api/favorites/7")
                .bodyJson()
                .extractingPath("$.id").isEqualTo(7);
    }

    @Test
    void createReturns400WhenArticleIdMissing() {
        assertThat(mvc.post().uri("/api/favorites").with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"note": "Read later"}
                        """))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(service);
    }

    @Test
    void createReturns400WhenNoteTooLong() {
        assertThat(mvc.post().uri("/api/favorites").with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"articleId": 1, "note": "%s"}
                        """.formatted("a".repeat(501))))
                .hasStatus(HttpStatus.BAD_REQUEST);

        verifyNoInteractions(service);
    }

    @Test
    void createReturns404WhenArticleMissing() {
        when(service.create(any())).thenThrow(new ArticleNotFoundException(42L));

        assertThat(mvc.post().uri("/api/favorites").with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"articleId": 42}
                        """))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void createReturns409WhenAlreadyInFavorites() {
        when(service.create(any())).thenThrow(new FavoriteAlreadyExistsException(1L));

        assertThat(mvc.post().uri("/api/favorites").with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"articleId": 1}
                        """))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson()
                .extractingPath("$.title").isEqualTo("Already in favorites");
    }

    @Test
    void patchUpdatesNote() {
        when(service.updateNote(eq(7L), eq(new UpdateFavoriteRequest("New note")))).thenReturn(FAVORITE);

        assertThat(mvc.patch().uri("/api/favorites/7").with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"note": "New note"}
                        """))
                .hasStatusOk();

        verify(service).updateNote(7L, new UpdateFavoriteRequest("New note"));
    }

    @Test
    void patchReturns404WhenMissing() {
        when(service.updateNote(eq(99L), any())).thenThrow(new FavoriteNotFoundException(99L));

        assertThat(mvc.patch().uri("/api/favorites/99").with(jwt())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"note": "New note"}
                        """))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void deleteReturns204() {
        assertThat(mvc.delete().uri("/api/favorites/7").with(jwt()))
                .hasStatus(HttpStatus.NO_CONTENT);

        verify(service).delete(7L);
    }

    @Test
    void deleteReturns404WhenMissing() {
        doThrow(new FavoriteNotFoundException(99L)).when(service).delete(99L);

        assertThat(mvc.delete().uri("/api/favorites/99").with(jwt()))
                .hasStatus(HttpStatus.NOT_FOUND);
    }
}
