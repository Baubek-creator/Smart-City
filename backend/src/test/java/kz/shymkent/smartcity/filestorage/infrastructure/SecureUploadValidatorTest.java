package kz.shymkent.smartcity.filestorage.infrastructure;

import kz.shymkent.smartcity.shared.exception.ValidationException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import java.io.ByteArrayInputStream;
import static org.junit.jupiter.api.Assertions.*;

class SecureUploadValidatorTest {
    private final SecureUploadValidator validator = new SecureUploadValidator(false,"localhost",3310, new MockEnvironment());
    private static final byte[] PNG = {(byte)137,80,78,71,13,10,26,10,0,0,0,0};
    @Test void validPngGetsCanonicalSafeName() {
        var f=validator.check(new ByteArrayInputStream(PNG),PNG.length,"../../evil.html","image/png");
        assertEquals("attachment.png", f.safeName());
        assertEquals("image/png",f.contentType());
    }
    @Test void maliciousHtmlRejectedRegardlessOfFilename() {
        byte[] html="<script>alert(1)</script>".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        assertThrows(ValidationException.class,()->validator.check(new ByteArrayInputStream(html),html.length,"safe.png","image/png"));
    }
    @Test void magicMismatchIsRejected() {
        assertThrows(ValidationException.class,()->validator.check(new ByteArrayInputStream(PNG),PNG.length,"something.jpg","image/jpeg"));
    }
    @Test void declaredSizeMustMatch() {
        assertThrows(ValidationException.class,()->validator.check(new ByteArrayInputStream(PNG), PNG.length+1,"safe.png","image/png"));
    }
    @Test void rejectBeyondMaxBeforeReadingData() {
        assertThrows(ValidationException.class,()->validator.check(new ByteArrayInputStream(PNG), SecureUploadValidator.MAX_BYTES+1L,"safe.png","image/png"));
    }
}
