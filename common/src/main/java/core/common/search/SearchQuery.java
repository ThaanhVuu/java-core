package core.common.search;

import java.util.List;

/**
 * Yêu cầu tìm kiếm có phân trang do client gửi lên.
 *
 * <p>Mọi field đều có thể {@code null}; khi đó {@code Searches} dùng giá trị mặc định khai báo
 * trong {@code SearchSpec}. Chỉ những filter và field sắp xếp đã khai báo trong {@code SearchSpec}
 * mới được chấp nhận.
 *
 * <p>Ví dụ request body: trang thứ hai, 20 phần tử mỗi trang, tên chứa "admin" và đang ACTIVE,
 * sắp xếp theo tên tăng dần:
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
 *
 * <p>Request tương đương khi tạo bằng code (ví dụ trong test); body rỗng {@code {}} tương ứng với
 * {@code new SearchRequest(null, null, null, null, null)}:
 *
 * <pre>{@code
 * var request = new SearchRequest(1, 20,
 *         List.of(new SearchRequest.Filter("name", "admin"),
 *                 new SearchRequest.Filter("status", "ACTIVE")),
 *         "name", SortDir.ASC);
 * }</pre>
 *
 * @param page    số trang, bắt đầu từ 0; {@code null} hoặc số âm được coi là 0
 * @param limit   số phần tử mỗi trang; {@code null} hoặc {@code <= 0} thì dùng giá trị mặc định,
 *                lớn hơn mức tối đa thì bị giới hạn về mức tối đa
 * @param filter  các điều kiện lọc, kết hợp với nhau bằng AND; {@code null} nghĩa là không lọc
 * @param sortBy  tên field sắp xếp; {@code null} thì dùng sắp xếp mặc định của {@code SearchSpec}
 * @param sortDir chiều sắp xếp; {@code null} thì dùng chiều mặc định của {@code SearchSpec}
 */
public record SearchQuery(Integer page, Integer limit, List<Filter> filter,
                          String sortBy, SortDir sortDir) {
    /** Trang mặc định khi client không gửi {@code page}. */
    public static final int DEFAULT_PAGE = 0;

    /** Số phần tử mỗi trang mặc định khi client không gửi {@code limit}. */
    public static final int DEFAULT_LIMIT = 30;

    /** Số phần tử mỗi trang tối đa client được yêu cầu. */
    public static final int MAX_LIMIT = 1000;

    /** Số điều kiện lọc tối đa trong một request. */
    public static final int MAX_FILTERS = 20;

    /** Độ dài tối đa của {@code sortBy}. */
    public static final int MAX_SORT_BY_LENGTH = 64;

    /** Field sắp xếp mặc định; mọi {@code SearchSpec} phải cho phép sắp xếp theo field này. */
    public static final String DEFAULT_SORT_BY = "createdAt";

    /** Chiều sắp xếp mặc định. */
    public static final SortDir DEFAULT_SORT_DIR = SortDir.DESC;
    /**
     * Một điều kiện lọc.
     *
     * @param property tên filter, phải trùng với tên đã khai báo qua {@code SearchSpec#filter}
     * @param value    giá trị cần so sánh; {@code null} hoặc chuỗi blank thì điều kiện này bị bỏ
     *                 qua. Với {@code Operator#IN} có thể là một collection
     */
    public record Filter(String property, Object value) {}
}
