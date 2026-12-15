package com.erzhena.spaceexplorer_api.repository;

import com.erzhena.spaceexplorer_api.entity.Favorite;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    // Метод отвечает на вопрос «есть ли эта статья уже в избранном?» и возвращает true или false.
    // Тела у него нет, вы написали только объявление в интерфейсе. Реализацию Spring Data генерирует сам по имени метода.
    // Самое интересное здесь ArticleId. В entity Favorite нет поля articleId (этот репо работает с entity Favorite), есть поле article типа Article.
    // Spring Data действует так:
    //  1. Ищет в Favorite поле articleId. Такого нет.
    //  2. Разбивает имя по заглавным буквам: Article + Id.
    //  3. Находит в Favorite поле article, а в Article — поле id.
    //
    // Можно было бы написать так:
    //      favoriteRepository.findByArticleId(id).isPresent()
    // Но тогда Hibernate загрузит всю сущность Favorite: все поля, создаст объект и положит его в контекст. И всё это только ради ответа
    // «да/нет». existsBy ничего не загружает и сразу возвращает boolean.
    boolean existsByArticleId(Long articleId);

    // Зачем @EntityGraph. В Favorite связь со статьёй ленивая (LAZY). Без @EntityGraph было бы так:
    // - 1 запрос за 20 записей избранного;
    // - FavoriteResponse.from обращается к favorite.getArticle(), и для каждой записи уходит ещё один запрос за статьёй;
    // - итого 1 + 20 = 21 запрос. Это и есть проблема N+1.
    @EntityGraph(attributePaths = "article")
    Slice<Favorite> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = "article")
    Optional<Favorite> findWithArticleById(Long id);
}
