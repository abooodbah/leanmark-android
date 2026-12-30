package io.github.abooodbah.leanmark;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Serves test documents through pipes, as many real providers do, so the app
 * cannot rely on seeking or on a file path. Names ending in "-nosize" report no
 * size, like providers that stream from the network or an archive. Names
 * ending in "-strict" refuse a query with a column they do not have, as some
 * providers do.
 *
 * <p>Written in Java on purpose: Android runs this provider in the test
 * package's own process, where the Kotlin standard library is missing because
 * the build leaves it out of the test APK (the app already has it).
 */
public final class FixtureProvider extends ContentProvider {
    public static final String AUTHORITY = "io.github.abooodbah.leanmark.fixtures";

    /** About 1 MiB: the "300-page" document used for memory and scrolling. */
    public static final long LARGE_BYTES = 1L * 1024 * 1024;

    /** About 32 KiB of math.md, so the page scrolls: about 150 copies, 450 formulas. */
    public static final long MATH_LONG_BYTES = 32L * 1024;

    /**
     * About 1.5 MiB of code in one block: more than Android's clipboard takes
     * in one clip, and less than the page's own limit of 2,000,000
     * characters. The 1 MB binder buffer holds about 500,000 characters
     * where Android 8 sends a clip as UTF-16, and about twice that in ASCII
     * where newer Android sends it as UTF-8: API 34 took a 768 KiB clip.
     */
    public static final long CODE_BLOCK_BYTES = 1536L * 1024;

    /** Well past the 32 MiB limit, so a reader that stops at the limit visibly stops early. */
    public static final long HUGE_BYTES = 40L * 1024 * 1024;

    private static final ConcurrentHashMap<String, Long> WRITTEN = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Integer> QUERIES = new ConcurrentHashMap<>();

    public static Uri uri(String name) {
        return Uri.parse("content://" + AUTHORITY + "/" + name);
    }

