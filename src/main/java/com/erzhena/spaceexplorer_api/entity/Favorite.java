package com.erzhena.spaceexplorer_api.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

@Entity
@Getter
@Setter
public class Favorite {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String note;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    // @OneToOne говорит, что это не обычное поле, а связь с другой сущностью: у каждого Favorite одна Article.
    // @JoinColumn говорит Hibernate, в какой колонке таблицы лежит ссылка на статью. Проблема, которую он решает:
    // В Java поле выглядит так:
    //    private Article article;   // целый объект статьи
    // А в базе целый объект в ячейку не положишь. В таблице favorite хранится только номер статьи (описано в flyway scheme):
    // Hibernate нужно знать, какая колонка соответствует полю article. Это и сообщает аннотация:
    //    @JoinColumn(name = "article_id")
    //    То есть: «поле article хранится в колонке article_id».
    // Что происходит при работе
    // - Сохранение: favorite.setArticle(статья №123) → Hibernate записывает в колонку article_id число 123.
    // - Чтение: Hibernate видит в article_id число 123 → находит статью №123 → кладёт её в поле article.
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "article_id")
    private Article article;
}
