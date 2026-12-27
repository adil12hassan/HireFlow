package tech.arqyon.hireflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class HireflowServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(HireflowServerApplication.class, args);
	}

}
