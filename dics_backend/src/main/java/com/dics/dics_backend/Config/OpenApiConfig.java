package com.dics.dics_backend.Config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.context.annotation.Configuration;

@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "DICS Backend API",
                version = "v1",
                description = "CCTV discovery & device management APIs for SIH 2025 prototype"
        )
)
public class OpenApiConfig { }
