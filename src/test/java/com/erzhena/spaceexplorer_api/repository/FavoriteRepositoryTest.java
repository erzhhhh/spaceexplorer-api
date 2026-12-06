package com.erzhena.spaceexplorer_api.repository;

import com.erzhena.spaceexplorer_api.TestcontainersConfiguration;
import com.erzhena.spaceexplorer_api.entity.Article;
import com.erzhena.spaceexplorer_api.entity.Favorite;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class FavoriteRepositoryTest {

    @Autowired
    FavoriteRepository favoriteRepository;

    @Autowired
    ArticleRepository articleRepository;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void cleanDb() {
        favoriteRepository.deleteAll();
        articleRepository.deleteAll();
    }

    @Test
    void savesFavoriteWithCreationTime() {
        Article article = articleRepository.save(article(1L));

        Favorite saved = favoriteRepository.saveAndFlush(favorite(article, "Read later"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(favoriteRepository.existsByArticleId(1L)).isTrue();
        assertThat(favoriteRepository.existsByArticleId(2L)).isFalse();
    }

    @Test
    void uniqueConstraintRejectsSecondFavoriteForSameArticle() {
        Article article = articleRepository.save(article(1L));
        favoriteRepository.saveAndFlush(favorite(article, null));

        assertThatThrownBy(() -> favoriteRepository.saveAndFlush(favorite(article, null)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void foreignKeyRejectsUnknownArticle() {
        // Plain SQL goes straight to the database, so only the FK can reject it
        assertThatThrownBy(() -> jdbc.update("INSERT INTO favorite (article_id) VALUES (999)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void findAllByLoadsArticlesAndSortsNewestFirst() {
        Article first = articleRepository.save(article(1L));
        Article second = articleRepository.save(article(2L));
        favoriteRepository.saveAndFlush(favorite(first, null));
        favoriteRepository.saveAndFlush(favorite(second, null));

        // Called outside a transaction: if the article were not fetched with the
        // entity graph, reading its title would throw LazyInitializationException
        List<Favorite> result = favoriteRepository.findAllBy(
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createdAt", "id"))
        ).getContent();

        assertThat(result)
                .extracting(favorite -> favorite.getArticle().getTitle())
                .containsExactly("Title 2", "Title 1");
    }

    @Test
    void deletingArticleCascadesToFavorite() {
        Article article = articleRepository.save(article(1L));
        favoriteRepository.saveAndFlush(favorite(article, null));

        articleRepository.deleteById(1L);

        assertThat(favoriteRepository.count()).isZero();
    }

    private Favorite favorite(Article article, String note) {
        Favorite favorite = new Favorite();
        favorite.setArticle(article);
        favorite.setNote(note);
        return favorite;
    }

    private Article article(Long id) {
        Article article = new Article();
        article.setId(id);
        article.setTitle("Title " + id);
        article.setUrl("https://example.com/" + id);
        article.setNewsSite("NASA");
        article.setPublishedAt(Instant.parse("2026-09-01T10:00:00Z"));
        article.setUpdatedAt(Instant.parse("2026-09-01T10:00:00Z"));
        return article;
    }
}
