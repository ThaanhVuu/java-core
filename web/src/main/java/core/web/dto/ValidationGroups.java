package core.web.dto;

import jakarta.validation.groups.Default;

/**
 * Nhóm validation để một DTO dùng chung cho nhiều thao tác (xem {@link BaseDTO}).
 *
 * <p>Constraint không khai {@code groups} thuộc nhóm {@link Default} nên áp dụng cho mọi thao
 * tác; constraint khai {@code groups} chỉ áp dụng khi controller validate đúng nhóm đó:
 *
 * <pre>{@code
 * @PostMapping
 * UUID create(@RequestBody @Validated(Create.class) OrderDTO dto) { ... }
 *
 * @PutMapping("/{id}")
 * void update(@PathVariable UUID id, @RequestBody @Validated(Update.class) OrderDTO dto) { ... }
 *
 * @PatchMapping("/{id}")
 * void patch(@PathVariable UUID id, @RequestBody @Validated(Patch.class) OrderDTO dto) { ... }
 *
 * @GetMapping
 * Page<OrderDTO> search(@ModelAttribute @Validated(Search.class) OrderDTO dto) { ... }
 *
 * @DeleteMapping("/{id}")
 * void delete(@PathVariable UUID id, @RequestBody @Validated(Delete.class) OrderDTO dto) { ... }
 * }</pre>
 */
public final class ValidationGroups {

    private ValidationGroups() {}

    /** Tạo mới. */
    public interface Create extends Default {}

    /** Sửa toàn bộ bản ghi đã có; {@link BaseDTO#getVersion()} bắt buộc. */
    public interface Update extends Default {}

    /** Sửa một phần bản ghi đã có; {@link BaseDTO#getVersion()} bắt buộc, field khác có thể null. */
    public interface Patch extends Default {}

    /** Tìm kiếm/lọc; field thường tuỳ chọn. */
    public interface Search extends Default {}

    /** Xoá bản ghi; thường chỉ cần id/version để kiểm tra khoá lạc quan. */
    public interface Delete extends Default {}
}