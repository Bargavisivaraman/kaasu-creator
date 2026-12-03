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
        // Spreadsheet apps execute cells starting with = + - @ (or a stray
        // tab/CR) as formulas even inside quoted CSV fields, so a title like
        // =HYPERLINK(...) would run on open. Plain numbers (e.g. -5.00) are
        // left untouched; anything else gets a leading apostrophe, which
        // Excel/Sheets treat as "display as text".
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0
                && !s.matches("-?\\d+(\\.\\d+)?")) {
            s = "'" + s;
        }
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
