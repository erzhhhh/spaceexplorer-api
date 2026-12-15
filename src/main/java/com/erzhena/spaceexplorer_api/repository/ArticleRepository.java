package com.erzhena.spaceexplorer_api.repository;

import com.erzhena.spaceexplorer_api.entity.Article;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

// ArticleRepository — да, бин. Но объявлен третьим способом:
// Spring Data сама находит интерфейсы, унаследованные от JpaRepository,
// и создаёт для них реализации. Ставить @Bean не надо, иначе получилось бы два.
public interface ArticleRepository extends JpaRepository<Article, Long> {

    // Почему не Page<Article> findAll(Pageable pageable)?
    // В JpaRepository уже есть Page<Article> findAll(Pageable pageable), и он всегда делает COUNT вторым запросом (благодаря ему Page ответить на вопрос
    // "Сколько всего записей"/"Сколько всего страниц"). Slice этого не делает и узнаёт о существовании следующей страницы, запрашивая на 1 элемент больше.
    // Объявить в интерфейсе ещё один findAll(Pageable), который возвращает Slice, нельзя: в Java методы не перегружаются только по типу возврата.
    // Поэтому метод назван иначе — findAllBy, и Spring Data видит в нём отдельный производный запрос, который возвращает Slice.
    // Page наследуется от Slice. Slice имеет на 2 поля меньше, чем Page(нет методов getTotalPages, getTotalElements)
    Slice<Article> findAllBy(Pageable pageable);

    @Query(value = """
            SELECT * FROM article
            ORDER BY published_at DESC, id DESC
            LIMIT :limit
            """,
            nativeQuery = true)
    List<Article> findLatest(@Param("limit") int limit);

    @Query(value = """
            SELECT * FROM article
            WHERE (published_at, id) < (CAST(:publishedAt AS timestamptz), :id)
            ORDER BY published_at DESC, id DESC
            LIMIT :limit
            """,
            nativeQuery = true)
    List<Article> findOlderThan(@Param("publishedAt") Instant publishedAt,
                                @Param("id") Long id,
                                @Param("limit") int limit);
}
