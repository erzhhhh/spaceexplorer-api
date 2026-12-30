package com.erzhena.spaceexplorer_api.config;

import com.erzhena.spaceexplorer_api.controller.ArticleController;
import com.erzhena.spaceexplorer_api.controller.AuthController;
import com.erzhena.spaceexplorer_api.controller.FavoriteController;
import com.erzhena.spaceexplorer_api.dto.SliceResponse;
import com.erzhena.spaceexplorer_api.service.ArticleService;
import com.erzhena.spaceexplorer_api.service.FavoriteService;
import com.erzhena.spaceexplorer_api.service.UserService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// @WebMvcTest - это срез. Он поднимает не всё приложение, а только веб-часть. Делает это ради скорости.Что попадает в
// срез автоматически: @RestController, @ControllerAdvice, фильтры. Не попадают - @Configuration, @Service, @Component,
// @Repository. SecurityConfig — обычный @Configuration. В срез не попадает.Без @Import получилось бы так: Spring Security
// в проекте есть, а твоих настроек нет → включаются настройки по умолчанию → закрыто всё. Тест на открытые статьи получил бы 401 и упал.
@WebMvcTest({FavoriteController.class, ArticleController.class, AuthController.class})
@Import(SecurityConfig.class)
class SecurityConfigTest {

    // Поддельный HTTP-клиент. Он вызывает твоё приложение напрямую в памяти, без настоящей сети и без запуска сервера на
    // порту. Фильтры в нём работают по-настоящему. Это ключевой момент, иначе твои тесты безопасности не имели бы смысла.
    // MockMvcTester не перепрыгивает сразу в контроллер. Он прогоняет запрос через всю цепочку:
    @Autowired
    MockMvcTester mvc;

    // Заглушки сервисов. Контроллер не создастся без своих зависимостей, а настоящий сервис полез бы в базу, которой в тесте нет.
    @MockitoBean
    FavoriteService favoriteService;

    // @Mock создаёт заглушку, чистый Mockito, без Spring. @MockitoBean создаёт заглушку и кладёт её в контейнер Spring.
    //      1. Spring собирает контекст
    //      2. Видит @MockitoBean → создаёт заглушку
    //      3. Кладёт её в контейнер ВМЕСТО настоящего FavoriteService
    //      4. Контроллер при создании просит FavoriteService → получает заглушку
    // Ключевое: подмена происходит в контейнере. Ты заглушку никуда руками не передаёшь — её подхватит любой бин, которому нужен этот тип.
    @MockitoBean
    ArticleService articleService;

    // @Mock — когда тестируешь один класс в изоляции. Логику сервиса, расчёты, условия. Большинство тестов в проекте такие.
    // @MockitoBean — когда в тесте участвует Spring: контроллеры, фильтры, безопасность, сериализация JSON. То есть когда
    // проверяешь не логику, а то, как класс встроен в приложение.
    // В твоём SecurityConfigTest нужен именно @MockitoBean: там поднимается веб-слой с фильтрами, а сервисы нужны только
    // чтобы контроллеры создались.
    @MockitoBean
    UserService userService;

    // Тот же секретный ключ, что у приложения. Нужен, чтобы тест мог подписывать токены правильным ключом — иначе
    // приложение их отвергнет.
    @Value("${app.jwt.secret}")
    String secret;

    // --- Открытые адреса ---

    @Test
    void articlesAreAvailableWithoutToken() {
        when(articleService.getByOffset(any())).thenReturn(new SliceResponse<>(List.of(), 0, 20, false));

        assertThat(mvc.get().uri("/api/articles")).hasStatusOk();
    }

