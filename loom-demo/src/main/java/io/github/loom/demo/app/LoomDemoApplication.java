package io.github.loom.demo.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "io.github.loom.demo")
public class LoomDemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(LoomDemoApplication.class, args);
    }
}
