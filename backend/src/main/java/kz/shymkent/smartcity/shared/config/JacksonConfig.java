package kz.shymkent.smartcity.shared.config;

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.core.JsonParser;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.deser.std.StdScalarDeserializer;
import tools.jackson.databind.module.SimpleModule;

/** Strict input: unknown and repeated fields are refused, and text never contains NUL. */
@Configuration
public class JacksonConfig {

    @Bean
    JsonMapperBuilderCustomizer strictInput() {
        var text = new SimpleModule("plain-text");
        text.addDeserializer(String.class, new PlainText());
        return builder -> builder
                .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .addModule(text);
    }

    private static final class PlainText extends StdScalarDeserializer<String> {
        PlainText() {
            super(String.class);
        }

        @Override
        public String deserialize(JsonParser p, DeserializationContext c) {
            if (p.currentToken() != tools.jackson.core.JsonToken.VALUE_STRING) {
                return (String) c.handleUnexpectedToken(c.constructType(String.class), p);
            }
            String value = p.getString();
            return value.indexOf('\0') >= 0
                    ? (String) c.handleWeirdStringValue(String.class, "", "NUL character is not allowed") : value;
        }
    }
}
