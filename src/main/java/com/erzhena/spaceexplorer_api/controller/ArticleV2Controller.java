package com.erzhena.spaceexplorer_api.controller;

import com.erzhena.spaceexplorer_api.dto.ArticleResponse;
import com.erzhena.spaceexplorer_api.dto.CursorResponse;
import com.erzhena.spaceexplorer_api.service.ArticleService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v2/articles")
@Tag(name = "Articles (cursor pagination)")
public class ArticleV2Controller {

    private final ArticleService service;

    public ArticleV2Controller(ArticleService service) {
        this.service = service;
    }

    // «Дай статьи после этой»
    // cursor — необязательный параметр. Без него клиент получает первую страницу (самые свежие статьи). Со строкой из предыдущего ответа — следующую.
    // size — 20 по умолчанию, допустимо от 1 до 100. Если передать ?size=500, будет 400 Bad Request.
    // @RequestParam — аннотация Spring, которая берёт значение из query-параметра URL и подставляет его в аргумент метода.
    // Query-параметры — это то, что идёт после ?: GET /users?page=2&size=20
    //                                                        ^^^^^^ ^^^^^^^
    @GetMapping
    public CursorResponse<ArticleResponse> getByCursor(
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return service.getByCursor(cursor, size);
    }
}