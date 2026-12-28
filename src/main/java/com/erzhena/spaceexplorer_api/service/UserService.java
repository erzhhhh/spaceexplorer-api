package com.erzhena.spaceexplorer_api.service;

import com.erzhena.spaceexplorer_api.dto.CreateRegisterRequest;
import com.erzhena.spaceexplorer_api.dto.UserResponse;
import com.erzhena.spaceexplorer_api.entity.User;
import com.erzhena.spaceexplorer_api.exception.EmailAlreadyTakenException;
import com.erzhena.spaceexplorer_api.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(CreateRegisterRequest request) {
        // toLowerCase() без аргумента берёт язык из настроек компьютера, на котором запущена программа. В турецком языке большая I
        // превращается не в i, а в ı — без точки. Это другая буква. Locale.ROOT означает «без привязки к языку». Он всегда
        // делает I → i, на любом сервере
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);

        boolean exists = userRepository.existsByEmail(normalizedEmail);
        if (exists) {
            throw new EmailAlreadyTakenException(normalizedEmail);
        }

        User user = new User();
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));

        try {
            // Здесь saveAndFlush, а не save, именно ради этого catch. save только помещает объект в контекст персистентности, а
            // запрос в базу уйдёт при коммите транзакции — уже после выхода из метода, где перехватить ошибку нечем.
            // saveAndFlush отправляет INSERT сразу, внутри try

            return UserResponse.from(userRepository.saveAndFlush(user));
        } catch (DataIntegrityViolationException e) {
            // Зачем этот шаг нужен, если на шаге 2 мы уже проверили email? Потому что между проверкой и вставкой есть зазор во времени.
            throw new EmailAlreadyTakenException(normalizedEmail);
        }
    }
}
