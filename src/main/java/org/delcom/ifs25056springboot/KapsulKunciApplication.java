package org.delcom.ifs25056springboot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

import java.io.IOException;
import java.nio.file.Path;

@SpringBootApplication
public class KapsulKunciApplication {
    public static void main(String[] args) {
        start(Path.of(".env"), args);
    }

    static ConfigurableApplicationContext start(Path envFile, String[] args) {
        try {
            DotEnv.load(envFile);
        } catch (IOException ex) {
            throw new IllegalStateException("Gagal membaca konfigurasi .env", ex);
        }
        return SpringApplication.run(KapsulKunciApplication.class, args);
    }
}
