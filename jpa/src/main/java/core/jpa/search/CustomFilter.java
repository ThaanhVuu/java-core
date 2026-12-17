package core.jpa.search;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

/**
 * Logic lọc tự viết cho một filter, dùng khi các {@link Operator} có sẵn không diễn đạt được điều
 * kiện (ví dụ điều kiện trên nhiều cột, hoặc có {@code OR}). Đăng ký qua {@link SearchSpec#custom}.
 *
 * <pre>{@code
 * // Client gửi {"property": "keyword", "value": "abc"}: tìm trong cả name lẫn description
 * SearchSpec.of(Product.class)
 *     .custom("keyword", String.class, (root, cb, value) -> {
 *         String pattern = "%" + ((String) value).toLowerCase() + "%";
 *         return cb.or(
 *                 cb.like(cb.lower(root.get("name")), pattern),
 *                 cb.like(cb.lower(root.get("description")), pattern));
 *     });
 * }</pre>
 *
 * @param <T> kiểu entity được tìm kiếm
 */
@FunctionalInterface
public interface CustomFilter<T> {
    /**
     * Tạo điều kiện lọc từ giá trị client gửi.
     *
     * <p>Chỉ được gọi khi client có gửi filter này với giá trị khác {@code null} và không blank.
     *
     * @param root  root của câu truy vấn, dùng để lấy đường dẫn tới thuộc tính của entity (xem thêm
     *              {@link Searches#path} cho đường dẫn có dấu chấm)
     * @param cb    builder để tạo predicate
     * @param value giá trị client gửi, đã được chuyển sang kiểu khai báo ở
     *              {@link SearchSpec#custom}; cần ép kiểu trước khi dùng
     * @return điều kiện lọc, được kết hợp với các filter khác bằng AND
     */
    Predicate apply(Root<T> root, CriteriaBuilder cb, Object value);
}
