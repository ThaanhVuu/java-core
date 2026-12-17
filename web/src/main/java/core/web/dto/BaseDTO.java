package core.web.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import core.common.search.SearchQuery;
import core.common.search.SortDir;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Lớp cơ sở cho DTO dùng chung một class cho request tạo, sửa, tìm kiếm và response của một
 * aggregate. Thao tác nào bắt buộc field nào do {@link ValidationGroups} quyết định; field
 * {@code null} không xuất hiện trong JSON trả về.
 *
 * <pre>{@code
 * @Getter @Setter
 * public class OrderDTO extends BaseDTO {
 *     @NotBlank(groups = {ValidationGroups.Create.class, ValidationGroups.Update.class})
 *     private String address;
 *
 *     @NotNull(groups = ValidationGroups.Create.class)      // chỉ bắt buộc khi tạo
 *     private UUID customerId;
 * }
 * }</pre>
 *
 * <p>{@code id} và bốn field audit chỉ được trả ra: client gửi lên cũng bị bỏ qua (id lấy từ
 * path). {@code version} đi cả hai chiều: trả về khi đọc, bắt buộc gửi lại khi sửa.
 *
 * <p><b>Tìm kiếm.</b> DTO cũng là body của request search. Các field {@code page}, {@code limit},
 * {@code filter}, {@code sortBy}, {@code sortDir} chỉ nhận từ client (write-only, không bao giờ
 * có trong response) và chỉ được kiểm tra ở nhóm {@link ValidationGroups.Search}. Điều kiện lọc đi
 * qua {@code filter}, không qua các field riêng của DTO con. DTO con không được khai field trùng
 * tên các field search này.
 *
 * <pre>{@code
 * @PostMapping("/search")
 * Page<OrderDTO> search(@RequestBody @Validated(ValidationGroups.Search.class) OrderDTO dto) {
 *     return service.search(dto.toSearchQuery());
 * }
 * }</pre>
 *
 * <pre>{@code
 * {
 *   "page": 1,
 *   "limit": 20,
 *   "filter": [
 *     {"property": "name", "value": "admin"},
 *     {"property": "status", "value": "ACTIVE"}
 *   ],
 *   "sortBy": "name",
 *   "sortDir": "ASC"
 * }
 * }</pre>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public abstract class BaseDTO {

    /** Độ dài tối đa của {@link FilterDTO#property()}. */
    public static final int MAX_FILTER_PROPERTY_LENGTH = 64;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private UUID id;

    /** Version client đã đọc; xem {@code AuditableAggregateRoot#checkVersion(Long)} (module jpa). */
    @NotNull(groups = {ValidationGroups.Update.class, ValidationGroups.Patch.class})
    private Long version;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant createdAt;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String createdBy;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private Instant updatedAt;

    @JsonProperty(access = JsonProperty.Access.READ_ONLY)
    private String updatedBy;

    // ---------------------------------------------------------------- search

    /** Số trang, bắt đầu từ 0. */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Min(value = 0, groups = ValidationGroups.Search.class)
    private Integer page;

    /** Số phần tử mỗi trang, từ 1 đến {@link SearchQuery#MAX_LIMIT}. */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Min(value = 1, groups = ValidationGroups.Search.class)
    @Max(value = SearchQuery.MAX_LIMIT, groups = ValidationGroups.Search.class)
    private Integer limit;

    /** Các điều kiện lọc, kết hợp bằng AND. */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Size(max = SearchQuery.MAX_FILTERS, groups = ValidationGroups.Search.class)
    private List<@NotNull(groups = ValidationGroups.Search.class)
    @Valid FilterDTO> filter;

    /** Tên field sắp xếp. */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    @Size(max = SearchQuery.MAX_SORT_BY_LENGTH, groups = ValidationGroups.Search.class)
    private String sortBy;

    /** Chiều sắp xếp. */
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private SortDir sortDir;

    /**
     * Một điều kiện lọc.
     *
     * @param property tên filter, phải trùng với tên khai báo trong {@code SearchSpec}
     * @param value    giá trị so sánh; {@code null} hoặc blank thì điều kiện bị bỏ qua
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FilterDTO(
            @NotBlank(groups = ValidationGroups.Search.class)
            @Size(max = MAX_FILTER_PROPERTY_LENGTH, groups = ValidationGroups.Search.class)
            String property,
            Object value) {
    }

    /**
     * Đổi các field search sang {@link SearchQuery} để truyền vào tầng application. Field
     * {@code null} được {@code SearchQuery} thay bằng giá trị mặc định.
     */
    public SearchQuery toSearchQuery() {
        List<SearchQuery.Filter> filters = filter == null ? null
                : filter.stream()
                .map(f -> new SearchQuery.Filter(f.property(), f.value()))
                .toList();
        return new SearchQuery(page, limit, filters, sortBy, sortDir);
    }

    // ---------------------------------------------------------------- accessors

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    public Integer getPage() {
        return page;
    }

    public void setPage(Integer page) {
        this.page = page;
    }

    public Integer getLimit() {
        return limit;
    }

    public void setLimit(Integer limit) {
        this.limit = limit;
    }

    public List<FilterDTO> getFilter() {
        return filter;
    }

    public void setFilter(List<FilterDTO> filter) {
        this.filter = filter;
    }

    public String getSortBy() {
        return sortBy;
    }

    public void setSortBy(String sortBy) {
        this.sortBy = sortBy;
    }

    public SortDir getSortDir() {
        return sortDir;
    }

    public void setSortDir(SortDir sortDir) {
        this.sortDir = sortDir;
    }
}