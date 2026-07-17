package com.jula.generator;

import com.jula.generator.cli.JulaCliRunner;
import com.jula.generator.config.JulaProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ConfigurableApplicationContext;

@SpringBootApplication
@EnableConfigurationProperties(JulaProperties.class)
public class JulaGeneratorApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = SpringApplication.run(JulaGeneratorApplication.class, args);
        int exitCode = context.getBean(JulaCliRunner.class).getExitCode();
        int springExitCode = SpringApplication.exit(context, () -> exitCode);
        if (!Boolean.getBoolean("jula.no-system-exit")) {
            System.exit(springExitCode);
        }
    }
}
