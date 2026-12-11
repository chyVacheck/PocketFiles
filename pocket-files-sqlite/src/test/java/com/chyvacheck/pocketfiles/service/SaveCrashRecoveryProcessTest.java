/**
 * @file SaveCrashRecoveryProcessTest.java
 * @module pocket-files-sqlite
 * @description Verifies process loss during save with actual files and SQLite.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.storage.FileSystemStorage;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.sqlite.SqliteMetadataStore;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class SaveCrashRecoveryProcessTest {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final int FORCED_EXIT = 71;
	private static final String ORIGINAL = "Safe previously committed content";
	private static final String NEW = "Content from the second JVM";

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path temp;

	/**
	 * ? === === === Tests === === ===
	 */

	@ParameterizedTest
	@EnumSource(value = FaultPoint.class, names = "LIVE_PUBLICATION", mode = EnumSource.Mode.EXCLUDE)
	void reopensAfterARealInterruption(FaultPoint point) throws Exception {
		var config = config(this.temp.resolve("store"));
		var original = save(PocketFiles.create(config), ORIGINAL);
		var receipt = this.runWorker(config, point);

		assertEquals(1, countFiles(this.temp.resolve("store/.save-recovery")));
		assertEquals(point != FaultPoint.BEFORE_PUBLISH, Files.isRegularFile(receipt.path()));
		if (point != FaultPoint.BEFORE_PUBLISH)
			assertEquals(NEW, Files.readString(receipt.path()));

		// Repeat startup to exercise idempotence; the prior usage must remain intact.
		for (int run = 0; run < 2; run++) {
			var reopened = PocketFiles.create(config);
			assertEquals(ORIGINAL, Files.readString(reopened.open(original.fileUsageMetadata().uuid()).absolutePath()));
			assertEquals(0, countFiles(this.temp.resolve("store/.save-recovery")));
			assertEquals(0, countFiles(this.temp.resolve("store/.tmp")));
			if (point == FaultPoint.AFTER_COMMIT) {
				assertEquals(NEW, Files.readString(reopened.open(receipt.usageId()).absolutePath()));
				assertEquals(2, countFiles(this.temp.resolve("store/files")));
			} else {
				assertThrows(IllegalArgumentException.class, () -> reopened.open(receipt.usageId()));
				assertFalse(Files.exists(receipt.path()));
				assertEquals(1, countFiles(this.temp.resolve("store/files")));
			}
		}

		if (point == FaultPoint.AFTER_COMMIT) {
			var store = new SqliteMetadataStore(config);
			long usages = store.read(
					session -> session.countActiveUsages(
							session.findUsageByUuid(receipt.usageId()).orElseThrow().physicalFileId()));
			assertEquals(1L, usages, "recovery must not insert a second usage");
		}
	}

	@Test
	void recoveryLeavesAWriterInAnotherJvmAloneUntilItExits() throws Exception {
		var config = config(this.temp.resolve("store"));
		PocketFiles.create(config);
		var process = this.startWorker(config, FaultPoint.LIVE_PUBLICATION);
		try {
			Path signal = this.temp.resolve("receipt.txt");
			long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
			while (!Files.exists(signal)
					&& process.isAlive()
					&& System.nanoTime() < deadline)
				Thread.sleep(25);
			assertTrue(
					process.isAlive()
							&& Files.exists(signal),
					() -> diagnostic(this.temp.resolve("worker.log")));
			var receipt = readReceipt(signal);
			assertTrue(Files.isRegularFile(receipt.path()));

			// Do not initialize the SQLite schema during another process's write transaction.
			new FileSystemStorage(config).recover(new SqliteMetadataStore(config));
			assertTrue(Files.isRegularFile(receipt.path()));
			assertEquals(1, countFiles(this.temp.resolve("store/.save-recovery")));

			process.destroyForcibly();
			assertTrue(process.waitFor(10, TimeUnit.SECONDS));
			PocketFiles.create(config);
			assertFalse(Files.exists(receipt.path()));
			assertEquals(0, countFiles(this.temp.resolve("store/.save-recovery")));
		} finally {
			if (process.isAlive())
				process.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
		}
	}

	@Test
	void malformedReceiptIsLeftForInspectionWithoutChangingStoredContent() throws Exception {
		var config = config(this.temp.resolve("store"));
		var saved = save(PocketFiles.create(config), ORIGINAL);
		var root = Files.createDirectories(this.temp.resolve("store/.save-recovery"));
		var invalid = Files.writeString(root.resolve(UUID.randomUUID() + ".intent"), "incomplete entry");

		var reopened = PocketFiles.create(config);
		assertTrue(Files.isRegularFile(invalid));
		assertEquals(ORIGINAL, Files.readString(reopened.open(saved.fileUsageMetadata().uuid()).absolutePath()));
	}

	@Test
	@EnabledOnOs({OS.LINUX, OS.MAC})
	void recoveryDoesNotFollowASymlinkOutsideTheFilesDirectory() throws Exception {
		var config = config(this.temp.resolve("store"));
		PocketFiles.create(config);
		var unrelated = Files.createDirectories(this.temp.resolve("unrelated"));
		var payload = Files.writeString(unrelated.resolve(UUID.randomUUID() + ".txt"), ORIGINAL);
		Files.createSymbolicLink(this.temp.resolve("store/files/escape"), unrelated);
		var root = Files.createDirectories(this.temp.resolve("store/.save-recovery"));
		var marker = Files.writeString(
				root.resolve(UUID.randomUUID() + ".intent"),
				"1\nescape/" + payload.getFileName() + "\npocket-files-1.tmp\n");

		PocketFiles.create(config);
		assertTrue(Files.isRegularFile(marker), "unsafe destination must not be treated as reconciled");
		assertEquals(ORIGINAL, Files.readString(payload));
	}

	/**
	 * ? === === === Methods === === ===
	 */

	private Receipt runWorker(PocketFilesConfig config, FaultPoint point) throws Exception {
		var process = this.startWorker(config, point);
		try {
			assertTrue(process.waitFor(20, TimeUnit.SECONDS), "worker did not exit");
			assertEquals(FORCED_EXIT, process.exitValue(), () -> diagnostic(this.temp.resolve("worker.log")));
			return readReceipt(this.temp.resolve("receipt.txt"));
		} finally {
			if (process.isAlive())
				process.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
		}
	}

	private Process startWorker(PocketFilesConfig config, FaultPoint point) throws Exception {
		var dependencies = new LinkedHashSet<Path>();
		for (Class<?> type : Arrays.asList(
				CrashWorker.class,
				PocketFiles.class,
				SqliteMetadataStore.class,
				FileSystemStorage.class,
				org.sqlite.JDBC.class,
				Class.forName("org.slf4j.LoggerFactory"))) {
			dependencies.add(Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()));
		}
		String classpath = String.join(File.pathSeparator, dependencies.stream().map(Path::toString).toList());
		String launcher = System.getProperty("os.name").startsWith("Windows") ? "java.exe" : "java";
		return new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", launcher).toString(),
				"-cp", classpath, CrashWorker.class.getName(), config.getBaseDirectory().toString(),
				point.name(), this.temp.resolve("receipt.txt").toString())
				.redirectErrorStream(true).redirectOutput(this.temp.resolve("worker.log").toFile()).start();
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	private static String diagnostic(Path file) {
		try {
			return Files.readString(file);
		} catch (IOException failure) {
			return failure.toString();
		}
	}

	private static long countFiles(Path directory) throws IOException {
		if (!Files.exists(directory))
			return 0L;
		try (var paths = Files.walk(directory)) {
			return paths.filter(Files::isRegularFile).count();
		}
	}

	private static PocketFilesConfig config(Path path) {
		return PocketFilesConfig.builder().baseDirectory(path).build();
	}

	private static ByteArrayInputStream bytes(String value) {
		return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
	}

	private static SaveFileResult save(PocketFiles files, String value) throws IOException, MetadataException {
		return files.save(SaveFileCommand.at(bytes(value), "sample.txt"));
	}

	private static Receipt readReceipt(Path path) throws IOException {
		var values = Files.readAllLines(path);
		return new Receipt(UUID.fromString(values.get(0)), Path.of(values.get(1)));
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	private record Receipt(UUID usageId, Path path) {

		/**
		 * ? === === === Methods === === ===
		 */

		void write(Path destination) throws IOException {
			// Publish the signal only after both lines are complete.
			Path staging = destination.resolveSibling("receipt.pending");
			Files.writeString(staging, this.usageId + "\n" + this.path + "\n");
			Files.move(staging, destination);
		}
	}

	private enum FaultPoint {
		BEFORE_PUBLISH, AFTER_PUBLISH, AFTER_COMMIT, LIVE_PUBLICATION
	}

	public static final class CrashWorker {

		/**
		 * ? === === === Static Methods === === ===
		 */

		public static void main(String[] args) throws Exception {
			var config = config(Path.of(args[0]));
			var point = FaultPoint.valueOf(args[1]);
			var signal = Path.of(args[2]);

			if (point == FaultPoint.BEFORE_PUBLISH) {
				var storage = new FileSystemStorage(config);
				PocketFiles.createWithAdapters(new SqliteMetadataStore(config), storage);
				var staged = storage.stage(bytes(NEW), "sample.txt");
				var candidate = storage.plan(staged, LocalDateTime.now());
				var receipt = new Receipt(UUID.randomUUID(), candidate.absolutePath());
				try (var lease = storage.record(receipt.usageId(), staged, candidate)) {
					receipt.write(signal);
					Runtime.getRuntime().halt(FORCED_EXIT);
				}
			} else {
				var sqlite = new SqliteMetadataStore(config);
				var workerStore = new MetadataStore() {
					@Override
					public void initialize() throws MetadataException {
						sqlite.initialize();
					}

					@Override
					public <T> T read(ReadWork<T> work) throws IOException, MetadataException {
						return sqlite.read(work);
					}

					@Override
					public <T> T inTransaction(WriteWork<T> work) throws MetadataException {
						var output = sqlite.inTransaction(session -> {
							var result = work.execute(session);
							if (point != FaultPoint.AFTER_COMMIT)
								signalAndStop((SaveFileResult) result, signal, point);
							return result;
						});
						signalAndStop((SaveFileResult) output, signal, point);
						return output;
					}
				};
				save(PocketFiles.createWithAdapters(workerStore, new FileSystemStorage(config)), NEW);
			}
			throw new AssertionError("Worker did not stop at the requested fault point");
		}

		private static void signalAndStop(SaveFileResult result, Path signal, FaultPoint point)
				throws MetadataException {
			try {
				new Receipt(result.fileUsageMetadata().uuid(), result.storedFile().absolutePath()).write(signal);
				if (point == FaultPoint.LIVE_PUBLICATION) {
					// The parent terminates this process only after performing live recovery.
					Thread.sleep(30_000);
					throw new AssertionError("Parent did not terminate the active writer");
				}
				Runtime.getRuntime().halt(FORCED_EXIT);
			} catch (IOException | InterruptedException failure) {
				throw new MetadataException("Could not signal the parent process", failure);
			}
		}
	}
}
