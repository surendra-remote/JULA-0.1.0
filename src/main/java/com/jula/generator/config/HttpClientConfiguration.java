package com.jula.generator.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class HttpClientConfiguration {

    @Bean
    HttpClient julaHttpClient(JulaProperties properties) {
        Duration timeout = properties.llm().timeout() == null
                ? Duration.ofSeconds(120)
                : properties.llm().timeout();
        return HttpClient.newBuilder()
                .connectTimeout(timeout)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }
}
