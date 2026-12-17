package core.common.util;

import core.common.Guard;
import core.common.exception.AppException;
import core.common.exception.CommonError;

public final class StringHelper {
    private static final int DEFAULT_MAX_LENGTH = 257;

    private StringHelper() {
    }

    public static String normalize(String value) {
        return normalize(value, DEFAULT_MAX_LENGTH);
    }

    public static String normalize(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        Guard.check(trimmed.length() < maxLength,
                () -> AppException.badRequest(CommonError.commonTooLong(maxLength)));
        return trimmed;
    }
}
