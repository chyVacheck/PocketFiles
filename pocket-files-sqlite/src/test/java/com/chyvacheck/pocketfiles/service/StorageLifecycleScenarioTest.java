/**
 * @file StorageLifecycleScenarioTest.java
 * @module pocket-files-sqlite
 * @description Cross-checks real storage against a small reference model.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.config.DirectoryDepth;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.config.path.DateFilePathLayout;
import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.status.FileUsageStatus;
import com.chyvacheck.pocketfiles.metadata.status.PhysicalFileStatus;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class StorageLifecycleScenarioTest {

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path temp;

	/**
	 * ? === === === Tests === === ===
	 */

	@ParameterizedTest
	@ValueSource(longs = {4, 17, 61, 93, 210})
	void followsReferenceModelAcrossReopensAndPathLayoutChanges(long seed) throws Exception {
		var random = new Random(seed);
		var hashed = PocketFilesConfig.builder().baseDirectory(this.temp).build();
		var dated = PocketFilesConfig.builder().baseDirectory(this.temp)
				.filePathLayout(DateFilePathLayout.at(DirectoryDepth.DAY)).build();
		var files = PocketFiles.create(hashed);
		var blobs = new HashMap<String, Blob>();
		var usages = new ArrayList<Usage>();
		var knownUsageIds = new HashSet<UUID>();

		for (int step = 0; step < 80; step++) {
			var context = "seed=" + seed + ", step=" + step;
			int operation = usages.isEmpty() ? 0 : random.nextInt(7);
			if (operation == 0
					|| operation == 1) {
				String content = "fixture-" + random.nextInt(6);
				var result = save(files, content, "name-" + step + ".txt");
				var proposed = new Blob(result.physicalFileMetadata().uuid(), result.storedFile().absolutePath(),
						content);
				var previous = blobs.putIfAbsent(content, proposed);
				var expected = previous == null ? proposed : previous;
				assertEquals(expected, proposed, context);
				var usageId = result.fileUsageMetadata().uuid();
				assertTrue(knownUsageIds.add(usageId), context);
				usages.add(new Usage(usageId, expected));
			} else if (operation == 6) {
				files = PocketFiles.create(random.nextBoolean() ? hashed : dated);
			} else {
				var usage = usages.get(random.nextInt(usages.size()));
				boolean current = usage.blob.equals(blobs.get(usage.blob.content()));
				switch (operation) {
					case 2 -> {
						if (usage.active) {
							assertEquals(FileUsageStatus.DELETED, files.delete(usage.id).status(), context);
							usage.active = false;
						}
					}
					case 3 -> {
						if (!usage.active
								&& current) {
							assertEquals(FileUsageStatus.ACTIVE, files.restore(usage.id).status(), context);
							usage.active = true;
						}
					}
					case 4 -> {
						if (!usage.active
								&& current
								&& usages.stream().noneMatch(
										u -> u.active
												&& u.blob.equals(usage.blob))) {
							assertEquals(PhysicalFileStatus.DELETED, files.purge(usage.id).status(), context);
							blobs.remove(usage.blob.content());
							assertFalse(Files.exists(usage.blob.path()), context);
						}
					}
					case 5 -> {
						if (usage.active)
							checkOpen(files, usage, context);
						else {
							var instance = files;
							assertThrows(IllegalArgumentException.class, () -> instance.open(usage.id), context);
						}
					}
					default -> throw new AssertionError("Unexpected operation");
				}
			}

			if (step % 10 == 0)
				verify(files, blobs, usages, context);
		}
		verify(PocketFiles.create(hashed), blobs, usages, "last reopen; seed=" + seed);
	}

	@Test
	void twoOverlappingUploadsUseOneBlobAndTwoUsages() throws Exception {
		var config = PocketFilesConfig.builder().baseDirectory(this.temp).build();
		var first = PocketFiles.create(config);
		var second = PocketFiles.create(config);
		var staging = new CountDownLatch(1);
		var permitPublish = new CountDownLatch(1);
		var bytes = "shared content".getBytes(StandardCharsets.UTF_8);
		var yieldingInput = new ByteArrayInputStream(bytes) {
			private boolean yielded;

			@Override
			public synchronized int read(byte[] buffer, int offset, int length) {
				if (!this.yielded) {
					this.yielded = true;
					staging.countDown();
					try {
						assertTrue(permitPublish.await(8, TimeUnit.SECONDS));
					} catch (InterruptedException interrupted) {
						Thread.currentThread().interrupt();
						throw new AssertionError(interrupted);
					}
				}
				return super.read(buffer, offset, length);
			}
		};

		try (var executor = Executors.newSingleThreadExecutor()) {
			var running = executor.submit(() -> second.save(SaveFileCommand.at(yieldingInput, "second.txt")));
			SaveFileResult published;
			try {
				assertTrue(staging.await(8, TimeUnit.SECONDS));
				published = save(first, "shared content", "first.bin");
			} finally {
				permitPublish.countDown();
			}
			var duplicate = running.get(8, TimeUnit.SECONDS);
			assertEquals(published.physicalFileMetadata().uuid(), duplicate.physicalFileMetadata().uuid());
			assertNotEquals(published.fileUsageMetadata().uuid(), duplicate.fileUsageMetadata().uuid());
			assertEquals(
					"shared content",
					Files.readString(first.open(duplicate.fileUsageMetadata().uuid()).absolutePath()));
			var path = published.storedFile().absolutePath();
			assertEquals("shared content", Files.readString(path));

			first.delete(published.fileUsageMetadata().uuid());
			assertThrows(MetadataException.class, () -> first.purge(published.fileUsageMetadata().uuid()));
			assertTrue(Files.isRegularFile(path), "the concurrent usage still needs these bytes");
		}
	}

	/**
	 * ? === === === Methods === === ===
	 */

	private void verify(PocketFiles files, Map<String, Blob> blobs, Iterable<Usage> usages, String context)
			throws Exception {
		try (var paths = Files.walk(this.temp.resolve("files"))) {
			assertEquals(
					blobs.values().stream().map(Blob::path).collect(Collectors.toSet()),
					paths.filter(Files::isRegularFile).collect(Collectors.toSet()),
					context);
		}
		for (var usage : usages) {
			if (usage.active)
				checkOpen(files, usage, context);
		}
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	private static void checkOpen(PocketFiles files, Usage usage, String context) throws Exception {
		var read = files.open(usage.id);
		assertEquals(usage.blob.id(), read.physicalFileMetadata().uuid(), context);
		assertEquals(usage.blob.path(), read.absolutePath(), context);
		assertEquals(usage.blob.content(), Files.readString(read.absolutePath()), context);
	}

	private static SaveFileResult save(PocketFiles files, String content, String name)
			throws IOException, MetadataException {
		return files.save(SaveFileCommand.at(new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)), name));
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	private record Blob(UUID id, Path path, String content) {
	}

	private static final class Usage {

		/**
		 * ? === === === Fields === === ===
		 */

		private final UUID id;
		private final Blob blob;
		private boolean active = true;

		/**
		 * ? === === === Constructors === === ===
		 */

		private Usage(UUID id, Blob blob) {
			this.id = id;
			this.blob = blob;
		}
	}
}
