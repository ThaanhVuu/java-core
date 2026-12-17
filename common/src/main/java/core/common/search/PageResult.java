package core.common.search;

import java.util.List;
import java.util.function.Function;

/**
 * Một trang kết quả tìm kiếm.
 *
 * <p>Thường nhận từ {@code Searches#search} và trả thẳng về client:
 *
 * <pre>{@code
 * @PostMapping("/orders/search")
 * PageResult<OrderSummary> search(@RequestBody SearchRequest request) {
 *     return Searches.search(repository, SPEC, request, mapper::toSummary);
 * }
 *
 * // Response:
 * // {"items": [...], "totalElements": 95, "totalPages": 5, "page": 0, "limit": 20}
 * }</pre>
 *
 * @param items         các phần tử của trang hiện tại
 * @param totalElements tổng số phần tử thỏa điều kiện trên mọi trang
 * @param totalPages    tổng số trang
 * @param page          số thứ tự trang hiện tại, bắt đầu từ 0
 * @param limit         số phần tử tối đa mỗi trang
 * @param <T>           kiểu phần tử
 */
public record PageResult<T>(List<T> items, long totalElements, int totalPages,
                            int page, int limit) {

    /**
     * Tạo trang kết quả, tự tính {@code totalPages} từ {@code totalElements} và {@code limit}
     * (làm tròn lên; bằng 0 nếu {@code limit <= 0}).
     *
     * <pre>{@code
     * var page = new PageResult<>(orders, 95, 0, 20);
     * page.totalPages();  // 5
     * }</pre>
     *
     * @param items         các phần tử của trang hiện tại
     * @param totalElements tổng số phần tử thỏa điều kiện trên mọi trang
     * @param page          số thứ tự trang hiện tại, bắt đầu từ 0
     * @param limit         số phần tử tối đa mỗi trang
     */
    public PageResult(List<T> items, long totalElements, int page, int limit) {
        this(items, totalElements,
                limit <= 0 ? 0 : (int) Math.ceil((double) totalElements / limit),
                page, limit);
    }

    /**
     * Chuyển từng phần tử sang kiểu khác (ví dụ entity sang DTO), giữ nguyên thông tin phân trang.
     *
     * <pre>{@code
     * PageResult<Order> orders = Searches.search(repository, SPEC, request);
     * PageResult<OrderSummary> summaries = orders.map(mapper::toSummary);
     * }</pre>
     *
     * @param mapper hàm chuyển đổi từng phần tử
     * @param <R>    kiểu phần tử sau khi chuyển
     * @return trang kết quả mới với các phần tử đã chuyển đổi
     */
    public <R> PageResult<R> map(Function<T, R> mapper) {
        return new PageResult<>(items.stream().map(mapper).toList(),
                totalElements, totalPages, page, limit);
    }
}
