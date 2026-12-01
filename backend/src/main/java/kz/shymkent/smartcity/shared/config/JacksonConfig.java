package kz.shymkent.smartcity.shared.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration
public class JacksonConfig {

    @Bean
    @Primary
    public ObjectMapper objectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        // PostgreSQL text cannot hold NUL, so such input is a client error rather than a 500.
        var text = new com.fasterxml.jackson.databind.module.SimpleModule();
        text.addDeserializer(String.class, new com.fasterxml.jackson.databind.deser.std.StdScalarDeserializer<String>(String.class) {
            @Override
            public String deserialize(com.fasterxml.jackson.core.JsonParser p, com.fasterxml.jackson.databind.DeserializationContext c)
                    throws java.io.IOException {
                String value = com.fasterxml.jackson.databind.deser.std.StringDeserializer.instance.deserialize(p, c);
                return value != null && value.indexOf('\0') >= 0
                        ? (String) c.handleWeirdStringValue(String.class, "", "NUL character is not allowed") : value;
            }
        });
        mapper.registerModule(text);
        mapper.disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }
}
