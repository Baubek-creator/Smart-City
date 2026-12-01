package kz.shymkent.smartcity.appointment.infrastructure;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import kz.shymkent.smartcity.shared.exception.ApplicationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;

/** Mini-project #6: encodes an appointment's reference code as a scannable QR PNG for the
 *  citizen's booking confirmation. Same ZXing classes {@code auth.infrastructure.
 *  TotpService} already uses for MFA enrollment QR codes -- see {@code build.gradle.kts}
 *  for why that is not a new dependency risk. */
@Component
public class QrCodeGenerator {

    public byte[] generatePng(String content, int sizePx) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new ApplicationException("QR_GENERATION_FAILED", "Could not generate the QR code.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
}
