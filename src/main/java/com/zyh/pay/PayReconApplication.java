package com.zyh.pay;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class PayReconApplication {

    public static void main(String[] args) {
        SpringApplication.run(PayReconApplication.class, args);
    }
}
