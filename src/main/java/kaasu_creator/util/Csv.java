package kaasu_creator.util;

/**
 * Minimal CSV writing helpers (RFC 4180 style): every field is quoted and
 * embedded quotes are doubled, so titles and notes containing commas, quotes,
 * or newlines can never break a row.
 */
public final class Csv {

    private Csv() {}

    public static String escape(Object value) {
        String s = value == null ? "" : String.valueOf(value);
        return '"' + s.replace("\"", "\"\"") + '"';
    }

    public static String row(Object... fields) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(escape(fields[i]));
        }
        return sb.append("\r\n").toString();
    }
}
