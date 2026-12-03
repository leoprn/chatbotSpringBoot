package com.example.chatbotSpringBoot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ChatbotSpringBootApplication {

	public static void main(String[] args) {
		SpringApplication.run(ChatbotSpringBootApplication.class, args);
	}

}
