package com.erzhena.spaceexplorer_api.controller;

import com.erzhena.spaceexplorer_api.dto.CreateFavoriteRequest;
import com.erzhena.spaceexplorer_api.dto.FavoriteResponse;
import com.erzhena.spaceexplorer_api.dto.SliceResponse;
import com.erzhena.spaceexplorer_api.dto.UpdateFavoriteRequest;
import com.erzhena.spaceexplorer_api.service.FavoriteService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping("/api/favorites")
@Tag(name = "Favorites")
public class FavoriteController {

    private final FavoriteService service;

    public FavoriteController(FavoriteService service) {
        this.service = service;
    }

    // Метод возвращает список избранного страницами: по 20 записей, сначала новые.
    // @ParameterObject — она нужна только для документации в Swagger - Swagger показывает поля объекта как отдельные query-параметры, а не как один параметр-объект.
    // @PageableDefault задает значения на случай, если клиент параметры не прислал
    @GetMapping
    public SliceResponse<FavoriteResponse> getByOffset(
            @ParameterObject
            @PageableDefault(size = 20, sort = {"createdAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.getByOffset(pageable);
    }

    @GetMapping("/{id}")
    public FavoriteResponse getById(@PathVariable Long id) {
        return service.getById(id);
    }

    // Этот метод обрабатывает POST /api/favorites: добавляет статью в избранное и возвращает 201 Created с заголовком Location.
    // @RequestBody: Jackson читает JSON из тела запроса и превращает его в record CreateFavoriteRequest(Long articleId, String note).
    // Если JSON битый, Spring выбрасывает HttpMessageNotReadableException, и клиент получает 400.
    // @Valid запускает Bean Validation по аннотациям record'а:
    //    @NotNull articleId: без articleId запрос отклоняется;
    //    @Size(max = 500) note: заметка не длиннее 500 символов. Это совпадает с VARCHAR(500) в V3, поэтому до базы слишком длинная строка не дойдёт.
    // При ошибке валидации выбрасывается MethodArgumentNotValidException, и ответ — 400. Метод контроллера при этом даже не вызывается.

    // - fromCurrentRequest() берёт URL текущего запроса (http://host/api/favorites), .path("/{id}") добавляет к нему /{id}, а
    // buildAndExpand подставляет id. Получается, например, http://host/api/favorites/42.
    //  - ResponseEntity.created(location) задаёт статус 201 и заголовок Location: .../api/favorites/42. По этому адресу клиент сразу может вызвать GET /{id}.
    //  - В теле ответа (ResponseEntity) лежит сам созданный ресурс(FavoriteResponse), чтобы клиенту не нужен был лишний GET.
    @PostMapping
    public ResponseEntity<FavoriteResponse> create(@Valid @RequestBody CreateFavoriteRequest request) {
        FavoriteResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    // Меняет заметку у записи в избранном. Это единственное, что в ней можно изменить.
    // Как выглядит запрос:
    //    PATCH /api/favorites/42
    //    {"note": "перечитать на выходных"}

    // @PatchMapping("/{id}"): метод отвечает на PATCH /api/favorites/что-то.
    // @PathVariable Long id: берёт 42 из адреса и кладёт в переменную id.
    // @RequestBody: превращает JSON из тела запроса в объект UpdateFavoriteRequest.
    // @Valid: проверяет, что заметка не длиннее 500 символов (@Size(max = 500)). Если длиннее, ответ будет 400, и дальше запрос не пойдёт.
    @PatchMapping("/{id}")
    public FavoriteResponse updateNote(@PathVariable Long id, @Valid @RequestBody UpdateFavoriteRequest request) {
        return service.updateNote(id, request);
    }

    // Как выглядит запрос:
    //    DELETE /api/favorites/42

    // @DeleteMapping("/{id}"): метод отвечает на DELETE /api/favorites/что-то.
    // @PathVariable Long id: берёт 42 из адреса.
    // void: метод ничего не возвращает. После удаления возвращать нечего, записи больше нет.
    // @ResponseStatus(HttpStatus.NO_CONTENT): без этой аннотации Spring ответил бы 200 OK с пустым телом. Код 204 точнее говорит: «успешно, тела нет». Для удаления это общепринятый ответ

    // - Контроллер решает, какой код вернуть, когда всё прошло хорошо.
    // - GlobalExceptionHandler решает, какой код вернуть, когда что-то пошло не так (вылетело исключение).
    // В методе delete эти роли тоже разделены:
    //    DELETE /api/favorites/42
    //     ├─ запись есть → удалили → 204       ← это решает контроллер (@ResponseStatus)
    //     └─ записи нет  → исключение → 404    ← это решает GlobalExceptionHandler
    // Обработчик ошибок вызывается только если вылетело исключение. При успешном удалении исключения нет, и до GlobalExceptionHandler дело не доходит. Поэтому успешный код указан в контроллере.
    // @ResponseStatus — простой способ, когда код всегда один и тот же и больше ничего настраивать не нужно. В delete так и есть: при успехе всегда 204 и пустой ответ.
    // ResponseEntity нужен, когда кроме кода надо задать что-то ещё. В create нужен заголовок Location с id новой записи, а id становится известен только во время выполнения
    // метода. Аннотацией такое не сделать.
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
