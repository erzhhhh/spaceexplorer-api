package com.erzhena.spaceexplorer_api.repository;

import com.erzhena.spaceexplorer_api.TestcontainersConfiguration;
import com.erzhena.spaceexplorer_api.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class UserRepositoryTest {

    @Autowired
    UserRepository userRepository;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void cleanDb() {
        userRepository.deleteAll();
    }

    @Test
    void savesUserWithDefaultRoleUser() {
        User saved = userRepository.saveAndFlush(user());

        String roleInDb = jdbc.queryForObject("SELECT role FROM users WHERE id = ?", String.class, saved.getId());
        assertThat(roleInDb).isEqualTo("USER");
    }

    @Test
    void rejectsDuplicateEmail() {
        // Вы использовали saveAndFlush, и вот почему без него тест мог бы не сработать. save только кладёт сущность в persistence context,
        // а INSERT Hibernate может отправить в базу позже, при коммите транзакции. Тогда исключение вылетело бы вне лямбды в assertThatThrownBy,
        // и тест упал бы по непонятной причине. saveAndFlush отправляет INSERT сразу, поэтому нарушение UNIQUE происходит именно там, где его ждут.
        userRepository.saveAndFlush(user());

        assertThatThrownBy(() -> userRepository.saveAndFlush(user()))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private User user() {
        User user = new User();
        user.setEmail("nna@example.com");
        user.setPasswordHash("password");
        return user;
    }
}
