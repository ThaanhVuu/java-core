package core.jpa.search;

import core.common.search.SearchQuery;
/**
 * Phép so sánh áp dụng cho một filter, khai báo qua {@link SearchSpec#filter}.
 *
 * <p>Trừ {@link #LIKE}, giá trị client gửi được chuyển sang kiểu đã khai báo của filter trước khi
 * so sánh.
 *
 * <p>Ví dụ khai báo, kèm filter tương ứng client gửi trong {@link SearchQuery}:
 *
 * <pre>{@code
 * SearchSpec.of(Order.class)
 *     // {"property": "customerName", "value": "nguyen"}
 *     .filter("customerName", Operator.LIKE)
 *     // {"property": "status", "value": ["NEW", "PAID"]}
 *     .filter("status", Operator.IN, OrderStatus.class)
 *     // {"property": "placedFrom", "value": "2026-01-01T00:00:00Z"}
 *     .filter("placedFrom", "placedAt", Operator.GTE, Instant.class)
 *     // {"property": "placedTo", "value": "2026-02-01T00:00:00Z"}
 *     .filter("placedTo", "placedAt", Operator.LT, Instant.class);
 * }</pre>
 */
public enum Operator {
    /** Bằng. */
    EQ,
    /** Khác. */
    NE,
    /** Lớn hơn. */
    GT,
    /** Lớn hơn hoặc bằng. */
    GTE,
    /** Nhỏ hơn. */
    LT,
    /** Nhỏ hơn hoặc bằng. */
    LTE,
    /**
     * Chứa chuỗi con, không phân biệt hoa thường. Giá trị được bỏ khoảng trắng hai đầu; các ký tự
     * {@code %} và {@code _} do client gửi được coi là ký tự thường, không phải wildcard.
     */
    LIKE,
    /** Thuộc tập giá trị. Client gửi một collection, hoặc một giá trị đơn (coi như tập một phần tử). */
    IN
}
