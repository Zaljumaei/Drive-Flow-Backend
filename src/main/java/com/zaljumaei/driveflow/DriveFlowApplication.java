package com.zaljumaei.driveflow;

import com.zaljumaei.driveflow.security.keycloak.KeycloakAdminProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableConfigurationProperties(KeycloakAdminProperties.class)
//@EnableJpaAuditing
public class DriveFlowApplication {

    public static void main(String[] args) {
        SpringApplication.run(DriveFlowApplication.class, args);
    }

}
