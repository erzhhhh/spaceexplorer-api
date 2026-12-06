package com.erzhena.spaceexplorer_api.repository;

import com.erzhena.spaceexplorer_api.entity.Favorite;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FavoriteRepository extends JpaRepository<Favorite, Long> {

    // article.id is resolved through the @OneToOne association
    boolean existsByArticleId(Long articleId);

    // Without the entity graph the list would run 1 query for favorites
    // plus 1 query per favorite for its article (the N+1 problem)
    @EntityGraph(attributePaths = "article")
    Slice<Favorite> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = "article")
    Optional<Favorite> findWithArticleById(Long id);
}
