package core.common.exception;

import java.util.List;

/**
 * Body của mọi response lỗi: luôn là mảng {@code errors} gồm 1 hoặc nhiều phần tử {@code {code, message}}.
 *
 * <pre>{@code
 * {
 *   "errors": [
 *     { "code": "user.password_too_short", "message": "password must be at least 8 characters" },
 *     { "code": "user.password_no_digit", "message": "password must contain a digit" }
 *   ]
 * }
 * }</pre>
 *
 * @param errors danh sách lỗi đã dịch theo ngôn ngữ của request
 */
public record ErrorBody(List<ErrorItem> errors) {

    public record ErrorItem(String code, String message) {
    }
}
