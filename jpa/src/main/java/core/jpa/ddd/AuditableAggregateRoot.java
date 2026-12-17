package core.jpa.ddd;

import core.common.exception.AppException;
import core.common.Auditors;
import core.common.Guard;
import core.common.exception.CommonError;
import jakarta.persistence.Column;
import java.util.UUID;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import core.jpa.JpaAuditAutoConfiguration;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.domain.AbstractAggregateRoot;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;

/**
 * Lớp cơ sở cho aggregate root có sẵn bốn cột audit (thời điểm và người tạo, thời điểm và người
 * sửa gần nhất) và cột {@code version} cho optimistic locking (xem {@link #getVersion()}).
 *
 * <p>Các giá trị do Spring Data JPA Auditing tự điền khi lưu entity; cấu hình cần thiết đã có
 * sẵn trong {@link JpaAuditAutoConfiguration}. Người thao tác là email của người dùng đã đăng
 * nhập; request công khai chưa đăng nhập (ví dụ đăng ký tài khoản) được ghi là
 * {@value #ANONYMOUS}; thao tác không có security context (job nền, scheduler, dữ liệu seed)
 * được ghi là {@value #SYSTEM}. Trước lần lưu đầu tiên cả bốn giá trị đều là {@code null}.
 *
 * <p>Bảng của entity phải có bảy cột {@code created_at}, {@code updated_at},
 * {@code created_by_user}, {@code updated_by_user} ({@code NOT NULL}), {@code created_by_id},
 * {@code updated_by_id} ({@code UUID}, cho phép {@code NULL}) và {@code version} ({@code BIGINT NOT NULL}). Vì kế thừa
 * {@link AbstractAggregateRoot}, lớp con dùng được {@code registerEvent(...)} để phát domain
 * event khi lưu.
 *
 * <pre>{@code
 * @Entity
 * @Table(name = "orders")
 * public class Order extends AuditableAggregateRoot<Order> {
 *     @Id
 *     private UUID id;
 *     ...
 * }
 *
 * // Không tự gán field audit; chúng được điền khi lưu
 * Order order = repository.save(Order.place(...));
 * order.getCreatedAt();        // 2026-01-01T08:00:00Z
 * order.getCreatedBy();        // "alice@example.com"
 * order.isCreatedBySystem();   // false
 * }</pre>
 *
 * @param <A> chính kiểu aggregate kế thừa lớp này
 */
