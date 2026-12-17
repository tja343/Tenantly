package com.tenantly.crm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableTransactionManagement(order = 0)
@EnableScheduling
public class TenantlyApplication {

    public static void main(String[] args) {
        SpringApplication.run(TenantlyApplication.class, args);
    }
}
