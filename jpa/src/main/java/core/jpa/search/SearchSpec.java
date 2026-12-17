package core.jpa.search;

import core.common.search.SearchQuery;
import core.common.search.SortDir;
import jakarta.persistence.criteria.Path;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Khai báo những gì client được phép lọc và sắp xếp khi tìm kiếm một entity, cùng giới hạn phân
 * trang. Filter hoặc field sắp xếp không có trong khai báo sẽ bị {@link Searches} từ chối với
 * 400, nên client không thể truy vấn theo cột tùy ý.
 *
 * <p>Ví dụ:
 *
 * <pre>{@code
 * private static final SearchSpec<PermissionGroup> SPEC = SearchSpec.of(PermissionGroup.class)
 *         .filter("name", Operator.LIKE)
 *         .filter("status", Operator.EQ, PermissionGroupStatus.class)
 *         .filter("parentId", Operator.EQ, UUID.class)
 *         .filter("expiresFrom", "period.expiresAt", Operator.GTE, Instant.class)
 *         .filter("expiresTo", "period.expiresAt", Operator.LTE, Instant.class)
 *         .overlaps("activeFrom", "activeTo", "period.effectiveAt", "period.expiresAt", Instant.class)
 *         .sortable("name")
 *         .defaultSort("createdAt", SortDir.DESC)
 *         .limits(30, 100);
 *
 * public PageResult<PermissionGroupSummary> search(SearchRequest request) {
 *     return Searches.search(repository, SPEC, request, mapper::toSummary);
 * }
 * }</pre>
 *
 * <p>Mặc định nếu không khai báo: 20 phần tử mỗi trang, tối đa 100, không sắp xếp, chiều sắp xếp
 * {@link SortDir#DESC}. Khai báo lại một tên filter đã có sẽ ghi đè khai báo trước.
 *
 * <p>Các phương thức khai báo sửa trực tiếp đối tượng này và trả về chính nó. Nên khai báo xong
 * một lần (ví dụ làm hằng số như trên) rồi chỉ dùng lại; không sửa spec trong khi đang có request
 * dùng nó.
 *
 * @param <T> kiểu entity được tìm kiếm
 */
public final class SearchSpec<T> {

    record Rule(String path, Operator operator, Class<?> type, CustomFilter<?> custom) {}

    private final Map<String, Rule> filters = new LinkedHashMap<>();
    private final Map<String, String> sorts = new LinkedHashMap<>();
    private String defaultSort;
    private SortDir defaultDir = SortDir.DESC;
    private int defaultLimit = 20;
    private int maxLimit = 100;

    private SearchSpec() {}

    /**
     * Tạo spec rỗng cho một entity: chưa cho phép filter hay sắp xếp nào.
     *
     * <pre>{@code
     * SearchSpec<Order> spec = SearchSpec.of(Order.class);
     * }</pre>
     *
     * @param entity lớp entity, chỉ dùng để trình biên dịch suy ra {@code T}
     * @param <T>    kiểu entity được tìm kiếm
     * @return spec mới
     */
    public static <T> SearchSpec<T> of(Class<T> entity) { return new SearchSpec<>(); }

    /**
     * Cho phép lọc theo một thuộc tính kiểu {@code String} của entity; tên filter trùng tên thuộc
     * tính.
     *
     * <pre>{@code
     * spec.filter("name", Operator.LIKE);
     * // client: {"property": "name", "value": "admin"}  ->  lower(name) like '%admin%'
     * }</pre>
     *
     * @param property tên filter client gửi, đồng thời là tên thuộc tính của entity
     * @param operator phép so sánh
     * @return chính spec này
     */
    public SearchSpec<T> filter(String property, Operator operator) {
        return filter(property, property, operator, String.class);
    }

    /**
     * Cho phép lọc theo một thuộc tính của entity; tên filter trùng tên thuộc tính.
     *
     * <pre>{@code
     * spec.filter("status", Operator.EQ, OrderStatus.class)   // {"property": "status", "value": "paid"}
     *     .filter("customerId", Operator.EQ, UUID.class)
     *     .filter("quantity", Operator.GTE, Integer.class);
     * }</pre>
     *
     * @param property tên filter client gửi, đồng thời là tên thuộc tính của entity
     * @param operator phép so sánh
     * @param type     kiểu của thuộc tính; xem {@link #filter(String, String, Operator, Class)} về
     *                 các kiểu được hỗ trợ
     * @return chính spec này
     */
    public SearchSpec<T> filter(String property, Operator operator, Class<?> type) {
        return filter(property, property, operator, type);
    }

    /**
     * Cho phép lọc theo một thuộc tính của entity, với tên filter khác đường dẫn thuộc tính.
     *
     * <p>Dùng khi thuộc tính nằm trong embeddable hoặc entity liên kết, hoặc khi cần nhiều filter
     * trên cùng một thuộc tính:
     *
     * <pre>{@code
     * spec.filter("expiresFrom", "period.expiresAt", Operator.GTE, Instant.class)
     *     .filter("expiresTo", "period.expiresAt", Operator.LTE, Instant.class);
     * // client: [{"property": "expiresFrom", "value": "2026-01-01T00:00:00Z"},
     * //          {"property": "expiresTo",   "value": "2026-12-31T23:59:59Z"}]
     * }</pre>
     *
     * <p>Giá trị client gửi được chuyển sang {@code type} trước khi so sánh. Các kiểu được hỗ trợ:
     * {@code String}, {@code UUID}, {@code Instant} (định dạng ISO-8601), {@code Boolean},
     * {@code Integer}, {@code Long} và enum (không phân biệt hoa thường). Giá trị không chuyển
     * được, hoặc {@code type} nằm ngoài danh sách này, khiến request bị từ chối với
     * 400. Với {@link Operator#LIKE}, {@code type} không được
     * dùng tới.
     *
     * @param property tên filter client gửi
     * @param path     đường dẫn tới thuộc tính của entity, các cấp cách nhau bằng dấu chấm
     * @param operator phép so sánh
     * @param type     kiểu của thuộc tính
     * @return chính spec này
     */
    public SearchSpec<T> filter(String property, String path, Operator operator, Class<?> type) {
        filters.put(property, new Rule(path, operator, type, null));
        return this;
    }

    /**
     * Cho phép một filter có logic tự viết, dùng khi các {@link Operator} không diễn đạt được.
     *
     * <pre>{@code
     * // {"property": "expired", "value": true}: lọc theo đã hết hạn hay chưa
     * spec.custom("expired", Boolean.class, (root, cb, value) -> {
     *     Path<Instant> expiresAt = Searches.path(root, "period.expiresAt");
     *     Instant now = Instant.now();
     *     return (Boolean) value
     *             ? cb.lessThan(expiresAt, now)
     *             : cb.or(cb.isNull(expiresAt), cb.greaterThanOrEqualTo(expiresAt, now));
     * });
     * }</pre>
     *
     * @param property tên filter client gửi
     * @param type     kiểu mà giá trị client gửi được chuyển sang trước khi truyền vào
     *                 {@code filter}; hỗ trợ các kiểu như ở
     *                 {@link #filter(String, String, Operator, Class)}
     * @param filter   logic tạo điều kiện lọc
     * @return chính spec này
     */
    public SearchSpec<T> custom(String property, Class<?> type, CustomFilter<T> filter) {
        filters.put(property, new Rule(null, null, type, filter));
        return this;
    }

    /**
     * Cho phép lọc các bản ghi có khoảng {@code [startPath, endPath]} giao với khoảng
     * {@code [from, to]} client gửi. Đầu {@code null} của bản ghi được coi là vô hạn.
     *
     * <p>Phương thức này đăng ký hai filter độc lập, client có thể gửi một hoặc cả hai:
     * {@code fromProperty} giữ bản ghi kết thúc tại hoặc sau {@code from}, {@code toProperty} giữ
     * bản ghi bắt đầu tại hoặc trước {@code to}.
     *
     * <pre>{@code
     * spec.overlaps("activeFrom", "activeTo", "period.effectiveAt", "period.expiresAt", Instant.class);
     *
     * // Tìm các nhóm có hiệu lực vào bất kỳ lúc nào trong tháng 1/2026:
     * // [{"property": "activeFrom", "value": "2026-01-01T00:00:00Z"},
     * //  {"property": "activeTo",   "value": "2026-01-31T23:59:59Z"}]
     * //  ->  (expiresAt is null or expiresAt >= from) and (effectiveAt is null or effectiveAt <= to)
     * }</pre>
     *
     * @param fromProperty tên filter cho đầu dưới của khoảng client gửi
     * @param toProperty   tên filter cho đầu trên của khoảng client gửi
     * @param startPath    đường dẫn tới thuộc tính bắt đầu khoảng của bản ghi
     * @param endPath      đường dẫn tới thuộc tính kết thúc khoảng của bản ghi
     * @param type         kiểu của hai thuộc tính; hỗ trợ các kiểu như ở
     *                     {@link #filter(String, String, Operator, Class)}
     * @param <V>          kiểu so sánh được của hai đầu khoảng
     * @return chính spec này
     */
    public <V extends Comparable<? super V>> SearchSpec<T> overlaps(
            String fromProperty, String toProperty,
            String startPath, String endPath, Class<V> type) {

        custom(fromProperty, type, (root, cb, value) -> {
            Path<V> end = Searches.path(root, endPath);
            return cb.or(cb.isNull(end), cb.greaterThanOrEqualTo(end, type.cast(value)));
        });
        custom(toProperty, type, (root, cb, value) -> {
            Path<V> start = Searches.path(root, startPath);
            return cb.or(cb.isNull(start), cb.lessThanOrEqualTo(start, type.cast(value)));
        });
        return this;
    }

    /**
     * Cho phép client sắp xếp theo các thuộc tính này qua {@link SearchQuery#sortBy()}.
     *
     * <pre>{@code
     * spec.sortable("name", "createdAt");
     * // client: {"sortBy": "name", "sortDir": "ASC"}
     * }</pre>
     *
     * @param properties tên client gửi, đồng thời là đường dẫn tới thuộc tính của entity
     * @return chính spec này
     */
    public SearchSpec<T> sortable(String... properties) {
        for (String p : properties) sorts.put(p, p);
        return this;
    }

    /**
     * Đặt cách sắp xếp dùng khi client không gửi {@code sortBy}. Thuộc tính này cũng trở thành
     * sắp xếp được, không cần khai báo thêm qua {@link #sortable}.
     *
     * <p>Không gọi phương thức này thì kết quả không được sắp xếp khi client không gửi
     * {@code sortBy}, và thứ tự giữa các trang không được đảm bảo ổn định.
     *
     * <pre>{@code
     * spec.defaultSort("createdAt", SortDir.DESC);  // mới nhất trước
     * }</pre>
     *
     * @param property tên thuộc tính sắp xếp mặc định
     * @param dir      chiều sắp xếp, dùng cả khi client gửi {@code sortBy} mà không gửi
     *                 {@code sortDir}
     * @return chính spec này
     */
    public SearchSpec<T> defaultSort(String property, SortDir dir) {
        sorts.putIfAbsent(property, property);
        this.defaultSort = property;
        this.defaultDir = dir;
        return this;
    }

    /**
     * Đặt số phần tử mỗi trang.
     *
     * <pre>{@code
     * spec.limits(30, 100);
     * // client không gửi limit (hoặc gửi <= 0)  ->  30
     * // client gửi "limit": 50                  ->  50
     * // client gửi "limit": 1000                ->  100
     * }</pre>
     *
     * @param defaultLimit số phần tử mỗi trang khi client không gửi {@code limit}
     * @param maxLimit     số phần tử tối đa mỗi trang client được yêu cầu
     * @return chính spec này
     */
    public SearchSpec<T> limits(int defaultLimit, int maxLimit) {
        this.defaultLimit = defaultLimit;
        this.maxLimit = maxLimit;
        return this;
    }

    Rule rule(String property) { return filters.get(property); }
    String sortPath(String property) { return sorts.get(property); }
    String defaultSort() { return defaultSort; }
    SortDir defaultDir() { return defaultDir; }
    int defaultLimit() { return defaultLimit; }
    int maxLimit() { return maxLimit; }
}