    private interface Sink {
        void write(byte[] chunk) throws IOException;
    }

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public String getType(Uri uri) {
        String name = uri.getLastPathSegment();
        return name != null && name.endsWith(".txt") ? "text/plain" : "text/markdown";
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        String name = name(uri);
        QUERIES.merge(name, 1, Integer::sum);
        String[] columns = projection != null
            ? projection
            : new String[] {OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE};
        Object[] row = new Object[columns.length];
        for (int i = 0; i < columns.length; i++) {
            if (OpenableColumns.DISPLAY_NAME.equals(columns[i])) {
                // "-edited" and "-other" are other contents under the same name.
                row[i] = name.replace("-nosize", "").replace("-strict", "").replace("-edited", "").replace("-other", "");
            } else if (OpenableColumns.SIZE.equals(columns[i])) {
                try {
                    row[i] = name.contains("-nosize") ? null : sizeOf(name);
                } catch (IOException e) {
                    throw new IllegalArgumentException(name, e);
                }
            } else if (name.contains("-strict")) {
                throw new IllegalArgumentException("Invalid column " + columns[i]);
            }
        }
        MatrixCursor cursor = new MatrixCursor(columns);
        cursor.addRow(row);
        return cursor;
    }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"r".equals(mode)) throw new SecurityException("read only");
        String name = name(uri);
        ParcelFileDescriptor[] pipe;
        try {
            sizeOf(name); // Throws for unknown names before a pipe is made.
            pipe = ParcelFileDescriptor.createReliablePipe();
        } catch (IOException e) {
            throw new FileNotFoundException(e.toString());
        }
        WRITTEN.remove(name);
        ParcelFileDescriptor write = pipe[1];
        new Thread(() -> {
            long[] total = {0};
            try (OutputStream out = new ParcelFileDescriptor.AutoCloseOutputStream(write)) {
                write(name, chunk -> {
                    out.write(chunk);
                    total[0] += chunk.length;
                });
            } catch (IOException closed) {
                // The reader stopped early, which is what the size limit should do.
            }
            WRITTEN.put(name, total[0]);
        }).start();
        return pipe[0];
    }

    /**
     * "written": how many bytes the last stream of arg delivered, or -1 while
     * it runs. "queries": how often arg was queried since the last such call.
     */
    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        if ("queries".equals(method) && arg != null) {
            Integer count = QUERIES.remove(arg);
            Bundle queries = new Bundle();
            queries.putInt("count", count == null ? 0 : count);
            return queries;
        }
        if (!"written".equals(method) || arg == null) return null;
        Bundle result = new Bundle();
        Long bytes = WRITTEN.get(arg);
        result.putLong("bytes", bytes == null ? -1 : bytes);
        return result;
    }

    private static String name(Uri uri) {
        String name = uri.getLastPathSegment();
        if (name == null) throw new IllegalArgumentException(String.valueOf(uri));
        return name;
    }

    private long sizeOf(String name) throws IOException {
        long[] total = {0};
        write(name, chunk -> total[0] += chunk.length);
        return total[0];
    }

    private void write(String name, Sink out) throws IOException {
        String base = name.replace("-nosize", "").replace("-strict", "");
        switch (base) {
            case "simple.md":
            case "showcase.md":
            case "security.md":
            case "linked-document.md":
            case "long-outline.md":
            case "math.md":
            case "callouts.md":
            case "footnotes.md":
            case "code.md":
                out.write(asset("fixtures/" + base));
                break;
            case "long-outline-edited.md": {
                // The same file after an edit: a new section above, and more
                // text at the end. The first line is the same.
                String text = new String(asset("fixtures/long-outline.md"), StandardCharsets.UTF_8);
                int first = text.indexOf('\n') + 1;
                StringBuilder edited = new StringBuilder(text.substring(0, first));
                edited.append("\n## Added at the top\n\n");
                for (int i = 1; i <= 12; i++) edited.append("A new paragraph above, number ").append(i).append(".\n\n");
                edited.append(text.substring(first)).append("\n\n## Added at the end\n\nMore text.\n");
                out.write(edited.toString().getBytes(StandardCharsets.UTF_8));
                break;
            }
            case "long-outline-other.md": {
                // Another document that happens to have the same file name.
                String text = new String(asset("fixtures/long-outline.md"), StandardCharsets.UTF_8);
                out.write(("# Another document\n" + text.substring(text.indexOf('\n') + 1)).getBytes(StandardCharsets.UTF_8));
                break;
            }
            case "math-long.md":
                // The desktop's math fixture again and again: a document long
                // enough to scroll, with hundreds of formulas.
                repeat(asset("fixtures/math.md"), MATH_LONG_BYTES, out);
                break;
            case "math-utf16.md":
                // The math fixture as Windows Notepad saves "Unicode": UTF-16
                // with a byte order mark, which is not UTF-8.
                out.write(new byte[] {(byte) 0xFF, (byte) 0xFE});
                out.write(new String(asset("fixtures/math.md"), StandardCharsets.UTF_8)
                    .getBytes(StandardCharsets.UTF_16LE));
                break;
            case "math-huge.md":
                repeat(asset("fixtures/math.md"), HUGE_BYTES, out);
                break;
            case "code-long-block.md": {
                // The first block of the desktop's code fixture, its lines
                // repeated inside one untagged fence.
                String code = new String(asset("fixtures/code.md"), StandardCharsets.UTF_8);
                int start = code.indexOf("```js\n") + "```js\n".length();
                byte[] body = code.substring(start, code.indexOf("```", start)).getBytes(StandardCharsets.UTF_8);
                out.write("```\n".getBytes(StandardCharsets.UTF_8));
                for (long written = 0; written < CODE_BLOCK_BYTES; written += body.length) out.write(body);
                out.write("```\n".getBytes(StandardCharsets.UTF_8));
                break;
            }
            case "notes.txt":
                out.write(asset("fixtures/simple.md"));
                break;
            case "legacy-encoding.md":
                // The showcase as a legacy editor would save it in Windows-1252.
                // Characters outside that code page become "?", as they do there.
                out.write(new String(asset("fixtures/showcase.md"), StandardCharsets.UTF_8)
                    .getBytes(Charset.forName("windows-1252")));
                break;
            case "large-diagram.md": {
                // The same file with its first diagram moved up to the first
                // screen, where a reader can see when it is drawn.
                java.io.ByteArrayOutputStream large = new java.io.ByteArrayOutputStream();
                repeatReal(LARGE_BYTES, large::write);
                String text = new String(large.toByteArray(), StandardCharsets.UTF_8).replace("\r\n", "\n");
                int from = text.indexOf("```mermaid\n");
                int to = text.indexOf("\n```", from + 10) + 5;
                out.write(("# A diagram first\n\n" + text.substring(from, to) + "\n" + text.substring(0, from)
                    + text.substring(to)).getBytes(StandardCharsets.UTF_8));
                break;
            }
            case "large-top.md": // The same file under a name no place is kept for.
            case "large.md":
                repeatReal(LARGE_BYTES, out);
                break;
            case "huge.md":
                repeatReal(HUGE_BYTES, out);
                break;
            default:
                throw new FileNotFoundException(name);
        }
    }

    /** {@code text} and a blank line, repeated until at least {@code minimum} bytes are written. */
    private static void repeat(byte[] text, long minimum, Sink out) throws IOException {
        byte[] part = Arrays.copyOf(text, text.length + 2);
        part[text.length] = '\n';
        part[text.length + 1] = '\n';
        long written = 0;
        while (written < minimum) {
            out.write(part);
            written += part.length;
        }
    }

    /** The desktop repositories' own documentation, repeated up to minimum bytes. */
    private void repeatReal(long minimum, Sink out) throws IOException {
        String[] names = assets().list("real");
        if (names == null) throw new FileNotFoundException("real");
        Arrays.sort(names);
        byte[][] parts = new byte[names.length][];
        byte[] gap = "\n\n".getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < names.length; i++) {
            byte[] text = asset("real/" + names[i]);
            parts[i] = Arrays.copyOf(text, text.length + gap.length);
            System.arraycopy(gap, 0, parts[i], text.length, gap.length);
        }
        long written = 0;
        while (written < minimum) {
            for (byte[] part : parts) {
                out.write(part);
                written += part.length;
            }
        }
    }

    private AssetManager assets() {
        return getContext().getAssets();
    }

    private byte[] asset(String path) throws IOException {
        try (InputStream in = assets().open(path)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[16384];
            int read;
            while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
            return out.toByteArray();
        }
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
