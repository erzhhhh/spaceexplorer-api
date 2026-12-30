package com.erzhena.spaceexplorer_api.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.oauth2.server.resource.web.access.BearerTokenAccessDeniedHandler;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

// Spring Security — это цепочка фильтров, которая стоит ПЕРЕД DispatcherServlet и контроллерами:
// Клиент → [SecurityFilterChain: ... → BearerTokenAuthenticationFilter → ... → AuthorizationFilter] → ApiKeyFilter → Контроллер
// Этот конфиг настраивает не один фильтр, а всю цепочку сразу. Каждый блок — настройка своего фильтра.
// Блок в конфиге	                                Какой фильтр настраивает
// .csrf(csrf -> csrf.disable())	                CsrfFilter — убирает его из цепочки совсем
// .sessionManagement(...)                         	фильтр работы с сессиями
// .authorizeHttpRequests(...)	                    AuthorizationFilter — даёт ему список правил
// .oauth2ResourceServer(...)	                    BearerTokenAuthenticationFilter — добавляет его в цепочку
// .exceptionHandling(...)	                        ExceptionTranslationFilter — говорит, кого звать при отказе

// Как только в проект добавили зависимость Spring Security, он включил защиту по умолчанию: закрыто абсолютно всё. Любой запрос
// без входа → 401. Этот класс говорит: «нет, закрывать надо не всё, а вот так».
@Configuration
public class SecurityConfig {

