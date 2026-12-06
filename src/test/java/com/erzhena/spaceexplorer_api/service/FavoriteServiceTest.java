package com.erzhena.spaceexplorer_api.service;

import com.erzhena.spaceexplorer_api.dto.CreateFavoriteRequest;
import com.erzhena.spaceexplorer_api.dto.FavoriteResponse;
import com.erzhena.spaceexplorer_api.dto.UpdateFavoriteRequest;
import com.erzhena.spaceexplorer_api.entity.Article;
import com.erzhena.spaceexplorer_api.entity.Favorite;
import com.erzhena.spaceexplorer_api.exception.ArticleNotFoundException;
import com.erzhena.spaceexplorer_api.exception.FavoriteAlreadyExistsException;
import com.erzhena.spaceexplorer_api.exception.FavoriteNotFoundException;
import com.erzhena.spaceexplorer_api.repository.ArticleRepository;
import com.erzhena.spaceexplorer_api.repository.FavoriteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FavoriteServiceTest {

    @Mock
    FavoriteRepository favoriteRepository;

    @Mock
    ArticleRepository articleRepository;

    @InjectMocks
    FavoriteService service;

    @Test
    void createSavesFavoriteForExistingArticle() {
        Article article = article(1L);
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article));
        when(favoriteRepository.existsByArticleId(1L)).thenReturn(false);
        when(favoriteRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            Favorite saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });

        FavoriteResponse response = service.create(new CreateFavoriteRequest(1L, "Read later"));

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.note()).isEqualTo("Read later");
        assertThat(response.article().id()).isEqualTo(1L);
    }

    @Test
    void createThrowsWhenArticleMissing() {
        when(articleRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateFavoriteRequest(42L, null)))
                .isInstanceOf(ArticleNotFoundException.class);

        verify(favoriteRepository, never()).saveAndFlush(any());
    }

    @Test
    void createThrowsWhenAlreadyInFavorites() {
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article(1L)));
        when(favoriteRepository.existsByArticleId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CreateFavoriteRequest(1L, null)))
                .isInstanceOf(FavoriteAlreadyExistsException.class);

        verify(favoriteRepository, never()).saveAndFlush(any());
    }

    @Test
    void createTurnsConstraintViolationIntoConflict() {
        // Another request inserted the same article between the check and the INSERT
        when(articleRepository.findById(1L)).thenReturn(Optional.of(article(1L)));
        when(favoriteRepository.existsByArticleId(1L)).thenReturn(false);
        when(favoriteRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("uq_favorite_article"));

        assertThatThrownBy(() -> service.create(new CreateFavoriteRequest(1L, null)))
                .isInstanceOf(FavoriteAlreadyExistsException.class);
    }

    @Test
    void updateNoteChangesManagedEntity() {
        Favorite favorite = favorite(7L, "Old");
        when(favoriteRepository.findWithArticleById(7L)).thenReturn(Optional.of(favorite));

        FavoriteResponse response = service.updateNote(7L, new UpdateFavoriteRequest("New"));

        assertThat(response.note()).isEqualTo("New");
        assertThat(favorite.getNote()).isEqualTo("New");
        // Dirty checking writes the change, no explicit save
        verify(favoriteRepository, never()).save(any());
    }

    @Test
    void updateNoteThrowsWhenMissing() {
        when(favoriteRepository.findWithArticleById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateNote(99L, new UpdateFavoriteRequest("New")))
                .isInstanceOf(FavoriteNotFoundException.class);
    }

    @Test
    void deleteRemovesFavorite() {
        Favorite favorite = favorite(7L, null);
        when(favoriteRepository.findById(7L)).thenReturn(Optional.of(favorite));

        service.delete(7L);

        verify(favoriteRepository).delete(favorite);
    }

    @Test
    void deleteThrowsWhenMissing() {
        when(favoriteRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(FavoriteNotFoundException.class);

        verify(favoriteRepository, never()).delete(any());
    }

    private Favorite favorite(Long id, String note) {
        Favorite favorite = new Favorite();
        favorite.setId(id);
        favorite.setArticle(article(1L));
        favorite.setNote(note);
        favorite.setCreatedAt(Instant.parse("2026-09-05T12:00:00Z"));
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
