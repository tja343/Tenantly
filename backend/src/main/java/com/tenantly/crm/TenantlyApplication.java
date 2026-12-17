package com.tenantly.crm;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TenantlyApplication {

    public static void main(String[] args) {
        SpringApplication.run(TenantlyApplication.class, args);
    }
}
