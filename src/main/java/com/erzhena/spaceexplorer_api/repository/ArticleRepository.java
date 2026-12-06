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
