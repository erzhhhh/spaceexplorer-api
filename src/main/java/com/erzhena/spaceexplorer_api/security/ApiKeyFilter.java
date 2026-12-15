package com.erzhena.spaceexplorer_api.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

//Это охранник, который стоит перед админскими эндпоинтами и пропускает только тех, у кого есть правильный ключ.
//Запрос сначала проходит через цепочку фильтров и только потом попадает в контроллер:
//Клиент → [Фильтр 1] → [ApiKeyFilter] → [Фильтр N] → Контроллер
//Благодаря @Component Spring Boot сам находит фильтр и ставит его в эту цепочку.
@Component
public class ApiKeyFilter extends OncePerRequestFilter {

    private static final String HEADER = "X-Api-Key";

    private final String expectedKey;

    public ApiKeyFilter(@Value("${app.admin.api-key}") String expectedKey) {
        this.expectedKey = expectedKey;
    }

    // Решает, проверять ли запрос (shouldNotFilter)
    // Если путь не начинается с /api/admin, фильтр пропускает запрос без проверки. Публичные эндпоинты вроде /api/articles он не трогает.
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/admin");
    }

    // Берёт ключ из заголовка : String providedKey = request.getHeader("X-Api-Key");
    // Сравнивает его с правильным ключом
    // Правильный ключ берётся из настроек (app.admin.api-key) и передаётся в конструктор.
    //  Принимает решение
    //  - Ключа нет или он неверный → ответ 401 Unauthorized и return. До контроллера запрос не доходит.
    //  - Ключ верный → chain.doFilter(...), то есть запрос идёт дальше по цепочке.
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String providedKey = request.getHeader(HEADER);

        if (providedKey == null || !matches(providedKey)) {
            response.setStatus(HttpStatus.UNAUTHORIZED.value());
            return;
        }

        chain.doFilter(request, response);
    }

    // Зачем MessageDigest.isEqual, а не equals?
    // equals прекращает сравнение на первом несовпавшем символе, поэтому неверный ключ отвергается чуть быстрее или медленнее в зависимости от того,
    // сколько символов в начале совпало. Замеряя время ответа, атакующий теоретически может подбирать ключ по одному символу (это называется timing attack).
    // MessageDigest.isEqual тратит одинаковое время независимо от того, где ключи различаются.
    private boolean matches(String providedKey) {
        return MessageDigest.isEqual(
                expectedKey.getBytes(StandardCharsets.UTF_8),
                providedKey.getBytes(StandardCharsets.UTF_8)
        );
    }
}