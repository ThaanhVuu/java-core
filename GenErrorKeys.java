import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/*
 * Sinh class mã lỗi Java từ file messages .properties, mỗi key một method có đúng số tham số.
 *
 * Cách chạy (JDK 25, không cần compile trước):
 *     java GenErrorKeys.java <file.properties> <Output.java> [--package ten.package]
 * Thiếu tham số nào thì chương trình hỏi tham số đó.
 *
 * File đầu vào là một file bất kỳ trong bộ (messages.properties, messages_vi.properties...);
 * chương trình tự tìm các file cùng bộ trong thư mục đó và kiểm tra chéo. Dừng với exit code 1,
 * không sinh file, khi:
 *   - một key có trong file này nhưng thiếu trong file khác
 *   - số tham số hoặc kiểu tham số của một key khác nhau giữa các file
 *   - message có dấu % không hợp lệ (muốn in dấu % thì viết %%)
 *   - hai key cho ra cùng tên method
 *
 * Ví dụ:
 *     permission_group.name_exists=Nhóm quyền '%s' đã tồn tại
 *     ->  public static ErrorDetail permissionGroupNameExists(Object arg1)
 * Nơi ném truyền sai số tham số thì lỗi biên dịch.
 *
 * Kiểu tham số theo placeholder: %s và các loại khác -> Object, %d -> long, %f/%e/%g -> double.
 */
public final class GenErrorKeys {

    private static final Pattern SPEC =
            Pattern.compile("%(?:(\\d+)\\$)?([-#+ 0,(]*)\\d*(?:\\.\\d+)?([a-zA-Z%])");
    private static final Pattern PROPERTY_LINE = Pattern.compile(
            "((?:\\\\.|[^=:\\s\\\\])+)\\s*[=:]?\\s*(.*)$",
            Pattern.UNICODE_CHARACTER_CLASS | Pattern.DOTALL);
    private static final Pattern TRAILING_BACKSLASH = Pattern.compile("(?<!\\\\)(?:\\\\\\\\)*\\\\$");
    private static final Pattern UNICODE_ESCAPE = Pattern.compile("\\\\u([0-9a-fA-F]{4})");
    private static final Pattern ANY_ESCAPE = Pattern.compile("\\\\(.)");

    private static final String CONVERSIONS = "bBhHsScCdoxXeEfgGaAtT%n";
    private static final String INTEGER = "doxX";
    private static final String FLOAT = "eEfgGaA";

    private static final Set<String> JAVA_KEYWORDS = Set.copyOf(Arrays.asList((
            "abstract assert boolean break byte case catch char class const continue default do "
            + "double else enum extends final finally float for goto if implements import instanceof "
            + "int interface long native new package private protected public return short static "
            + "strictfp super switch synchronized this throw throws transient try void volatile while "
            + "true false null var yield record sealed permits").split("\\s+")));

    private static final BufferedReader STDIN =
            new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

    private GenErrorKeys() {}

    /** Lỗi dữ liệu đầu vào, dừng chương trình với exit code 1. */
    static final class GenError extends RuntimeException {
        GenError(String message) {
            super(message);
        }
    }

    private record Entry(String key, String message, List<String> types) {}

