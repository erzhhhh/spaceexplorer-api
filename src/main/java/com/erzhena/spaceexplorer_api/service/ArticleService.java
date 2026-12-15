package com.erzhena.spaceexplorer_api.service;

import com.erzhena.spaceexplorer_api.client.SnapiClient;
import com.erzhena.spaceexplorer_api.client.dto.SnapiArticle;
import com.erzhena.spaceexplorer_api.dto.ArticleCursor;
import com.erzhena.spaceexplorer_api.dto.ArticleResponse;
import com.erzhena.spaceexplorer_api.dto.CursorResponse;
import com.erzhena.spaceexplorer_api.dto.SliceResponse;
import com.erzhena.spaceexplorer_api.entity.Article;
import com.erzhena.spaceexplorer_api.repository.ArticleRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service // @Inject constructor --- это бин
public class ArticleService {

    private final ArticleRepository repository;
    private final SnapiClient snapiClient;

    public ArticleService(ArticleRepository repository, SnapiClient snapiClient) {
        this.repository = repository;
        this.snapiClient = snapiClient;
    }

    @Transactional(readOnly = true) // Отключение snapshot и dirty checking
    public SliceResponse<ArticleResponse> getByOffset(Pageable pageable) {
        Slice<ArticleResponse> slice = repository.findAllBy(pageable)
                .map(ArticleResponse::from);

        return SliceResponse.from(slice);
    }

    @Transactional(readOnly = true) // Отключение snapshot и dirty checking
    public CursorResponse<ArticleResponse> getByCursor(String cursor, int size) {
        // Запрашивается на одну строку больше, тот же приём, что у Slice. Если пришла лишняя строка, следующая страница есть.
        int limit = size + 1;

        // Без курсора берутся самые свежие статьи. С курсором он декодируется в (publishedAt, id) последней статьи, которую клиент уже видел, и выбираются статьи старше неё.
        List<Article> articles;
        if (cursor == null) {
            articles = repository.findLatest(limit);
        } else {
            ArticleCursor articleCursor = ArticleCursor.decode(cursor);
            articles = repository.findOlderThan(articleCursor.publishedAt(), articleCursor.id(), limit);
        }

        boolean hasNext = articles.size() > size;
        if (hasNext) {
            // Лишнюю строку отрезаем, она нужна была только для проверки
            articles = articles.subList(0, size);
        }

        String nextCursor = null;
        if (hasNext) {
            Article last = articles.getLast();
            // Курсор для следующего запроса строится из последней отданной статьи. Если следующей страницы нет, nextCursor = null, и клиент понимает, что лента закончилась.
            nextCursor = new ArticleCursor(last.getPublishedAt(), last.getId()).encode();
        }

        List<ArticleResponse> content = articles.stream().map(ArticleResponse::from).toList();

        return new CursorResponse<>(content, nextCursor);
    }

    // Метод скачивает до limit статей из внешнего API (SNAPI), сохраняет в БД только новые или обновлённые и возвращает, сколько статей сохранил.
    // Кто вызывает метод:
    // - ImportController: вручную, через POST /api/admin/import.
    // - ArticleImportScheduler: автоматически по таймеру.

    // @Transactional - Все сохранения выполняются в одной транзакции. Если на какой-то статье произойдёт ошибка, откатится весь
    // импорт, и в БД не останется половины данных (repository.saveAll(toSave))
    @Transactional
    public int importFromSnapi(int limit) {
        // Делается HTTP-запрос GET /articles/?limit=20 к SNAPI. Если SNAPI недоступен, клиент бросает SnapiUnavailableException, и контроллер отвечает 503.
        List<SnapiArticle> fetched = snapiClient.fetchArticles(limit);

        // Собрать их id
        List<Long> ids = fetched.stream()
                .map(SnapiArticle::id)
                .toList();

        // Узнать, какие из них уже есть в БД
        // Один запрос SELECT ... WHERE id IN (...) вместо 20 отдельных. Получается словарь «id → когда статья обновлялась у нас», например {101: 10:00, 102: 09:30}.
        Map<Long, Instant> known = repository.findAllById(ids).stream()
                .collect(Collectors.toMap(Article::getId, Article::getUpdatedAt));

        // Отобрать то, что нужно сохранить: либо статья новая, либо в SNAPI статья свежее (то есть изменилось поле updatedAt)
        List<Article> toSave = fetched.stream()
                .filter(dto -> isNewOrChanged(dto, known.get(dto.id())))
                .map(this::toEntity)
                .toList();

        repository.saveAll(toSave);
        return toSave.size();
    }

    private boolean isNewOrChanged(SnapiArticle dto, Instant knownUpdatedAt) {
        return knownUpdatedAt == null || dto.updatedAt().isAfter(knownUpdatedAt);
    }

    private Article toEntity(SnapiArticle dto) {
        Article article = new Article();
        article.setId(dto.id());
        article.setTitle(dto.title());
        article.setUrl(dto.url());
        article.setImageUrl(dto.imageUrl());
        article.setNewsSite(dto.newsSite());
        article.setSummary(dto.summary());
        article.setPublishedAt(dto.publishedAt());
        article.setUpdatedAt(dto.updatedAt());
        return article;
    }
}