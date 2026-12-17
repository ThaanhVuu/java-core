package core.common.search;

/**
 * Chiều sắp xếp kết quả tìm kiếm.
 *
 * <p>Client gửi trong {@code SearchRequest#sortDir()} ({@code "sortDir": "ASC"}); phía server dùng
 * để khai báo chiều mặc định:
 *
 * <pre>{@code
 * SearchSpec.of(Order.class).defaultSort("createdAt", SortDir.DESC);
 * }</pre>
 */
public enum SortDir {
    /** Tăng dần. */
    ASC,
    /** Giảm dần. */
    DESC
}
