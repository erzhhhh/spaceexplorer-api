package com.erzhena.spaceexplorer_api.controller;

import com.erzhena.spaceexplorer_api.dto.ArticleResponse;
import com.erzhena.spaceexplorer_api.dto.SliceResponse;
import com.erzhena.spaceexplorer_api.service.ArticleService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/articles")
@Tag(name = "Articles (offset pagination)")
public class ArticleController {

    private final ArticleService service;

    public ArticleController(ArticleService service) {
        this.service = service;
    }

    // "Дай мне страницу №5 по 20 элементов"
    // Pageable — это интерфейс Spring Data. Он описывает, какую часть данных нужно получить: номер страницы, её размер и сортировку. Это запрос
    // страницы. Данные возвращаются как Slice или Page.
    // @ParameterObject — она нужна только для документации в Swagger - Swagger показывает поля объекта как отдельные query-параметры, а не как один параметр-объект.
    // @PageableDefault задает значения на случай, если клиент параметры не прислал
    @GetMapping
    public SliceResponse<ArticleResponse> getByOffset(
            @ParameterObject
            @PageableDefault(size = 20, sort = {"publishedAt", "id"}, direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return service.getByOffset(pageable);
    }
}