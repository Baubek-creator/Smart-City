package kz.almaty.smartcity.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Swagger UI at /swagger-ui/index.html (development only). "Authorize" takes the access token from login. */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI smartAlmatyApi() {
        return new OpenAPI()
                .info(new Info().title("Smart Almaty API").version("1.0")
                        .description("REST API of the Smart Almaty municipal services platform. "
                                + "Sign in with POST /api/auth/login and paste the accessToken into Authorize."))
                .components(new Components().addSecuritySchemes("bearer",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearer"));
    }
}
