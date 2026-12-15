package com.erzhena.spaceexplorer_api.controller;

import com.erzhena.spaceexplorer_api.service.ArticleService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin")
// Без этой аннотации Swagger не узнал бы, что эндпоинту нужен ключ, и отправлял бы запрос без заголовка. В ответ приходил бы 401.
// Аннотация стоит на классе, поэтому действует на все методы контроллера. Её можно поставить и на отдельный метод, если ключ нужен только ему
@SecurityRequirement(name = "apiKey")
public class ImportController {

    private final ArticleService service;

    public ImportController(ArticleService service) {
        this.service = service;
    }

    // POST здесь выбран правильно, хотя тела у запроса нет. HTTP-метод выбирают по тому, что запрос делает с сервером, а наличие тела на выбор не влияет.
    // POST /api/admin/import (ImportController.java:22) меняет состояние: забирает статьи из SNAPI и сохраняет их в БД. Поэтому:
    //  - GET не подходит. По спецификации HTTP он должен быть безопасным, то есть ничего не менять на сервере. Его свободно повторяют браузеры, прокси,
    //  краулеры и prefetch, а ответ может закешироваться. Если бы импорт висел на GET, его мог бы случайно запустить, например, бот, обходящий ссылки.
    //  - PUT не подходит. Он означает «положить этот ресурс по этому URI» и должен быть идемпотентным. У нас нет ресурса, который мы кладём,
    //  а каждый вызов может сохранить новые статьи, поэтому результат повторов разный.
    //  - POST подходит. Он означает «выполни действие», не обязан быть идемпотентным, и тело для него необязательно. Для ручного
    //  запуска операции на сервере (/import, /sync, /recalculate) POST без тела — общепринятая практика.
    @PostMapping("/import")
    public int importArticles() {
        return service.importFromSnapi(20);
    }
}
