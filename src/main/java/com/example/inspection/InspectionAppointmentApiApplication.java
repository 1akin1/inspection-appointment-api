package com.example.inspection;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class InspectionAppointmentApiApplication {

	public static void main(String[] args) {
		SpringApplication.run(InspectionAppointmentApiApplication.class, args);
	}

}
