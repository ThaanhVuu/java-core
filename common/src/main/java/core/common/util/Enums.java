package core.common.util;

import core.common.exception.AppException;
import core.common.exception.CommonError;
import core.common.exception.ErrorKind;

import java.util.Locale;

public final class Enums {

    private Enums() {
    }

    /**
     * Chuỗi (không phân biệt hoa thường) sang enum; trống hoặc không hợp lệ thì ném lỗi 400 DATA_INVALID.
     */
    public static <E extends Enum<E>> E parse(Class<E> type, String value) {
        if (value == null || value.isBlank()) {
            throw AppException.badRequest(CommonError.commonValidationFailed());
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw AppException.badRequest(CommonError.commonValidationFailed(), e);
        }
    }
}
