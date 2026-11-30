package cn.campushealth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class CampusHealthApplication {
    public static void main(String[] args) { SpringApplication.run(CampusHealthApplication.class, args); }
}