    // Тут неочевидно: тест ждёт 400, а не 200. Почему это успех?
    // Потому что тело запроса пустое — контроллер его не примет и вернёт 400 «ошибка валидации». И это ровно то, что нужно:
    // 400 означает, что запрос дошёл до контроллера. Охрана пропустила.
    // Если бы правила были настроены неверно, пришёл бы 401 — то есть до контроллера дело бы вообще не дошло.
    @Test
    void registerIsAvailableWithoutToken() {
        // Пустое тело — ошибка валидации 400. Главное, что не 401: до контроллера запрос дошёл.
        assertThat(mvc.post().uri("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
    }

    // --- Закрытые адреса ---

    // Проверяет три вещи сразу:
    //      1. Код 401 — закрытый адрес без токена.
    //      2. Тело в формате ProblemDetail — внутри есть поле title. Это проверка того самого resolver.resolveException(...): без
    // него тело было бы пустым и extractingPath упал бы.
    //      3. Заголовок WWW-Authenticate: Bearer — проверка вызова bearer.commence(...).
    //
    // [BearerTokenAuthenticationFilter]
    //     смотрит заголовок Authorization → его нет
    //     → НИЧЕГО НЕ ДЕЛАЕТ, запрос идёт дальше
    //  ↓
    // [AuthorizationFilter]
    //     адрес /api/favorites → правило anyRequest().authenticated()
    //     записки в контексте нет
    //     → бросает исключение
    //  ↓
    // [ExceptionTranslationFilter]   ловит его
    //  ↓
    // зовёт authenticationEntryPoint из блока exceptionHandling
    //  ↓
    // 401, заголовок: WWW-Authenticate: Bearer
    @Test
    void favoritesWithoutTokenReturn401AsProblemDetail() {
        MvcTestResult result = mvc.get().uri("/api/favorites").exchange();

        assertThat(result)
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson()
                .extractingPath("$.title").isEqualTo("Unauthorized");
        // Стандарт требует сказать клиенту, каким способом входить: Bearer-токеном
        assertThat(result.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Bearer");
    }

    // Проверяет csrf.disable().
    // Логика: раньше любой POST без CSRF-токена получал 403. Теперь должен приходить честный 401 — «проблема не в CSRF,
    // а в том, что ты не вошёл». Если кто-то случайно вернёт CSRF-защиту, тест поймает: придёт 403 вместо 401.
    @Test
    void writeRequestsWithoutTokenReturn401NotCsrf403() {
        assertThat(mvc.post().uri("/api/favorites")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"articleId\": 1}"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // Проверяет anyRequest().authenticated() — принцип «запрещено по умолчанию».
    // Адреса /api/something-new не существует. Важно, что он закрыт, а не открыт. Это страховка на будущее: добавят новый
    // эндпоинт и забудут про правило — он окажется закрытым.
    @Test
    void unknownPathWithoutTokenReturns401() {
        // «Запрещено по умолчанию»: адрес, для которого нет правила, закрыт.
        assertThat(mvc.get().uri("/api/something-new")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // --- Проверка самого токена ---

    // Хороший токен → 200. Базовый сценарий: всё настроено правильно и работает.
    @Test
    void favoritesWithValidTokenAreAvailable() {
        when(favoriteService.getByOffset(any())).thenReturn(new SliceResponse<>(List.of(), 0, 20, false));

        assertThat(mvc.get().uri("/api/favorites")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token(secret, Instant.now().plus(15, ChronoUnit.MINUTES))))
                .hasStatusOk();
    }

    // [BearerTokenAuthenticationFilter]
    //     смотрит заголовок → есть, начинается с "Bearer "
    //     достаёт "not-a-jwt", отдаёт в JwtDecoder
    //     decoder: это не JWT, тут даже трёх частей нет
    //     → бросает исключение ПРЯМО ЗДЕСЬ
    //  ↓
    // зовёт свой authenticationEntryPoint
    //  ↓
    // 401, заголовок: WWW-Authenticate: Bearer error="invalid_token", error_description="..."
    //
    // До AuthorizationFilter запрос не доходит. Всё закончилось раньше.
    @Test
    void malformedTokenReturns401() {
        MvcTestResult result = mvc.get().uri("/api/favorites")
                .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt")
                .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
        // В отличие от «токена нет», здесь заголовок объясняет, что не так именно с токеном
        assertThat(result.getResponse().getHeader(HttpHeaders.WWW_AUTHENTICATE)).contains("invalid_token");
    }

    // Самый важный тест с точки зрения безопасности. Моделирует подделку.
    // Токен выпущен правильно: формат верный, три части на месте, срок не истёк. Но подписан чужим секретом.
    // Подпись не сойдётся → 401. Это проверка того, что защита вообще работает. Если бы этот тест проходил с кодом 200,
    // приложение принимало бы любые токены от кого угодно.
    @Test
    void tokenSignedWithAnotherSecretReturns401() {
        // Так выглядит подделка: токен правильного формата, но подписан не нашим секретом.
        String forged = token("someone-elses-secret-that-is-long-enough", Instant.now().plus(15, ChronoUnit.MINUTES));

        assertThat(mvc.get().uri("/api/favorites")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + forged))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // Токен подписан правильным ключом, но срок истёк 5 минут назад.
    // Почему именно пять, а не одна: JwtDecoder допускает расхождение часов между серверами до 60 секунд. Токен, истёкший
    // 30 секунд назад, он ещё примет. Поэтому берут срок с запасом, чтобы тест не мигал.
    @Test
    void expiredTokenReturns401() {
        // JwtDecoder допускает расхождение часов до 60 секунд, поэтому берём срок, истёкший с запасом.
        String expired = token(secret, Instant.now().minus(5, ChronoUnit.MINUTES));

        assertThat(mvc.get().uri("/api/favorites")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + expired))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    // --- Секрет ---

    // Этот тест выбивается из ряда: никаких запросов, просто вызов метода напрямую.
    // assertThatThrownBy — «проверь, что этот код бросит исключение». Проверяется и тип исключения, и текст сообщения.
    // Это та самая проверка на 32 байта. Здесь видно, зачем метод jwtSecretKey сделан static и доступным из того же
    // пакета — чтобы его можно было дёрнуть из теста напрямую.
    @Test
    void shortSecretIsRejectedAtStartup() {
        assertThatThrownBy(() -> SecurityConfig.jwtSecretKey("too-short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    // Выпускает HS256-токен так же, как это будет делать логин.
    private static String token(String secret, Instant expiresAt) {
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(SecurityConfig.jwtSecretKey(secret)));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("1")
                .issuedAt(expiresAt.minus(15, ChronoUnit.MINUTES))
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
