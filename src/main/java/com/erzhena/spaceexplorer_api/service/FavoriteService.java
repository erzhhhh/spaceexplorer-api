package com.erzhena.spaceexplorer_api.service;

import com.erzhena.spaceexplorer_api.dto.CreateFavoriteRequest;
import com.erzhena.spaceexplorer_api.dto.FavoriteResponse;
import com.erzhena.spaceexplorer_api.dto.SliceResponse;
import com.erzhena.spaceexplorer_api.dto.UpdateFavoriteRequest;
import com.erzhena.spaceexplorer_api.entity.Article;
import com.erzhena.spaceexplorer_api.entity.Favorite;
import com.erzhena.spaceexplorer_api.exception.ArticleNotFoundException;
import com.erzhena.spaceexplorer_api.exception.FavoriteAlreadyExistsException;
import com.erzhena.spaceexplorer_api.exception.FavoriteNotFoundException;
import com.erzhena.spaceexplorer_api.repository.ArticleRepository;
import com.erzhena.spaceexplorer_api.repository.FavoriteRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FavoriteService {

    private final FavoriteRepository favoriteRepository;
    private final ArticleRepository articleRepository;

    public FavoriteService(FavoriteRepository favoriteRepository, ArticleRepository articleRepository) {
        this.favoriteRepository = favoriteRepository;
        this.articleRepository = articleRepository;
    }

    @Transactional(readOnly = true) // Отключение snapshot и dirty checking
    public SliceResponse<FavoriteResponse> getByOffset(Pageable pageable) {
        Slice<FavoriteResponse> slices = favoriteRepository.findAllBy(pageable).map(FavoriteResponse::from);
        return SliceResponse.from(slices);
    }

    @Transactional(readOnly = true) // Отключение snapshot и dirty checking
    public FavoriteResponse getById(Long id) {
        return FavoriteResponse.from(findOrThrow(id));
    }

    // @Transactional можно не писать, тогда каждый запрос к базе выполнится в своей маленькой транзакции. Если оставить, то
    // все три запроса идут через одно соединение БД и одну транзакцию
    //
    // 1. Проверка статьи. articleRepository.findById(...): если статьи нет, выбрасывается ArticleNotFoundException, и GlobalExceptionHandler превращает его в 404.
    // 2. Быстрая проверка на дубль. existsByArticleId(...): если статья уже в избранном, выбрасывается FavoriteAlreadyExistsException, ответ 409.
    // 3. Создание сущности. new Favorite() с заполненными article и note. id выдаст база (IDENTITY + BIGSERIAL), createdAt заполнит Hibernate (@CreationTimestamp).
    // 4. saveAndFlush. INSERT уходит в базу сразу. Если два одновременных запроса оба прошли шаг 2, второй упрётся в UNIQUE (article_id) и получит DataIntegrityViolationException.
    // Сервис ловит его и тоже превращает в 409. Без flush ошибка вылетела бы позже, при коммите, то есть уже за пределами try.
    // 5. Ответ. FavoriteResponse.from(...) превращает сущность в DTO с вложенной ArticleResponse. Ленивая загрузка здесь не мешает: статья уже загружена на шаге 1.
    @Transactional
    public FavoriteResponse create(CreateFavoriteRequest request) {
        Article article = articleRepository.findById(request.articleId())
                .orElseThrow(() -> new ArticleNotFoundException(request.articleId()));

        if (favoriteRepository.existsByArticleId(article.getId())) {
            throw new FavoriteAlreadyExistsException(article.getId());
        }

        Favorite favorite = new Favorite();
        favorite.setArticle(article);
        favorite.setNote(request.note());

        try {
            // flush sends the INSERT now, so a constraint violation surfaces here
            // and not later at commit time, outside this try block
            return FavoriteResponse.from(favoriteRepository.saveAndFlush(favorite));
        } catch (DataIntegrityViolationException e) {
            throw new FavoriteAlreadyExistsException(article.getId());
        }
    }

    // 1. Найти запись по id. Если её нет, будет FavoriteNotFoundException, и клиент получит 404.
    // 2. Поменять заметку в объекте.
    // 3. Вернуть обновлённую запись в виде DTO.
    //
    // Где же сохранение? Здесь нет save()
    // Это самое интересное место. Всё дело в @Transactional и в том, как работает Hibernate:
    //   - Объект, который Hibernate достал из базы внутри транзакции, он запоминает и следит за ним.
    //   - При загрузке Hibernate делает «снимок» объекта: note = "почитать позже".
    //   - В конце метода транзакция завершается, и Hibernate сравнивает объект со снимком: «ага, note изменилась».
    //   - Он сам отправляет в базу UPDATE favorite SET note = ... WHERE id = 42.
    // Этот механизм называется dirty checking («проверка на изменения»). Вызов save() здесь был бы лишним: он ничего не добавит.
    @Transactional
    public FavoriteResponse updateNote(Long id, UpdateFavoriteRequest request) {
        Favorite favorite = findOrThrow(id);
        // No save() call: the entity is managed, Hibernate writes the change on commit (dirty checking)
        favorite.setNote(request.note());
        return FavoriteResponse.from(favorite);
    }

    // Найти запись. Если её нет, будет FavoriteNotFoundException, а GlobalExceptionHandler превратит его в 404.
    // Удалить. Hibernate отправит в базу DELETE FROM favorite WHERE id = 42.
    // Без поиска удаление несуществующей записи прошло бы молча, и клиент получил бы «успешно», хотя удалять было нечего. Предварительный поиск позволяет честно ответить 404.
    // Важно: удаляется только запись из избранного. Статья остаётся в базе. Удаляется только строка в таблице favorite, то есть отметка «эта статья в избранном».
    //    Обратная связь работает иначе. Если удалить статью, база сама удалит связанную запись из избранного (ON DELETE CASCADE в миграции).
    @Transactional
    public void delete(Long id) {
        Favorite favorite = favoriteRepository.findById(id)
                .orElseThrow(() -> new FavoriteNotFoundException(id));
        favoriteRepository.delete(favorite);
    }

    private Favorite findOrThrow(Long id) {
        return favoriteRepository.findWithArticleById(id)
                .orElseThrow(() -> new FavoriteNotFoundException(id));
    }
}
