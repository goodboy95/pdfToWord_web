package com.seekerhut.pdf2word;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class Pdf2WordApplication {
    public static void main(String[] args) {
        SpringApplication.run(Pdf2WordApplication.class, args);
    }
}
