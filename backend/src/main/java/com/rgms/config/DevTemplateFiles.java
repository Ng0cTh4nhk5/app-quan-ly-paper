package com.rgms.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Chỉ môi trường dev/test (profile {@code devdata}): seed {@code db/dev/R__dev_seed.sql} tạo 5 biểu mẫu trỏ tới
 * {@code /storage/templates/<tên>}; component này chép tệp mẫu tương ứng từ {@code classpath:dev-templates/}
 * vào {@code {app.upload.dir}/templates/} để "Tải mẫu" chạy được. Không ghi đè tệp đã có.
 */
@Slf4j
@Component
@Profile("devdata")
public class DevTemplateFiles implements ApplicationRunner {

    @Value("${app.upload.dir:./uploads}")
    private String uploadRoot;

    @Override
    public void run(ApplicationArguments args) throws IOException {
        Path dir = Paths.get(uploadRoot).toAbsolutePath().normalize().resolve("templates");
        Resource[] files = new PathMatchingResourcePatternResolver().getResources("classpath:dev-templates/*");
        int copied = 0;
        for (Resource r : files) {
            String name = r.getFilename();
            if (name == null) continue;
            Path target = dir.resolve(name);
            if (Files.exists(target)) continue;
            Files.createDirectories(dir);
            try (InputStream in = r.getInputStream()) {
                Files.copy(in, target);
            }
            copied++;
        }
        if (copied > 0) log.info("Dev seed: chép {} tệp biểu mẫu mẫu vào {}", copied, dir);
    }
}
