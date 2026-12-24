package com.ascension.journal.internal;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

/**
 * One journal on the disk: a line of JSON for each thing written, compressed as it goes.
 *
 * <p>After {@link #flush} everything so far can be read back even if the server is killed the next moment: the compressor closes
 * its block and the file is handed to the disk. Only the end mark of the compressed file is missing then, which
 * {@code tools/read-journal.py} knows how to do without.
 *
 * <p>Used by the writing thread only.
 */
final class JournalFile implements AutoCloseable {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final Path path;
    private final FileChannel channel;
    private final GZIPOutputStream out;
    private long bytes;

    JournalFile(Path path) throws IOException {
        this.path = path;
        this.channel = FileChannel.open(path, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        OutputStream counted = new OutputStream() {
            @Override
            public void write(int b) throws IOException {
                write(new byte[] {(byte) b}, 0, 1);
            }

            @Override
            public void write(byte[] b, int off, int len) throws IOException {
                ByteBuffer left = ByteBuffer.wrap(b, off, len);
                while (left.hasRemaining()) {
                    channel.write(left);
                }
                bytes += len;
            }
        };
        this.out = new GZIPOutputStream(counted, 16 * 1024, true);
    }

    void write(Map<String, Object> line) throws IOException {
        out.write((GSON.toJson(line) + '\n').getBytes(StandardCharsets.UTF_8));
    }

    void flush() throws IOException {
        out.flush();
        channel.force(false);
    }

    long bytes() {
        return bytes;
    }

    Path path() {
        return path;
    }

    @Override
    public void close() throws IOException {
        try (channel) {
            out.close();
        }
    }
}
