package com.erzhena.spaceexplorer_api.dto;

import org.springframework.data.domain.Slice;

import java.util.List;

// SliceResponse<T> — это ваш DTO для ответа API. Он переводит внутренний Slice из Spring Data в простой и стабильный JSON для клиента.
// record (Java 16+) — короткая запись неизменяемого класса с данными. Компилятор сам создаёт:
//  - private final поля content, page, size, last;
//  - конструктор со всеми полями;
//  - методы доступа content(), page() и т.д. (без префикса get);
//  - equals, hashCode, toString.
// Сеттеров нет, после создания объект не меняется. Для DTO это как раз то, что нужно.

// T и E — это просто имена-заглушки для типа. Как переменная, только вместо значения в ней хранится тип.
// Без них пришлось бы писать отдельный класс под каждый тип:
// - public record SliceResponseOfUser(List<User> content, int page, ...) {}
// - public record SliceResponseOfOrder(List<Order> content, int page, ...) {}
// С <T> — один класс на все типы.
public record SliceResponse<T>(
        List<T> content,
        int page,
        int size,
        boolean last
) {
    // Почему в методе E, а не T?
    // Метод static. У статического метода нет доступа к T класса — T существует только у экземпляра. Поэтому метод объявляет
    // свой собственный параметр типа: <E> перед возвращаемым типом.
    // Это фабричный метод — альтернативный способ создать объект. Статический, потому что вызывается до того, как объект существует.
    // Лежит он внутри SliceResponse, потому что это код про создание SliceResponse. Логика и класс в одном файле. Это обычная
    // практика для DTO: правило конвертации «сущность → DTO» живёт в самом DTO.
    public static <E> SliceResponse<E> from(Slice<E> slice) {
        return new SliceResponse<>(
                slice.getContent(),
                slice.getNumber(),
                slice.getSize(),
                slice.isLast()
        );
    }
}