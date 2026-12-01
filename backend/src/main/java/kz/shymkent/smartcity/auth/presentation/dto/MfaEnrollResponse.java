package kz.shymkent.smartcity.auth.presentation.dto;

/** {@code qrCodePngBase64} is a data-URI-ready base64 PNG; {@code secret} is also
 *  returned so the UI can offer "can't scan? enter this code manually". */
public record MfaEnrollResponse(String secret, String qrCodePngBase64) {}
