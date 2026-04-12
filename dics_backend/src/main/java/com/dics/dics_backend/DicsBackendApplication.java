package com.dics.dics_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class DicsBackendApplication {

	public static void main(String[] args) {

        SpringApplication.run(DicsBackendApplication.class, args);
	}

}
