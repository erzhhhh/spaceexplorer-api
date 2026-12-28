package com.erzhena.spaceexplorer_api.service;

import com.erzhena.spaceexplorer_api.dto.CreateRegisterRequest;
import com.erzhena.spaceexplorer_api.dto.UserResponse;
import com.erzhena.spaceexplorer_api.entity.User;
import com.erzhena.spaceexplorer_api.exception.EmailAlreadyTakenException;
import com.erzhena.spaceexplorer_api.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Сами по себе @Mock и @InjectMocks ничего не делают. Это просто пометки на полях — как стикеры. JUnit про Mockito ничего не
// знает и эти стикеры не читает. @ExtendWith(MockitoExtension.class) подключает Mockito к запуску теста. Теперь перед
// каждым тестовым методом кто-то проходит по полям, видит пометки и реально создаёт объекты. Без этой строки поля останутся null
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    UserRepository userRepository;

    @Mock
    PasswordEncoder passwordEncoder;

    // @Mock создаёт подделку, @InjectMocks создаёт настоящий объект и вставляет в него эти подделки.
    @InjectMocks
    UserService service;

    @Test
    void registerSavesEmailSavedTrimmedAndInLowerCase() {
        when(userRepository.existsByEmail("anna@example.com")).thenReturn(false);
        when(passwordEncoder.encode("qwerty123")).thenReturn("encodedPassword");
        when(userRepository.saveAndFlush(any())).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(7L);
            return saved;
        });

        CreateRegisterRequest createRegisterRequest = new CreateRegisterRequest(" aNNa@example.com ", "qwerty123");
        UserResponse response = service.register(createRegisterRequest);

        assertThat(response.email()).isEqualTo("anna@example.com");
    }

    // ArgumentCaptor — это класс из Mockito, который «ловит» аргументы, переданные в мок во время вызова метода. Нужен,
    // когда важно проверить не только что метод вызвали, но и с какими именно данными.

    // Чем отличается thenReturn от thenAnswer?
    // Пароль: хватает записанной фразы.
    //      when(passwordEncoder.encode("qwerty123")).thenReturn("encodedPassword");
    // Вы заранее знаете, что ответить: "encodedPassword". Это просто строка, её можно вписать сразу.
    // Сохранение пользователя: нужен помощник. Что делает настоящий saveAndFlush? Ему дают пользователя, он сохраняет его
    // и возвращает того же пользователя. Мы хотим, чтобы мок вёл себя так же: вернул того пользователя, которого ему дали.
    // Но этого пользователя создаёт сервис, внутри метода register:
    //      User user = new User();   // ← появляется только здесь, внутри сервиса
    // Когда вы в тесте пишете when(...), этого пользователя ещё не существует. Вписать его в thenReturn(...) нельзя, потому что в руках ничего нет.
    // Поэтому вместо готового ответа вы даёте инструкцию:
    //      .thenAnswer(invocation -> invocation.getArgument(0))
    // По-русски это значит: «когда тебя вызовут, возьми то, что тебе передали (аргумент номер 0, то есть первый), и верни это обратно».
    @Test
    void registerUserSavesHashedPassword() {
        when(userRepository.existsByEmail("anna@example.com")).thenReturn(false);
        when(passwordEncoder.encode("qwerty123")).thenReturn("encodedPassword");
        when(userRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        CreateRegisterRequest createRegisterRequest = new CreateRegisterRequest("anna@example.com", "qwerty123");
        service.register(createRegisterRequest);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());

        User saved = captor.getValue();
        assertThat(saved.getPasswordHash()).isEqualTo("encodedPassword");
    }

    @Test
    void registerExistingEmailThrowsException() {
        when(userRepository.existsByEmail("anna@example.com")).thenReturn(true);

        CreateRegisterRequest createRegisterRequest = new CreateRegisterRequest("anna@example.com", "qwerty123");

        assertThatThrownBy(() -> service.register(createRegisterRequest))
                .isInstanceOf(EmailAlreadyTakenException.class);
        verify(userRepository, never()).saveAndFlush(any());
    }
}