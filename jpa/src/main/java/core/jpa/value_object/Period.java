package core.jpa.value_object;

import core.common.Guard;
import core.common.exception.AppException;
import core.common.exception.CommonError;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.time.Clock;
import java.time.Instant;

/**
 * Khoảng hiệu lực gồm thời điểm kích hoạt ({@code startsAt}) và thời điểm hết hạn ({@code expiresAt}).
 */
@Embeddable
public record Period(
        @Column(name = "starts_at") Instant startsAt,
        @Column(name = "expires_at") Instant expiresAt
) {

    public Period {
        if (startsAt != null && expiresAt != null && startsAt.isAfter(expiresAt)) {
            throw AppException.badRequest(CommonError.commonPeriodInvalid());
        }
    }

    /**
     * Tạo {@link Period} theo {@link Clock}.
     * Nếu {@code startsAt} là {@code null} thì lấy thời điểm hiện tại từ {@code clock};
     * nếu {@code expiresAt} là {@code null} thì hiệu lực là vĩnh viễn.
     *
     * @param startsAt  thời điểm kích hoạt, hoặc {@code null} để lấy thời điểm hiện tại
     * @param expiresAt thời điểm hết hạn, hoặc {@code null} nếu vĩnh viễn
     * @param clock     nguồn thời gian hiện tại
     * @return đối tượng {@link Period} hợp lệ
     * @throws AppException 500 nếu {@code clock} là {@code null}; 400 nếu {@code startsAt} sau {@code expiresAt}
     */
    public static Period of(Instant startsAt, Instant expiresAt, Clock clock) {
        Guard.notNullInvariant(clock, "clock");
        Instant effectiveStart = startsAt != null ? startsAt : Instant.now(clock);
        return new Period(effectiveStart, expiresAt);
    }

    /**
     * Kiểm tra khoảng thời gian có đang còn hiệu lực tại thời điểm hiện tại của {@code clock} hay không.
     *
     * @param clock nguồn thời gian hiện tại
     * @return {@code true} nếu đã tới {@code startsAt} (hoặc {@code startsAt == null}) và chưa tới {@code expiresAt} (hoặc {@code expiresAt == null})
     * @throws AppException 500 nếu {@code clock} là {@code null}
     */
    public boolean isActive(Clock clock) {
        Guard.notNullInvariant(clock, "clock");
        Instant now = Instant.now(clock);
        boolean started = startsAt == null || !now.isBefore(startsAt);
        boolean notExpired = expiresAt == null || now.isBefore(expiresAt);
        return started && notExpired;
    }

    /**
     * Kiểm tra khoảng hiệu lực này có bao phủ toàn bộ khoảng hiệu lực khác hay không.
     *
     * @param other khoảng hiệu lực cần kiểm tra
     * @return {@code true} nếu khoảng hiệu lực {@code other} nằm hoàn toàn
     *         trong khoảng hiệu lực này
     * @throws AppException 500 nếu {@code other} là {@code null}
     */
    public boolean contains(Period other) {
        Guard.notNullInvariant(other, "other");

        boolean validStart = startsAt == null
                || (other.startsAt() != null
                && !other.startsAt().isBefore(startsAt));

        boolean validEnd = expiresAt == null
                || (other.expiresAt() != null
                && !other.expiresAt().isAfter(expiresAt));

        return validStart && validEnd;
    }
}
