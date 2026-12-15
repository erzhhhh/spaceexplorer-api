package com.erzhena.spaceexplorer_api.client;

import com.erzhena.spaceexplorer_api.client.dto.SnapiArticle;
import com.erzhena.spaceexplorer_api.client.dto.SnapiArticlesResponse;
import com.erzhena.spaceexplorer_api.exception.SnapiUnavailableException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

//SnapiClient — это «переводчик» между вашим приложением и внешним API Spaceflight News (SNAPI). Только этот класс знает, как туда ходить.
//Остальной код просто вызывает fetchArticles(20) и получает готовый список статей.
@Component
public class SnapiClient {

    // RestClient — HTTP-клиент из Spring, аналог OkHttp или Retrofit. Сам SnapiClient его не создаёт, клиент приходит через конструктор. Создаётся он в SnapiConfig
    private final RestClient restClient;

    // Объект RestClient для snapi инженктится по квалифайеру. Если будут другие провайдеры restclients, то спутать нельяза, ведь есть квалифайер
    public SnapiClient(@Qualifier("snapiRestClient") RestClient restClient) {
        this.restClient = restClient;
    }

    public List<SnapiArticle> fetchArticles(int limit) {
        try {
            SnapiArticlesResponse response = restClient.get() // GET-запрос
                    .uri("/articles/?limit={limit}", limit)   // к baseUrl + /articles/?limit=20
                    .retrieve()                               // выполнить
                    .body(SnapiArticlesResponse.class);       // JSON → Java-объект
            return response == null ? List.of() : response.results();
        } catch (RestClientException e) {
            // Любая проблема с HTTP (нет сети, таймаут, ответ 500, кривой JSON) превращается в ваше собственное исключение SnapiUnavailableException.
            // Дальше GlobalExceptionHandler ловит его и отвечает клиенту 503 Service Unavailable с понятным текстом «News source unavailable».
            throw new SnapiUnavailableException("Failed to fetch articles from SNAPI", e);
            // Зачем подменять исключение:
            //  - Сервису не нужно знать про RestClientException и детали HTTP. Он видит одно понятное исключение: «SNAPI недоступен».
            //  - Исходная ошибка не теряется, она передана как cause и попадает в лог.
        }
    }
}
