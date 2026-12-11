/**
 * @file LargeFileDeduplicationTest.java
 * @module pocket-files-sqlite
 * @description Exercises large streamed uploads and SHA-256 deduplication.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.storage.StorageDirectories;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Streams large fixture content without allocating an equally large byte array.
 */
class LargeFileDeduplicationTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final long FILE_SIZE = 256L * 1024 * 1024;
	private static final String ZERO_SHA256 = "a6d72ac7690f53be6ae46ba88506bd97302a093f7108472bd9efc3cefda06484";
	private static final String LAST_BYTE_SHA256 = "7f238069c61bcb5236c1fc2ffb59536748bda3328dcdc1b8122893a8d156c60d";

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path directory;

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void deduplicatesAStreamOf256MiBButNotOneWithADifferentFinalByte() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.directory).build();
		var pocketFiles = PocketFiles.create(config);

		var first = save(pocketFiles, 0);
		var duplicate = save(pocketFiles, 0);
		var changed = save(pocketFiles, 1);

		assertEquals(FILE_SIZE, first.physicalFileMetadata().sizeBytes());
		assertEquals(ZERO_SHA256, first.physicalFileMetadata().sha256());
		assertEquals(first.physicalFileMetadata().uuid(), duplicate.physicalFileMetadata().uuid());
		assertNotEquals(first.fileUsageMetadata().uuid(), duplicate.fileUsageMetadata().uuid());
		assertNotEquals(first.physicalFileMetadata().uuid(), changed.physicalFileMetadata().uuid());
		assertEquals(FILE_SIZE, Files.size(changed.storedFile().absolutePath()));
		assertEquals(LAST_BYTE_SHA256, changed.physicalFileMetadata().sha256());
		try (var files = Files.list(new StorageDirectories(config).getTempDirectory())) {
			assertEquals(0, files.count());
		}
	}

	@Test
	void abortingALargeUploadDoesNotLeaveAStagedOrPhysicalFile() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.directory).build();
		var pocketFiles = PocketFiles.create(config);
		var failure = new IOException("fixture stream stops early");
		var input = new GeneratedInput(FILE_SIZE, 0) {
			@Override
			public int read(byte[] buffer, int offset, int length) throws IOException {
				if (remaining <= FILE_SIZE / 2)
					throw failure;
				return super.read(buffer, offset, length);
			}
		};

		assertSame(
				failure,
				assertThrows(
						IOException.class,
						() -> pocketFiles.save(SaveFileCommand.at(input, "incomplete.bin"))));

		var directories = new StorageDirectories(config);
		try (var staged = Files.list(directories.getTempDirectory());
				var stored = Files.list(directories.getFilesDirectory())) {
			assertEquals(0, staged.count());
			assertEquals(0, stored.count());
		}
	}

	@Test
	void acceptsExactLimitAndRejectsOversizeBeforeCreatingMetadata() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.directory)
				.maxFileSizeBytes(65_536).build();
		var pocketFiles = PocketFiles.create(config);
		var input = new GeneratedInput(100_000, 1) {
			@Override
			public void close() {
				throw new AssertionError("PocketFiles must leave the input open");
			}
		};

		var error = assertThrows(
				FileSizeLimitExceededException.class,
				() -> pocketFiles.save(SaveFileCommand.at(input, "oversize.bin")));
		assertEquals(65_536, error.getMaxFileSizeBytes());
		assertEquals(100_000 - 65_537, input.remaining);
		var dirs = new StorageDirectories(config);
		try (var staged = Files.list(dirs.getTempDirectory());
				var stored = Files.list(dirs.getFilesDirectory())) {
			assertEquals(0, staged.count());
			assertEquals(0, stored.count());
		}

		var accepted = pocketFiles.save(SaveFileCommand.at(new GeneratedInput(65_536, 1), "fits.bin"));
		assertEquals(65_536, accepted.physicalFileMetadata().sizeBytes());
		assertEquals(65_536, Files.size(accepted.storedFile().absolutePath()));

		// Lowering the limit does not affect reads, but it does reject a new copy.
		var smallerConfig = PocketFilesConfig.builder().baseDirectory(this.directory)
				.maxFileSizeBytes(65_535).build();
		var smaller = PocketFiles.create(smallerConfig);
		assertEquals(
				accepted.storedFile().absolutePath(),
				smaller.open(accepted.fileUsageMetadata().uuid()).absolutePath());
		assertThrows(
				FileSizeLimitExceededException.class,
				() -> smaller.save(SaveFileCommand.at(new GeneratedInput(65_536, 1), "duplicate.bin")));
		assertTrue(Files.isRegularFile(accepted.storedFile().absolutePath()));
	}

	@Test
	void verifiesZeroNegativeAndDefaultLimits() throws Exception {
		assertThrows(IllegalArgumentException.class, () -> PocketFilesConfig.builder().maxFileSizeBytes(-1));
		assertEquals(
				Long.MAX_VALUE,
				PocketFilesConfig.builder().baseDirectory(this.directory).build().getMaxFileSizeBytes());

		var config = PocketFilesConfig.builder().baseDirectory(this.directory).maxFileSizeBytes(0).build();
		var pocketFiles = PocketFiles.create(config);
		var empty = pocketFiles.save(SaveFileCommand.at(InputStream.nullInputStream(), "empty.bin"));
		assertEquals(0, empty.physicalFileMetadata().sizeBytes());
		assertThrows(
				FileSizeLimitExceededException.class,
				() -> pocketFiles.save(SaveFileCommand.at(new GeneratedInput(1, 1), "nonempty.bin")));
	}

	@Test
	@Tag("large-file-smoke")
	void savesAndReopensARealFileOfThreeGiB() throws Exception {
		long size = 3L * 1024 * 1024 * 1024;
		assertTrue(Runtime.getRuntime().maxMemory() <= 128L * 1024 * 1024);
		var source = this.directory.resolve("source.bin");
		try (var output = Files.newOutputStream(source); var generated = new GeneratedInput(size, 1)) {
			assertEquals(size, generated.transferTo(output));
		}
		var config = PocketFilesConfig.builder().baseDirectory(this.directory.resolve("storage"))
				.maxFileSizeBytes(size).build();
		var pocketFiles = PocketFiles.create(config);
		SaveFileResult saved;
		try (var input = Files.newInputStream(source)) {
			saved = pocketFiles.save(SaveFileCommand.at(input, "source.bin"));
		}

		var reopened = PocketFiles.create(config).open(saved.fileUsageMetadata().uuid());
		assertFalse(Files.isSameFile(source, reopened.absolutePath()));
		assertEquals(size, reopened.physicalFileMetadata().sizeBytes());
		assertEquals(size, Files.size(reopened.absolutePath()));
		assertEquals(
				"a37448ae20b50e2fe51b6668e48bfc3c1376f745194f37f3f7ae6fa0ebd3f1cf",
				reopened.physicalFileMetadata().sha256());
		assertEquals(-1, Files.mismatch(source, reopened.absolutePath()));
		try (var staged = Files.list(new StorageDirectories(config).getTempDirectory())) {
			assertEquals(0, staged.count());
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	private static SaveFileResult save(PocketFiles pocketFiles, int lastByte) throws Exception {
		try (var generated = new GeneratedInput(FILE_SIZE, lastByte)) {
			var result = pocketFiles.save(SaveFileCommand.at(generated, "large.bin"));
			assertEquals(0, generated.remaining);
			assertTrue(generated.maxRequested <= 128 * 1024);
			return result;
		}
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	private static class GeneratedInput extends InputStream {

		/**
		 * ? === === === Fields === === ===
		 */

		private final int lastByte;
		protected long remaining;
		private int maxRequested;

		/**
		 * ? === === === Constructors === === ===
		 */

		GeneratedInput(long size, int lastByte) {
			this.remaining = size;
			this.lastByte = lastByte;
		}

		/**
		 * ? === === === Methods === === ===
		 */

		@Override
		public int read() {
			if (this.remaining == 0)
				return -1;
			return --this.remaining == 0 ? this.lastByte : 0;
		}

		@Override
		public int read(byte[] buffer, int offset, int length) throws IOException {
			if (length == 0)
				return 0;
			if (this.remaining == 0)
				return -1;
			this.maxRequested = Math.max(this.maxRequested, length);
			int count = (int) Math.min(length, this.remaining);
			Arrays.fill(buffer, offset, offset + count, (byte) 0);
			this.remaining -= count;
			if (this.remaining == 0)
				buffer[offset + count - 1] = (byte) this.lastByte;
			return count;
		}
	}
}
