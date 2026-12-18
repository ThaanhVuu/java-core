package core.security.cryptographic.encoder;

public interface Encoder {
    /** Băm dữ liệu, trả về chuỗi đã mã hóa (hex hoặc base64 tùy implementation). */
    String encode(String raw);

    /** Kiểm tra raw có khớp với giá trị đã băm không. */
    boolean matches(String raw, String hashed);
}
