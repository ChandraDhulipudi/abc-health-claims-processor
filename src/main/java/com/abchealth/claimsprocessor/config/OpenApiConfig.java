package com.abchealth.claimsprocessor.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI abcHealthOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("ABC Health Insurance — Claims Adjudication API")
                        .version("1.0.0")
                        .description("Real-time and batch medical claims adjudication engine supporting "
                                + "No Charge, Flat Dollar, and Percentage After Deductible rules.")
                        .contact(new Contact()
                                .name("Chandra Mouli Dhulipudi")
                                .url("https://github.com/ChandraDhulipudi/abc-health-claims-processor")));
    }
}