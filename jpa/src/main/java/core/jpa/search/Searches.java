package core.jpa.search;

import core.common.exception.AppException;
import core.common.exception.CommonError;
import core.common.search.PageResult;
import core.common.search.SearchQuery;
import core.common.search.SortDir;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Thực thi tìm kiếm có lọc, sắp xếp và phân trang: kết hợp {@link SearchQuery} client gửi với
 * {@link SearchSpec} khai báo ở server để truy vấn qua repository.
 *
 * <p>Repository cần kế thừa {@link JpaSpecificationExecutor}:
 *
 * <pre>{@code
 * public interface OrderRepository
 *         extends JpaRepository<Order, UUID>, JpaSpecificationExecutor<Order> {}
 *
 * @Service
 * public class OrderQuery {
 *     private static final SearchSpec<Order> SPEC = SearchSpec.of(Order.class)
 *             .filter("customerName", Operator.LIKE)
 *             .filter("status", Operator.EQ, OrderStatus.class)
 *             .defaultSort("createdAt", SortDir.DESC);
 *
 *     @Transactional(readOnly = true)
 *     public PageResult<OrderSummary> search(SearchRequest request) {
 *         return Searches.search(repository, SPEC, request, mapper::toSummary);
 *     }
 * }
 * }</pre>
 *
 * <p>Thường chỉ cần {@link #search}. {@link #where} và {@link #pageable} dành cho trường hợp cần
 * tự gọi repository, ví dụ để ghép thêm điều kiện mà client không được quyền thay đổi.
 *
 * <p>Lớp tiện ích, không khởi tạo được.
 */
public final class Searches {
    private Searches() {}

    /**
     * Tìm kiếm và trả về chính các entity.
     *
     * <pre>{@code
     * PageResult<Order> page = Searches.search(repository, SPEC, request);
     * }</pre>
     *
     * @param repository repository của entity
     * @param spec       khai báo các filter và sắp xếp được phép
     * @param req        yêu cầu tìm kiếm của client
     * @param <T>        kiểu entity
     * @return trang kết quả
     * @throws AppException 400 nếu request dùng filter hoặc sắp xếp
     *                      không được phép, hoặc giá trị filter sai kiểu
     */
    public static <T> PageResult<T> search(JpaSpecificationExecutor<T> repository,
                                           SearchSpec<T> spec, SearchQuery req) {
        return search(repository, spec, req, Function.identity());
    }

    /**
     * Tìm kiếm và chuyển từng entity sang kiểu khác (thường là DTO) trước khi trả về.
     *
     * <pre>{@code
     * PageResult<OrderSummary> page = Searches.search(repository, SPEC, request, mapper::toSummary);
     * }</pre>
     *
     * <p>Nếu {@code mapper} đọc quan hệ lazy của entity thì phải gọi trong transaction.
     *
     * @param repository repository của entity
     * @param spec       khai báo các filter và sắp xếp được phép
     * @param req        yêu cầu tìm kiếm của client
     * @param mapper     hàm chuyển từng entity sang phần tử kết quả
     * @param <T>        kiểu entity
     * @param <R>        kiểu phần tử kết quả
     * @return trang kết quả gồm các phần tử đã chuyển đổi
     * @throws AppException 400 nếu request dùng filter hoặc sắp xếp
     *                      không được phép, hoặc giá trị filter sai kiểu
     */
    public static <T, R> PageResult<R> search(JpaSpecificationExecutor<T> repository,
                                              SearchSpec<T> spec, SearchQuery req,
                                              Function<? super T, ? extends R> mapper) {
        Page<T> page = repository.findAll(where(spec, req), pageable(spec, req));
        List<R> items = page.getContent().stream().<R>map(mapper).toList();
        return new PageResult<>(items, page.getTotalElements(), page.getNumber(), page.getSize());
    }

    /**
     * Chuyển các filter của request thành một {@link Specification}, kết hợp với nhau bằng AND.
     *
     * <p>Filter có giá trị {@code null} hoặc blank bị bỏ qua; request không có filter nào cho ra
     * điều kiện luôn đúng. Việc kiểm tra filter diễn ra khi truy vấn được thực thi, nên
     * {@link AppException} được ném từ lời gọi repository chứ không phải từ phương thức này.
     *
     * <p>Ví dụ ghép thêm điều kiện bắt buộc mà client không được thay đổi:
     *
     * <pre>{@code
     * Specification<Order> ownOrders = (root, query, cb) -> cb.equal(root.get("customerId"), currentUserId);
     * Page<Order> page = repository.findAll(
     *         Searches.where(SPEC, request).and(ownOrders),
     *         Searches.pageable(SPEC, request));
     * }</pre>
     *
     * @param spec khai báo các filter được phép
     * @param req  yêu cầu tìm kiếm của client
     * @param <T>  kiểu entity
     * @return specification tương ứng với các filter của request; khi thực thi sẽ ném
     *         {@link AppException} 400 với message
     *         {@code "Filter not allowed: <tên>"} nếu filter chưa được khai báo, hoặc
     *         {@code "Invalid value for filter: <tên>"} nếu giá trị không chuyển được sang kiểu
     *         đã khai báo
     */
    public static <T> Specification<T> where(SearchSpec<T> spec, SearchQuery req) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            List<SearchQuery.Filter> filters = req.filter() == null ? List.of() : req.filter();

            for (SearchQuery.Filter f : filters) {
                SearchSpec.Rule rule = spec.rule(f.property());
                if (rule == null) {
                    throw AppException.badRequest(CommonError.commonFilterNotAllowed(f.property()));
                }
                if (f.value() == null || f.value().toString().isBlank()) continue;

                if (rule.custom() != null) {
                    predicates.add(applyCustom(rule, root, cb, f));
                } else {
                    predicates.add(predicate(cb, path(root, rule.path()), rule, f));
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /**
     * Tạo thông tin phân trang và sắp xếp từ request, áp dụng mặc định và giới hạn của spec.
     *
     * <pre>{@code
     * // SPEC: .sortable("name").defaultSort("createdAt", SortDir.DESC).limits(30, 100)
     * Searches.pageable(SPEC, new SearchRequest(null, null, null, null, null));
     * //  ->  trang 0, 30 phần tử, createdAt DESC
     * Searches.pageable(SPEC, new SearchRequest(2, 500, null, "name", SortDir.ASC));
     * //  ->  trang 2, 100 phần tử, name ASC
     * Searches.pageable(SPEC, new SearchRequest(0, 10, null, "status", null));
     * //  ->  AppException (BAD_REQUEST) "Sort not allowed: status"
     * }</pre>
     *
     * @param spec khai báo sắp xếp được phép, sắp xếp mặc định và giới hạn phân trang
     * @param req  yêu cầu tìm kiếm của client
     * @return thông tin phân trang; không kèm sắp xếp nếu client không gửi {@code sortBy} và spec
     *         không có sắp xếp mặc định
     * @throws AppException 400 nếu {@code sortBy} không nằm trong các
     *                      thuộc tính được phép sắp xếp
     */
    public static Pageable pageable(SearchSpec<?> spec, SearchQuery req) {
        int limit = req.limit() == null || req.limit() <= 0
                ? spec.defaultLimit()
                : Math.min(req.limit(), spec.maxLimit());
        int page = req.page() == null ? 0 : Math.max(req.page(), 0);

        String key = req.sortBy() != null ? req.sortBy() : spec.defaultSort();
        if (key == null) return PageRequest.of(page, limit);

        String path = spec.sortPath(key);
        if (path == null) {
            throw AppException.badRequest(CommonError.commonSortNotAllowed(key));
        }
        SortDir dir = req.sortDir() != null ? req.sortDir() : spec.defaultDir();
        Sort.Direction direction = dir == SortDir.ASC ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(page, limit, Sort.by(direction, path));
    }

    /**
     * Lấy {@link Path} tới một thuộc tính của entity theo đường dẫn có dấu chấm. Hữu ích khi viết
     * {@link CustomFilter} trên thuộc tính nằm trong embeddable hoặc entity liên kết.
     *
     * <pre>{@code
     * Path<Instant> expiresAt = Searches.path(root, "period.expiresAt");
     * // tương đương root.get("period").get("expiresAt")
     * }</pre>
     *
     * @param root root của câu truy vấn
     * @param path đường dẫn tới thuộc tính, các cấp cách nhau bằng dấu chấm
     * @param <V>  kiểu của thuộc tính, do nơi gọi chỉ định; không được kiểm tra
     * @return path tới thuộc tính
     * @throws IllegalArgumentException nếu một cấp trong đường dẫn không phải thuộc tính của
     *                                  entity
     */
    @SuppressWarnings("unchecked")
    public static <V> Path<V> path(Root<?> root, String path) {
        Path<?> current = root;
        for (String part : path.split("\\.")) current = current.get(part);
        return (Path<V>) current;
    }

    @SuppressWarnings("unchecked")
    private static <T> Predicate applyCustom(SearchSpec.Rule rule, Root<T> root,
                                             CriteriaBuilder cb, SearchQuery.Filter f) {
        Object value;
        try {
            value = convert(f.value(), rule.type());
        } catch (RuntimeException e) {
            throw AppException.badRequest(CommonError.commonInvalidFilterValue(f.property()), e);
        }
        return ((CustomFilter<T>) rule.custom()).apply(root, cb, value);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Predicate predicate(CriteriaBuilder cb, Path path,
                                       SearchSpec.Rule rule, SearchQuery.Filter f) {
        try {
            return switch (rule.operator()) {
                case LIKE -> cb.like(cb.lower(path),
                        "%" + escapeLike(f.value().toString().strip().toLowerCase()) + "%", '!');
                case IN -> {
                    Collection<?> raw = f.value() instanceof Collection<?> c ? c : List.of(f.value());
                    yield path.in(raw.stream().map(v -> convert(v, rule.type())).toList());
                }
                case EQ  -> cb.equal(path, convert(f.value(), rule.type()));
                case NE  -> cb.notEqual(path, convert(f.value(), rule.type()));
                case GT  -> cb.greaterThan(path, (Comparable) convert(f.value(), rule.type()));
                case GTE -> cb.greaterThanOrEqualTo(path, (Comparable) convert(f.value(), rule.type()));
                case LT  -> cb.lessThan(path, (Comparable) convert(f.value(), rule.type()));
                case LTE -> cb.lessThanOrEqualTo(path, (Comparable) convert(f.value(), rule.type()));
            };
        } catch (AppException e) {
            throw e;
        } catch (RuntimeException e) {
            throw AppException.badRequest(CommonError.commonInvalidFilterValue(f.property()), e);
        }
    }

    private static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object convert(Object raw, Class<?> type) {
        String s = raw.toString().strip();
        if (type == String.class)  return s;
        if (type == UUID.class)    return UUID.fromString(s);
        if (type == Instant.class) return Instant.parse(s);
        if (type == Boolean.class) return Boolean.valueOf(s);
        if (type == Integer.class) return Integer.valueOf(s);
        if (type == Long.class)    return Long.valueOf(s);
        if (type.isEnum())         return Enum.valueOf((Class<Enum>) type, s.toUpperCase());
        throw new IllegalStateException("Unsupported filter type: " + type);
    }
}