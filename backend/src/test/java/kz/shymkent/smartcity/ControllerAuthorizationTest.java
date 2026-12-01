package kz.shymkent.smartcity;

import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ControllerAuthorizationTest {
    @Test
    void everyHttpHandlerDeclaresAnAccessPolicy() {
        var classes = new ClassFileImporter().importPackages("kz.shymkent.smartcity");
        int handlers = 0;
        for (var controller : classes) {
            if (!controller.isAnnotatedWith(RestController.class)) continue;
            var type = controller.reflect();
            for (var method : type.getMethods()) {
                if (!AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) continue;
                handlers++;
                assertTrue(AnnotatedElementUtils.hasAnnotation(type, PreAuthorize.class)
                        || AnnotatedElementUtils.hasAnnotation(method, PreAuthorize.class), method::toString);
            }
        }
        assertTrue(handlers > 0);
    }
}