    private static String unescape(String text) {
        String decoded = UNICODE_ESCAPE.matcher(text).replaceAll(m ->
                Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(m.group(1), 16))));
        return ANY_ESCAPE.matcher(decoded).replaceAll(m -> {
            String c = m.group(1);
            return Matcher.quoteReplacement(switch (c) {
                case "n" -> "\n";
                case "t" -> "\t";
                default -> c;
            });
        });
    }

    private static String fileName(Path path) {
        return path.getFileName().toString();
    }

    /** Trả về map key -> message, giữ thứ tự trong file. */
    private static Map<String, String> readProperties(Path path) {
        String text;
        try {
            text = Files.readString(path, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new GenError(fileName(path) + ": không đọc được file (" + e.getMessage() + ")");
        }
        Map<String, String> entries = new LinkedHashMap<>();
        List<String> lines = text.lines().toList();
        String pending = "";
        for (int n = 0; n < lines.size(); n++) {
            String line = pending + lines.get(n).stripLeading();
            pending = "";
            if (line.isEmpty() || "#!".indexOf(line.charAt(0)) >= 0) {
                continue;
            }
            if (TRAILING_BACKSLASH.matcher(line).find()) {
                pending = line.substring(0, line.length() - 1);
                continue;
            }
            Matcher m = PROPERTY_LINE.matcher(line);
            if (!m.lookingAt()) {
                continue;
            }
            String key = unescape(m.group(1));
            if (entries.containsKey(key)) {
                throw new GenError(fileName(path) + ":" + (n + 1) + ": key '" + key + "' khai báo hai lần");
            }
            entries.put(key, unescape(m.group(2)));
        }
        return entries;
    }

    /** Trả về list kiểu Java theo thứ tự tham số, ví dụ [Object, long]. */
    private static List<String> parameters(String message, String where) {
        TreeMap<Integer, String> slots = new TreeMap<>();
        int sequential = 0;
        int i = 0;
        while (true) {
            i = message.indexOf('%', i);
            if (i < 0) {
                break;
            }
            Matcher m = SPEC.matcher(message);
            m.region(i, message.length());
            if (!m.lookingAt() || CONVERSIONS.indexOf(m.group(3).charAt(0)) < 0) {
                throw new GenError(where + ": dấu % không hợp lệ ở vị trí " + i
                        + " (muốn in % thì viết %%)");
            }
            String index = m.group(1);
            String flags = m.group(2);
            char conversion = m.group(3).charAt(0);
            boolean isInteger = INTEGER.indexOf(conversion) >= 0;
            boolean isFloat = FLOAT.indexOf(conversion) >= 0;
            if (!(isInteger || isFloat) && flags.chars().anyMatch(c -> " +0,(".indexOf(c) >= 0)) {
                throw new GenError(where + ": '" + m.group() + "' không hợp lệ (muốn in % thì viết %%)");
            }
            i = m.end();
            if (conversion == '%' || conversion == 'n') {
                continue;
            }
            int position;
            if (index == null) {
                position = ++sequential;
            } else {
                try {
                    position = Integer.parseInt(index);
                } catch (NumberFormatException e) {
                    throw new GenError(where + ": chỉ số tham số quá lớn (" + index + ")");
                }
                if (position == 0) {
                    throw new GenError(where + ": chỉ số tham số bắt đầu từ 1 (%1$s)");
                }
            }
            String kind = isInteger ? "long" : isFloat ? "double" : "Object";
            String previous = slots.putIfAbsent(position, kind);
            if (previous != null && !previous.equals(kind)) {
                throw new GenError(where + ": tham số " + position + " dùng hai kiểu khác nhau");
            }
        }
        int expected = 1;
        for (int position : slots.keySet()) {
            if (position != expected) {
                throw new GenError(where + ": thiếu tham số số " + expected);
            }
            expected++;
        }
        return List.copyOf(slots.values());
    }

    /** Tìm mọi file cùng bộ với source: base.properties và base_locale.properties. */
    private static List<Path> bundleFiles(Path source) {
        String name = fileName(source);
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String base = stem.replaceFirst("_[a-z]{2,3}(?:_[A-Z]{2})?$", "");
        Pattern pattern = Pattern.compile(
                Pattern.quote(base) + "(?:_[a-z]{2,3}(?:_[A-Z]{2})?)?\\.properties");
        Path dir = source.toAbsolutePath().getParent();
        try (Stream<Path> list = Files.list(dir)) {
            return list.filter(p -> pattern.matcher(fileName(p)).matches())
                    .sorted(Comparator.comparing(GenErrorKeys::fileName))
                    .toList();
        } catch (IOException e) {
            throw new GenError("không đọc được thư mục " + dir + ": " + e.getMessage());
        }
    }

    private static String methodName(String key) {
        List<String> words = Arrays.stream(key.split("[^0-9A-Za-z]+"))
                .filter(w -> !w.isEmpty())
                .toList();
        if (words.isEmpty()) {
            throw new GenError("key '" + key + "' không đặt tên method được");
        }
        StringBuilder name = new StringBuilder(words.getFirst().toLowerCase(Locale.ROOT));
        for (String w : words.subList(1, words.size())) {
            name.append(w.substring(0, 1).toUpperCase(Locale.ROOT))
                    .append(w.substring(1).toLowerCase(Locale.ROOT));
        }
        String result = name.toString();
        if (Character.isDigit(result.charAt(0))) {
            result = "e" + result;
        }
        return JAVA_KEYWORDS.contains(result) ? result + "_" : result;
    }

    private static String quoted(List<String> types) {
        return types.stream().map(t -> "'" + t + "'").collect(Collectors.joining(", ", "[", "]"));
    }

    /** Đọc và kiểm tra chéo các file; trả về các key kèm message của file đầu tiên. */
    private static List<Entry> checkBundle(List<Path> files) {
        Map<Path, Map<String, String>> data = new LinkedHashMap<>();
        for (Path f : files) {
            data.put(f, readProperties(f));
        }
        Path reference = files.getFirst();
        List<String> errors = new ArrayList<>();
        Set<String> allKeys = new LinkedHashSet<>();
        data.values().forEach(m -> allKeys.addAll(m.keySet()));
        List<Entry> result = new ArrayList<>();

        for (String key : allKeys) {
            List<String> missing = files.stream()
                    .filter(f -> !data.get(f).containsKey(key))
                    .map(GenErrorKeys::fileName)
                    .toList();
            if (!missing.isEmpty()) {
                errors.add("key '" + key + "' thiếu trong: " + String.join(", ", missing));
                continue;
            }
            Map<String, List<String>> signatures = new LinkedHashMap<>();
            for (Path f : files) {
                try {
                    signatures.put(fileName(f),
                            parameters(data.get(f).get(key), fileName(f) + " '" + key + "'"));
                } catch (GenError e) {
                    errors.add(e.getMessage());
                }
            }
            if (signatures.size() != files.size()) {
                continue;
            }
            if (new HashSet<>(signatures.values()).size() > 1) {
                String detail = signatures.entrySet().stream()
                        .map(e -> e.getKey() + ": " + e.getValue().size() + " tham số " + quoted(e.getValue()))
                        .collect(Collectors.joining(", "));
                errors.add("key '" + key + "' lệch tham số giữa các file (" + detail + ")");
                continue;
            }
            result.add(new Entry(key, data.get(reference).get(key), signatures.get(fileName(reference))));
        }

        Map<String, String> names = new HashMap<>();
        for (Entry e : result) {
            String name = methodName(e.key());
            String existing = names.put(name, e.key());
            if (existing != null) {
                errors.add("key '" + existing + "' và '" + e.key() + "' cùng ra tên method " + name + "()");
            }
        }
        if (!errors.isEmpty()) {
            throw new GenError(String.join("\n", errors));
        }
        if (result.isEmpty()) {
            throw new GenError("không có key nào");
        }
        return result;
    }

    private static String javadoc(String text) {
        String collapsed = text.isBlank() ? "" : String.join(" ", text.strip().split("(?U)\\s+"));
        return collapsed
                .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("*/", "*&#47;").replace("@", "&#64;").replace("{", "&#123;");
    }

    private static String inferPackage(Path output) {
        Path parent = output.toAbsolutePath().normalize().getParent();
        List<String> parts = new ArrayList<>();
        if (parent != null) {
            for (Path p : parent) {
                parts.add(p.toString());
            }
        }
        for (String scope : List.of("main", "test")) {
            for (int i = 0; i + 2 < parts.size(); i++) {
                if (parts.get(i).equals("src") && parts.get(i + 1).equals(scope)
                        && parts.get(i + 2).equals("java")) {
                    return String.join(".", parts.subList(i + 3, parts.size()));
                }
            }
        }
        return null;
    }

    private static String render(String className, String pkg, List<Path> files, List<Entry> entries) {
        List<String> lines = new ArrayList<>();
        if (!pkg.isEmpty()) {
            lines.addAll(List.of("package " + pkg + ";", ""));
        }
        if (!"core.common.exception".equals(pkg)) {
            lines.addAll(List.of("import core.common.exception.ErrorDetail;", ""));
        }
        String sources = files.stream()
                .map(f -> "{@code " + fileName(f) + "}")
                .collect(Collectors.joining(", "));
        lines.addAll(List.of(
                "/**",
                " * Mã lỗi sinh tự động từ " + sources + " bằng GenErrorKeys.java.",
                " * Không sửa tay: sửa file .properties rồi chạy lại script.",
                " */",
                "public final class " + className + " {",
                "",
                "    private " + className + "() {}"));
        for (Entry e : entries) {
            List<String> types = e.types();
            StringBuilder params = new StringBuilder();
            StringBuilder args = new StringBuilder();
            for (int i = 1; i <= types.size(); i++) {
                if (i > 1) {
                    params.append(", ");
                }
                params.append(types.get(i - 1)).append(" arg").append(i);
                args.append(", arg").append(i);
            }
            String escaped = e.key().replace("\\", "\\\\").replace("\"", "\\\"");
            lines.addAll(List.of(
                    "",
                    "    /** " + javadoc(e.message()) + " */",
                    "    public static ErrorDetail " + methodName(e.key()) + "(" + params + ") {",
                    "        return new ErrorDetail(\"" + escaped + "\"" + args + ");",
                    "    }"));
        }
        lines.addAll(List.of("}", ""));
        return String.join("\n", lines);
    }

    private static String ask(String prompt) throws IOException {
        System.out.print(prompt);
        System.out.flush();
        String line = STDIN.readLine();
        if (line == null) {
            throw new GenError("hết dữ liệu nhập khi đang hỏi: " + prompt.strip());
        }
        return line.strip();
    }

    private static Path expand(String raw) {
        if (raw.equals("~") || raw.startsWith("~/") || raw.startsWith("~\\")) {
            raw = System.getProperty("user.home") + raw.substring(1);
        }
        return Path.of(raw);
    }

    private static void usage(PrintStreamLike out) {
        out.println("Cách dùng: java GenErrorKeys.java [file.properties] [Output.java] [--package ten.package]");
        out.println("  file.properties  một file trong bộ (vi hay en đều được)");
        out.println("  Output.java      file .java đầu ra");
        out.println("  --package        package của class; mặc định suy từ đường dẫn đầu ra");
    }

    /** Cho phép dùng chung một hàm usage cho stdout và stderr. */
    @FunctionalInterface
    private interface PrintStreamLike {
        void println(String line);
    }

    private static void usageError(String message) {
        System.err.println("LỖI: " + message);
        usage(System.err::println);
        System.exit(2);
    }

    public static void main(String[] args) {
        String pkg = null;
        List<String> positional = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            if (a.equals("-h") || a.equals("--help")) {
                usage(System.out::println);
                return;
            } else if (a.equals("--package")) {
                if (++i >= args.length) {
                    usageError("--package cần một giá trị");
                    return;
                }
                pkg = args[i];
            } else if (a.startsWith("--package=")) {
                pkg = a.substring("--package=".length());
            } else if (a.startsWith("-") && a.length() > 1) {
                usageError("tham số không nhận ra: " + a);
                return;
            } else {
                positional.add(a);
            }
        }
        if (positional.size() > 2) {
            usageError("thừa tham số: " + String.join(" ", positional.subList(2, positional.size())));
            return;
        }

        try {
            String inputArg = !positional.isEmpty() ? positional.get(0) : "";
            String outputArg = positional.size() > 1 ? positional.get(1) : "";
            Path source = expand(inputArg.isEmpty() ? ask("File .properties đầu vào: ") : inputArg);
            Path output = expand(outputArg.isEmpty() ? ask("File .java đầu ra: ") : outputArg);

            if (!Files.isRegularFile(source)) {
                throw new GenError("không tìm thấy file " + source);
            }
            String outputName = fileName(output);
            if (!outputName.endsWith(".java") || outputName.length() == ".java".length()) {
                throw new GenError("file đầu ra phải có đuôi .java");
            }
            String className = outputName.substring(0, outputName.length() - ".java".length());

            String resolvedPackage = pkg != null ? pkg : inferPackage(output);
            if (resolvedPackage == null) {
                resolvedPackage = ask("Package (bỏ trống nếu không có): ");
            }
            List<Path> files = bundleFiles(source);
            List<Entry> entries = checkBundle(files);

            Path absoluteOutput = output.toAbsolutePath();
            Files.createDirectories(absoluteOutput.getParent());
            Files.writeString(absoluteOutput, render(className, resolvedPackage, files, entries),
                    StandardCharsets.UTF_8);
            System.out.println("Đã sinh " + entries.size() + " mã lỗi từ " + files.size()
                    + " file vào " + output);
        } catch (GenError e) {
            System.err.println("LỖI:\n" + e.getMessage());
            System.exit(1);
        } catch (IOException e) {
            System.err.println("LỖI:\n" + e.getMessage());
            System.exit(1);
        }
    }
}