@MappedSuperclass
@EntityListeners({AuditingEntityListener.class, AuditorIdListener.class})
public abstract class AuditableAggregateRoot<A extends AbstractAggregateRoot<A>>
        extends AbstractAggregateRoot<A> {

    /**
     * Giá trị ghi vào cột người tạo/sửa khi thao tác không gắn với request nào của người dùng
     * (job nền, scheduler, thread riêng, dữ liệu seed).
     */
    public static final String SYSTEM = Auditors.SYSTEM;
    /**
     * Giá trị ghi vào cột người tạo/sửa khi thao tác đến từ request công khai chưa đăng nhập, ví
     * dụ đăng ký tài khoản.
     */
    public static final String ANONYMOUS = Auditors.ANONYMOUS;


    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @CreatedBy
    @Column(name = "created_by_user", nullable = false, updatable = false)
    private String createdBy;

    @LastModifiedBy
    @Column(name = "updated_by_user", nullable = false)
    private String updatedBy;

    /** Id người dùng tạo; {@code null} nếu do job hoặc request chưa đăng nhập. Do {@link AuditorIdListener} điền. */
    @Column(name = "created_by_id", updatable = false)
    private UUID createdById;

    /** Id người dùng sửa gần nhất; {@code null} nếu lần lưu đó không gắn với người dùng. */
    @Column(name = "updated_by_id")
    private UUID updatedById;

    // Phải là Long (wrapper): Spring Data coi version == null là entity mới và gọi thẳng persist
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    /**
     * Phiên bản của bản ghi, dùng cho optimistic locking. Hibernate tự quản: bằng 0 khi insert,
     * tăng 1 sau mỗi lần cập nhật; code không bao giờ tự gán. Câu SQL hàng loạt
     * ({@code @Modifying @Query}) không tự tăng version, phải tự thêm
     * {@code version = version + 1}.
     *
     * <p>Trả giá trị này cho client khi đọc và yêu cầu gửi lại khi sửa, rồi kiểm tra bằng
     * {@link #checkVersion(Long)}:
     *
     * <pre>{@code
     * // GET: trả version kèm dữ liệu
     * return new OrderDetail(order.getId(), order.getStatus(), order.getVersion());
     * }</pre>
     *
     * <p>Hai transaction cùng sửa một bản ghi thì transaction lưu sau nhận
     * {@code ObjectOptimisticLockingFailureException}; {@code PersistenceExceptionAdvice} (module web)
     * chuyển lỗi này thành HTTP 409.
     *
     * @return phiên bản hiện tại; {@code null} nếu entity chưa được lưu
     */
    public Long getVersion() {
        return version;
    }

    /**
     * Kiểm tra client đang sửa trên đúng phiên bản mới nhất của bản ghi.
     *
     * <p>Hibernate chỉ phát hiện được hai transaction chạy chồng nhau. Trường hợp client đọc dữ
     * liệu, một người khác lưu thay đổi, rồi client mới gửi lệnh sửa thì Hibernate không biết:
     * request sửa nạp entity mới nhất và lưu thành công, đè mất thay đổi của người kia. Vì vậy
     * lệnh sửa phải mang theo version client đã đọc và được kiểm tra ngay sau khi nạp entity:
     *
     * <pre>{@code
     * @Transactional
     * public void update(UUID id, Command cmd) {
     *     Order order = repository.findById(id)
     *             .orElseThrow(() -> AppException.notFound(CommonError.commonNotFound()));
     *     order.checkVersion(cmd.version());   // lệch -> 409, dữ liệu không đổi
     *     order.changeAddress(cmd.address());
     * }
     * }</pre>
     *
     * @param expected version client đã đọc được trước khi sửa
     * @throws AppException 400 {@code common.required} nếu {@code expected} là {@code null};
     *                      409 {@code common.stale_data} nếu {@code expected} khác phiên bản hiện tại
     */
    public void checkVersion(Long expected) {
        Guard.notNull(expected, CommonError.commonRequired("version"));
        if (!expected.equals(version)) {
            throw AppException.conflict(CommonError.commonStaleData());
        }
    }

    /**
     * {@return thời điểm entity được lưu lần đầu (cột {@code created_at}), không đổi sau đó}
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * {@return thời điểm entity được lưu gần nhất (cột {@code updated_at})}
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * {@return email người dùng đã tạo entity (cột {@code created_by_user}); {@value #ANONYMOUS}
     * nếu được tạo từ request chưa đăng nhập, {@value #SYSTEM} nếu được tạo ngoài request của
     * người dùng}
     */
    public String getCreatedBy() {
        return createdBy;
    }

    /**
     * {@return email người dùng sửa entity gần nhất (cột {@code updated_by_user});
     * {@value #ANONYMOUS} nếu lần lưu gần nhất đến từ request chưa đăng nhập, {@value #SYSTEM}
     * nếu lần lưu gần nhất diễn ra ngoài request của người dùng}
     */
    public String getUpdatedBy() {
        return updatedBy;
    }

    /** {@return id người dùng đã tạo entity (cột {@code created_by_id}); {@code null} nếu không có} */
    public UUID getCreatedById() {
        return createdById;
    }

    /** {@return id người dùng sửa entity gần nhất (cột {@code updated_by_id}); {@code null} nếu không có} */
    public UUID getUpdatedById() {
        return updatedById;
    }

    void stampCreatedBy(UUID id) {
        this.createdById = id;
        this.updatedById = id;
    }

    void stampUpdatedBy(UUID id) {
        this.updatedById = id;
    }

    /**
     * Kiểm tra entity có phải do hệ thống tạo (job nền, dữ liệu seed) hay không.
     *
     * <pre>{@code
     * // Không cho xóa dữ liệu seed
     * Guard.check(!group.isCreatedBySystem(), () -> AppException.forbidden(CommonError.commonForbidden()));
     * }</pre>
     *
     * @return {@code true} nếu người tạo là {@value #SYSTEM}; {@code false} nếu do người dùng
     *         hoặc request chưa đăng nhập tạo, hoặc entity chưa được lưu
     */
    public boolean isCreatedBySystem() {
        return SYSTEM.equals(createdBy);
    }

    /**
     * Kiểm tra entity có phải được tạo từ request công khai chưa đăng nhập hay không.
     *
     * <pre>{@code
     * // Tài khoản tự đăng ký cần xác minh email, tài khoản do admin tạo thì không
     * if (user.isCreatedByAnonymous()) sendVerificationEmail(user);
     * }</pre>
     *
     * @return {@code true} nếu người tạo là {@value #ANONYMOUS}; {@code false} trong các trường
     *         hợp còn lại, kể cả khi entity chưa được lưu
     */
    public boolean isCreatedByAnonymous() {
        return ANONYMOUS.equals(createdBy);
    }
}