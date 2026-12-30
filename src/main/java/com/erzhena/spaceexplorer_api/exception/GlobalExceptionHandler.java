package com.erzhena.spaceexplorer_api.exception;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Это одно место, где исключения из контроллеров превращаются в HTTP-ответы. Благодаря ему ни контроллеры, ни сервисы
// не знают про статусы 404 и 409. Сервис просто выбрасывает
// ArticleNotFoundException, а какой HTTP-ответ из этого получится, решает обработчик.
// @RestControllerAdvice включает в себя @Component, поэтому Spring находит класс при сканировании и создаёт бин.
// @ControllerAdvice означает, что методы класса применяются ко всем контроллерам, а не к одному.
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(SnapiUnavailableException.class)
    public ProblemDetail handleSnapiUnavailable(SnapiUnavailableException e) {
        log.warn("SNAPI request failed", e);

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        problem.setTitle("News source unavailable");
        problem.setDetail("Could not reach the Spaceflight News API. Please try again later.");
        return problem;
    }

    @ExceptionHandler(InvalidCursorException.class)
    public ProblemDetail handleInvalidCursor(InvalidCursorException e) {
        log.warn("Invalid cursor received", e);

        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        problem.setTitle("Invalid cursor");
        problem.setDetail("The provided cursor is malformed.");
        return problem;
    }

    // Что происходит, когда вылетает исключение
    // На примере POST /api/favorites с несуществующей статьёй:
    // - FavoriteService.create()  → throw new ArticleNotFoundException(999)
    // - FavoriteController.create() — не ловит, исключение летит дальше
    // - DispatcherServlet — ловит и спрашивает резолверы исключений
    //   → ищет @ExceptionHandler, подходящий по типу исключения
    //   → находит handleNotFound(...)
    //   → вызывает его, получает ProblemDetail
    //   → сериализует в JSON и пишет в ответ
    @ExceptionHandler({ArticleNotFoundException.class, FavoriteNotFoundException.class})
    public ProblemDetail handleNotFound(RuntimeException e) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        problem.setTitle("Not found");
        problem.setDetail(e.getMessage());
        return problem;
    }

    @ExceptionHandler(FavoriteAlreadyExistsException.class)
    public ProblemDetail handleFavoriteAlreadyExists(FavoriteAlreadyExistsException e) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problem.setTitle("Already in favorites");
        problem.setDetail(e.getMessage());
        return problem;
    }

    // Ответ «email уже занят» позволяет любому проверить, зарегистрирован ли конкретный человек. Это называется user enumeration
    // Злоумышленник берёт базу из миллиона утёкших адресов, прогоняет их через вашу регистрацию и получает список тех,
    // кто точно пользуется вашим сервисом. Дальше по этому списку идёт фишинг или перебор паролей
    // Большие сервисы делают так: ответ на регистрацию всегда одинаковый, независимо от того, занята почта или нет: 200  "Мы
    // отправили письмо на указанный адрес. Проверьте почту." А вот содержимое письма уже разное:
    // Почта свободна → письмо со ссылкой «Подтвердите регистрацию».
    // Почта занята → письмо вида «Кто-то пытался зарегистрироваться с вашим адресом. Если это были вы — вот ссылка для входа или восстановления пароля».
    @ExceptionHandler(EmailAlreadyTakenException.class)
    public ProblemDetail handleEmailAlreadyTaken(EmailAlreadyTakenException e) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.CONFLICT);
        problem.setTitle("Email is already taken");
        problem.setDetail(e.getMessage());
        return problem;
    }

    // 401 и 403 приходят сюда не из контроллеров, а из фильтров Spring Security: SecurityConfig передаёт их
    // в HandlerExceptionResolver, а тот находит эти методы так же, как любые другие @ExceptionHandler.
    //
    // 401 называется Unauthorized, хотя по смыслу это «не аутентифицирован»: историческая путаница в HTTP.
    // Текст ответа общий и не повторяет e.getMessage(): клиенту достаточно знать, что токен нужен или не подошёл.
    // Подробности (истёк, неверная подпись) уже есть в заголовке WWW-Authenticate.
    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException e) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.UNAUTHORIZED);
        problem.setTitle("Unauthorized");
        problem.setDetail("A valid bearer token is required to access this resource.");
        return problem;
    }

    // 403 Forbidden: кто ты, известно, но это действие тебе не разрешено. Понадобится на шаге 7 для роли ADMIN.
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException e) {
        ProblemDetail problem = ProblemDetail.forStatus(HttpStatus.FORBIDDEN);
        problem.setTitle("Forbidden");
        problem.setDetail("You do not have permission to access this resource.");
        return problem;
    }
}