/**
 * @file TempFileWriterTest.java
 * @module pocket-files-filesystem
 * @description Verifies the behavior of TempFileWriter.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;

class TempFileWriterTest {

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path tempDir;

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void shouldThrowExceptionWhenStorageDirectoriesIsNull() {
		// Act + Assert
		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> new TempFileWriter(null));

		assertEquals("storageDirectories must not be null", exception.getMessage());
	}

	@Test
	void shouldThrowExceptionWhenInputStreamIsNull() throws IOException {
		// Assert
		StorageDirectories storageDirectories = createStorageDirectories();
		StorageInitializer storageInitializer = new StorageInitializer(storageDirectories);
		storageInitializer.initialize();

		TempFileWriter tempFileWriter = new TempFileWriter(storageDirectories);

		NullPointerException exception = assertThrows(
				NullPointerException.class,
				() -> tempFileWriter.write(null));

		assertEquals("inputStream must not be null", exception.getMessage());
	}

	@Test
	void shouldWriteInputStreamToTempFile() throws IOException {
		// Arrange
		StorageDirectories storageDirectories = createStorageDirectories();
		StorageInitializer storageInitializer = new StorageInitializer(storageDirectories);

		storageInitializer.initialize();

		TempFileWriter tempFileWriter = new TempFileWriter(storageDirectories);

		// Act
		Path tempFilePath;

		try (InputStream inputStream = new ByteArrayInputStream("Hello".getBytes(StandardCharsets.UTF_8))) {
			tempFilePath = tempFileWriter.write(inputStream);
		}

		String content = Files.readString(tempFilePath);

		// Assert
		assertTrue(Files.exists(tempFilePath));
		assertTrue(Files.isRegularFile(tempFilePath));
		assertTrue(tempFilePath.startsWith(storageDirectories.getTempDirectory()));
		assertEquals("Hello", content);
	}

	@Test
	void shouldRemovePartialFileAndKeepCallerStreamOpen() throws IOException {
		var directories = createStorageDirectories();
		new StorageInitializer(directories).initialize();
		var failure = new IOException("fixture stream stops early");
		var closed = new java.util.concurrent.atomic.AtomicBoolean();
		var input = new InputStream() {
			private boolean started;

			@Override
			public int read() throws IOException {
				if (this.started) {
					throw failure;
				}
				this.started = true;
				return 1;
			}

			@Override
			public int read(byte[] bytes, int offset, int length) throws IOException {
				bytes[offset] = (byte) read();
				return 1;
			}

			@Override
			public void close() {
				closed.set(true);
			}
		};

		var actual = assertThrows(IOException.class, () -> new TempFileWriter(directories).write(input));
		assertTrue(actual == failure);
		assertTrue(!closed.get());
		try (var files = Files.list(directories.getTempDirectory())) {
			assertEquals(0, files.count());
		}
	}

	@Test
	void recordsTheEmptyFileHashAndSize() throws IOException {
		var directories = createStorageDirectories();
		new StorageInitializer(directories).initialize();

		var result = new TempFileWriter(directories).writeWithSha256(InputStream.nullInputStream());

		assertEquals(0, result.sizeBytes());
		assertEquals(0, Files.size(result.path()));
		assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", result.sha256());
	}

	@Test
	void handlesShortReadsWithoutHashingUnusedBufferBytes() throws IOException {
		var directories = createStorageDirectories();
		new StorageInitializer(directories).initialize();
		var input = new ByteArrayInputStream("Hello".getBytes(StandardCharsets.UTF_8)) {
			@Override
			public synchronized int read(byte[] bytes, int offset, int length) {
				return super.read(bytes, offset, Math.min(2, length));
			}
		};

		var result = new TempFileWriter(directories).writeWithSha256(input);

		assertEquals(5, result.sizeBytes());
		assertEquals("Hello", Files.readString(result.path()));
		assertEquals("185f8db32271fe25f561a6fc938b2e264306ec304eda518007d1764826381969", result.sha256());
	}

	/**
	 * ? === === === Methods === === ===
	 */

	private StorageDirectories createStorageDirectories() {
		// Создаем конфигурацию, которая содержит настройки хранилища.
		PocketFilesConfig config = PocketFilesConfig.builder()
				.baseDirectory(tempDir.resolve("pocket-files"))
				.build();

		return new StorageDirectories(config);
	}
}
