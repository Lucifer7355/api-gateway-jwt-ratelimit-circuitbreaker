package com.apigateway.config;

import com.apigateway.auth.DemoUserStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AuthConfig {

    @Bean
    DemoUserStore demoUserStore() {
        return new DemoUserStore();
    }
}