    // Минимальная длина ключа для HS256 — 256 бит, то есть 32 байта. Короче — подпись можно подобрать перебором.
    private static final int MIN_SECRET_BYTES = 32;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   AuthenticationEntryPoint problemDetailEntryPoint,
                                                   AccessDeniedHandler problemDetailAccessDeniedHandler) throws Exception {
        http
                // CSRF-атака работает через cookie: браузер сам прикладывает cookie сессии к запросу с чужого сайта.
                // У нас нет ни сессий, ни cookie: токен клиент кладёт в заголовок явно, и чужой сайт этого сделать не может.
                .csrf(csrf -> csrf.disable())

                //«Не создавай HTTP-сессию, вообще никогда».
                // Без этой строчки Spring по привычке завёл бы сессию на сервере — а она нам не нужна, у нас каждый запрос
                // доказывает себя токеном. Лишняя сессия просто ела бы память.
                // Это та самая разница «сессии против токенов», только записанная одной строкой.
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // Правила проверяются СВЕРХУ ВНИЗ, срабатывает первое подходящее. Поэтому конкретные правила идут
                // первыми, а anyRequest — последним, как «всё остальное».

                // Это инструкция для AuthorizationFilter — того самого, который решает, пускать или нет.
                .authorizeHttpRequests(auth -> auth
                        // Читать статьи может кто угодно - только GET. Если завтра появится POST /api/articles, он под это правило не
                        // попадёт и улетит в anyRequest().authenticated(), то есть окажется закрытым. Это защита от случайной дыры.
                        .requestMatchers(HttpMethod.GET, "/api/articles/**", "/api/v2/articles/**").permitAll()

                        // Регистрация и логин. Иначе получился бы замкнутый круг: чтобы войти, нужен токен, который выдаётся при входе.
                        .requestMatchers("/api/auth/**").permitAll()

                        // Админский импорт по-прежнему охраняет ApiKeyFilter: он стоит ПОСЛЕ цепочки Spring Security,
                        // поэтому здесь адрес открыт, а ключ проверяется уже в ApiKeyFilter.
                        .requestMatchers("/api/admin/**").permitAll()

                        // Swagger — документация, её открывают из браузера без токена. Health check дёргает Docker, чтобы
                        // понять, живо ли приложение; никакого токена у него нет.
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/actuator/health/**").permitAll()

                        // Когда в приложении происходит ошибка, Spring Boot не формирует ответ на месте. Он отправляет запрос
                        // ещё раз, сам себе, на служебный адрес /error. Уже там собирается тело ответа — код, сообщение, время.
                        // Ключевое: это второй заход.
                        // Неавторизованный человек запрашивает статью, которой нет. Этот запрос снова приходит к охране.
                        // Она смотрит правила для /error: отдельного правила нет; попадает в anyRequest().authenticated();
                        // токена у человека нет. Клиент получает 401, хотя должен увидеть 404.

                        // Открывает /error для всех. Второй заход проходит свободно, тело ошибки собирается нормально.
                        .requestMatchers("/error").permitAll()

                        // Всё остальное — только с токеном. Это принцип «запрещено по умолчанию»: забыли написать правило
                        // для нового эндпоинта — он окажется закрытым, а не открытым.
                        .anyRequest().authenticated()
                )

                // В здании два охранника, в разных комнатах. Оба при отказе должны позвонить администратору.
                // Ты даёшь телефон администратора первому охраннику. Второй про это не знает — у него своя инструкция.
                // Значит, тот же номер надо дать и ему.
                // Номер один и тот же, а записать его нужно дважды — в две разные инструкции.
                // Кто эти два охранника: BearerTokenAuthenticationFilter (отказывает, когда токен есть, но он плохой) и
                // AuthorizationFilter (отказывает, когда токена нет или не хватает прав)
                // Они стоят в разных местах цепочки и настраиваются разными блоками:
                //      .oauth2ResourceServer(...)   // инструкция BearerTokenAuthenticationFilter'у
                //      .exceptionHandling(...)      // инструкция AuthorizationFilter'у
                // problemDetailEntryPoint и problemDetailAccessDeniedHandler в обеих строчках — один и тот же объект. Поэтому
                // ответ выглядит одинаково, кто бы ни отказал.

                // Включает BearerTokenAuthenticationFilter: проверять JWT из заголовка Authorization.
                .oauth2ResourceServer(oauth2 -> oauth2
                        // Уточнение формата токена. Потому что токены бывают разных видов.
                        // Customizer.withDefaults() - это пустая настройка. «Я ничего не меняю, оставь как есть».
                        .jwt(Customizer.withDefaults())
                        // Токен есть, но битый, чужой или просроченный
                        .authenticationEntryPoint(problemDetailEntryPoint)
                        .accessDeniedHandler(problemDetailAccessDeniedHandler)
                )

                // AuthorizationFilter - токена нет вообще, а адрес закрыт; или токен есть, но не хватает прав
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(problemDetailEntryPoint)
                        .accessDeniedHandler(problemDetailAccessDeniedHandler)
                );

        return http.build();
    }

    // BearerTokenAuthenticationFilter сам проверять jwt-токен не умеет — ему нужен прибор. JwtDecoder и есть этот прибор.
    // 1. Spring при старте создал объект JwtDecoder и положил в коробку
    // 2. BearerTokenAuthenticationFilter при создании говорит: «мне нужен JwtDecoder»
    // 3. Spring заглядывает в коробку, находит объект нужного типа, отдаёт
    // 4. BearerTokenAuthenticationFilter достал токен из заголовка. Отдал его в JwtDecoder: «проверь»
    // 5. Decoder: подпись сходится? срок не вышел?
    // Да → вернул содержимое payload
    // Нет → бросил исключение → 401
    //
    // Кто знает секрет, может выпустить токен от имени любого пользователя, поэтому он хранится как пароль:
    // в переменной окружения JWT_SECRET, а не в коде. Значение в application.yaml — только для локальной разработки.
    @Bean
    public JwtDecoder jwtDecoder(@Value("${app.jwt.secret}") String secret) {
        return NimbusJwtDecoder.withSecretKey(jwtSecretKey(secret))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }

    // Проверяем длину при старте приложения (момент запуска программы). Никаких клиентов в этот момент ещё нет. Приложение
    // просто поднимается: читает настройки, создаёт бины, открывает порт.
    // Запуск приложения -> Spring читает application.yaml -> Создаёт бин jwtDecoder (внутри вызывается jwtSecretKey(secret) → проверка длины) ->
    // Приложение готово, слушает порт 8080 -> ... проходит время ... -> Первый клиент прислал запрос
    // Проверка срабатывает задолго до того, как появится первый запрос. Ключ короткий → приложение не запустится. Ты видишь
    // ошибку сразу и чинишь за минуту.
    // Что было бы без проверки: приложение запустилось, логин работает, токен приходит — а все запросы отклоняются. Ты начинаешь проверять токен,
    // заголовки, фильтры, правила доступа. На настройку длины ключа никто не подумает.
    //
    // В application.yaml обычно пишут так:
    // app:
    //   jwt:
    //     secret: ${JWT_SECRET:локальный-ключ-для-разработки-32-символа}
    // Теперь представь: при деплое переменную задать забыли. Или задали пустой строкой. Тогда ключ становится пустым или
    // слишком коротким. Приложение запускается нормально, выглядит здоровым, health check зелёный — а ни один пользователь
    // не может пользоваться сервисом. У всех 401. С проверкой на старте такого не случится: приложение в проде просто не
    // поднимется и напишет в лог причину. Деплой упадёт сразу, до того как пользователи что-то заметят.
    static SecretKey jwtSecretKey(String secret) {
        // Превращаем строку в набор байтов. Зачем: алгоритмы подписи работают не с текстом, а с байтами. Для них ключ —
        // это набор чисел, а не буквы.
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        // Почему 32: таково требование алгоритма HS256. Ключ короче можно подобрать перебором, а подобрал ключ — выписывай
        // себе токен с любой ролью.
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "app.jwt.secret must be at least " + MIN_SECRET_BYTES + " bytes for HS256, got " + bytes.length);
        }
        // Оборачиваем байты в объект SecretKey. Зачем обёртка: библиотека не принимает ни String, ни byte[]. Ей нужен объект
        // типа SecretKey — чтобы вместе с байтами знать, для какого алгоритма этот ключ.
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    // Это те, кого зовут при отказе. Он ничего не решает — он только оформляет отказ, когда решение уже принято. Spring
    // Security заранее спрашивает: «а кому передать управление, если я откажу?»
    // Это бины, которые инжектятся как параметры в метод securityFilterChain(..).
    // Проблема: фильтры Spring Security работают ДО DispatcherServlet, поэтому @RestControllerAdvice
    // (GlobalExceptionHandler) их исключения не видит. По умолчанию клиент получил бы 401 с пустым телом.
    // Решение: в момент отказа передаём исключение в HandlerExceptionResolver — тот самый механизм, через который
    // DispatcherServlet находит @ExceptionHandler. Он вызовет обработчики AuthenticationException / AccessDeniedException
    // из GlobalExceptionHandler, и тело ответа будет собрано там же, где все остальные ошибки.
    //
    // Откуда взялся HandlerExceptionResolver - ты его не создавала. Его создал сам Spring Boot при старте. Это обычное автонастраивание:
    // как только в проекте есть spring-boot-starter-web, Spring заводит кучу служебных объектов, не спрашивая тебя. Среди них —
    // несколько объектов типа HandlerExceptionResolver. Для чего они нужны Spring: именно через них он обрабатывает исключения
    // из контроллеров. Когда из твоего контроллера летит исключение, Spring идёт к ним и спрашивает «кто-нибудь это обработает?» —
    // один из них находит подходящий @ExceptionHandler и зовёт его. То есть этот механизм уже работал в твоём проекте всё это время.
    // Просто он был невидимым — Spring пользовался им сам. А в обработчиках мы берём его и вызываем вручную.
    // В приложении лежит несколько объектов типа HandlerExceptionResolver:
    //      handlerExceptionResolver              ← главный, который использует Spring
    //      exceptionHandlerExceptionResolver     ← ищет @ExceptionHandler
    //      responseStatusExceptionResolver       ← обрабатывает @ResponseStatus
    //      defaultHandlerExceptionResolver       ← стандартные ошибки MVC
    // Ты пишешь в параметре просто HandlerExceptionResolver resolver. Spring смотрит в коробку, видит четыре подходящих объекта
    // и не знает, который взять. Приложение не стартует с ошибкой «кандидатов несколько».
    // @Qualifier отвечает на этот вопрос: «бери тот, что называется handlerExceptionResolver».
    @Bean
    public AuthenticationEntryPoint problemDetailEntryPoint(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {

        // BearerTokenAuthenticationEntryPoint - это маленький готовый класс от Spring, который умеет ровно одно: оформить отказ 401 для токенов.
        // commence - это его единственный метод. Больше в классе ничего нет. Что метод делает физически:
        //        1. Ставит в ответ код 401
        //        2. Добавляет заголовок:
        //        WWW-Authenticate: Bearer error="invalid_token", error_description="Jwt expired at ..."
        // Всё. Две операции. Зачем мы его зовём - у нас свой обработчик — он нужен, чтобы тело ответа было в едином формате.
        // Но заголовок WWW-Authenticate писать руками не хочется: там формат по стандарту, и его легко напутать. Он делает
        // скучную часть (заголовок), мы — свою (красивое тело).
        BearerTokenAuthenticationEntryPoint bearer = new BearerTokenAuthenticationEntryPoint();
        return (HttpServletRequest request, HttpServletResponse response, AuthenticationException e) -> {
            bearer.commence(request, response, e);

            // В проекте есть GlobalExceptionHandler — он формирует красивые тела ошибок для всего API. Но он живёт в контроллерах,
            // а фильтры работают до них. Их исключения он не видит. Итог: все ошибки приходят в едином формате, а 401 и 403 — с пустым телом.
            // resolver — это тот механизм, через который Spring находит нужный @ExceptionHandler. Обычно его вызывает сам
            // Spring, когда исключение летит из контроллера. А здесь мы вызываем его руками, прямо из фильтра.
            //      Исключение из фильтра
            //              ↓
            //      resolver.resolveException(...)     ← ручной вызов
            //              ↓
            //      находит @ExceptionHandler(AuthenticationException.class) в GlobalExceptionHandler
            //              ↓
            //      тот формирует тело в формате ProblemDetail
            // Результат: 401/403 приходит с таким же телом, как любая другая ошибка API.
            resolver.resolveException(request, response, null, e);
        };
    }

    @Bean
    public AccessDeniedHandler problemDetailAccessDeniedHandler(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        BearerTokenAccessDeniedHandler bearer = new BearerTokenAccessDeniedHandler();
        return (HttpServletRequest request, HttpServletResponse response, AccessDeniedException e) -> {
            bearer.handle(request, response, e);
            resolver.resolveException(request, response, null, e);
        };
    }
}
