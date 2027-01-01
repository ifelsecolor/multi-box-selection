package multibox;

import java.io.*;
import java.nio.file.*;
import java.util.concurrent.*;
import java.util.zip.GZIPOutputStream;

public final class BlueprintWriter {
    private static final int MAGIC = 182827830;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(
        Thread.ofPlatform().daemon().name("Multi Box - gzip and save").factory());

    public static CompletableFuture<Path> submit(Path path, byte[] header, byte[] png, byte[] blocks) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                write(path,header,png,blocks);
                return path;
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        },WORKER);
    }

    private static void write(Path path, byte[] header, byte[] png, byte[] blocks) throws IOException {
        var compressed = new ByteArrayOutputStream();
        try (var gzip = new GZIPOutputStream(compressed)) { gzip.write(blocks); }
        Path temp = Files.createTempFile(path.toAbsolutePath().getParent(),".multi-box-", ".tmp");
        try {
            try (var output = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(temp)))) {
                output.writeInt(MAGIC);
                output.writeInt(header.length);
                output.write(header);
                output.writeInt(png.length);
                output.write(png);
                output.writeInt(compressed.size());
                compressed.writeTo(output);
            }
            Files.move(temp,path);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
