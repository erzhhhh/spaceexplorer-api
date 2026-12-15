package com.erzhena.spaceexplorer_api.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class SnapiConfig {

    // Базовый адрес берётся из application.yaml: https://api.spaceflightnewsapi.net/v4.
    // @Bean - создание бина класса из чужой библиотеки, потому что мы не можем навесить @Component в чужой библиотеке
    @Bean
    public RestClient snapiRestClient(RestClient.Builder builder,
                                      @Value("${snapi.base-url}") String baseUrl) {
        return builder.baseUrl(baseUrl).build();
    }
}
