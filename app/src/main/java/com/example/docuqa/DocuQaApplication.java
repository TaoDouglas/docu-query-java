package com.example.docuqa;

import com.example.docuqa.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class DocuQaApplication {
  public static void main(String[] args) {
    SpringApplication.run(DocuQaApplication.class, args);
  }
}
