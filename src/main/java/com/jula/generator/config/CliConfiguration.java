package com.jula.generator.config;

import com.jula.generator.cli.JulaCommand;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CliConfiguration {
    @Bean
    JulaCommand julaCommand() {
        return new JulaCommand();
    }
}
