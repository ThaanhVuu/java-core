package core.common;

import java.security.SecureRandom;
import java.util.UUID;

/**
 * Bộ sinh UUID phiên bản 7 (RFC 9562): 48 bit đầu là timestamp tính bằng mili giây nên các giá trị
 * sắp xếp được theo thời gian tạo, phù hợp làm khóa chính trong database.
 *
 * <p>Lớp tiện ích, không khởi tạo được; dùng qua {@link #generate()}.
 *
 * <p>Ví dụ sinh id trong factory method của aggregate:
 *
 * <pre>{@code
 * public static PermissionGroup createRoot(String name, ...) {
 *     return new PermissionGroup(UUIDv7.generate(), name, ...);
 * }
 * }</pre>
 */
public final class UUIDv7 {

    private static final SecureRandom RANDOM = new SecureRandom();

    /** Timestamp (mili giây) của UUID sinh gần nhất, có thể vượt trước đồng hồ thật. */
    private static long lastTimestamp = -1;
    /** Bộ đếm 12 bit trong cùng một mili giây. */
    private static long counter = 0;

    private UUIDv7() {
    }

    /**
     * Sinh một UUID v7 mới.
     *
     * <p>Các UUID sinh ra trong cùng một JVM luôn tăng dần, kể cả khi sinh nhiều giá trị trong cùng
     * mili giây hoặc khi đồng hồ hệ thống bị lùi. Khi đó timestamp trong UUID có thể lệch
     * vài mili giây so với thời gian thực. Phương thức này an toàn khi dùng đa luồng.
     *
     * <pre>{@code
     * UUID a = UUIDv7.generate();  // ví dụ 019a7168-3f2a-7c41-9d0e-5b6a7c8d9e0f
     * UUID b = UUIDv7.generate();
     * a.version();                 // 7
     * a.toString().compareTo(b.toString()) < 0;  // true: sinh sau thì xếp sau
     * }</pre>
     *
     * @return UUID phiên bản 7
     */
    public static synchronized UUID generate() {
        long now = System.currentTimeMillis();

        if (now > lastTimestamp) {
            // Sang mili giây mới: bộ đếm bắt đầu từ một số ngẫu nhiên nhỏ
            lastTimestamp = now;
            counter = RANDOM.nextInt(0x800);
        } else {
            // Cùng mili giây (hoặc đồng hồ bị lùi): tăng bộ đếm để giữ thứ tự
            counter++;
            if (counter > 0xFFF) {
                // Hết 12 bit của bộ đếm: mượn sang mili giây kế tiếp
                lastTimestamp++;
                counter = 0;
            }
        }

        long msb = (lastTimestamp << 16)   // 48 bit timestamp
                | (0x7L << 12)            // 4 bit version = 7
                | counter;                // 12 bit rand_a (bộ đếm)

        long lsb = (0x2L << 62)                                  // 2 bit variant = 10
                | (RANDOM.nextLong() & 0x3FFF_FFFF_FFFF_FFFFL); // 62 bit ngẫu nhiên

        return new UUID(msb, lsb);
    }
}