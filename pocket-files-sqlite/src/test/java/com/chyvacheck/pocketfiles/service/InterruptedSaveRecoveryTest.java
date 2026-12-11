/**
 * @file InterruptedSaveRecoveryTest.java
 * @module pocket-files-sqlite
 * @description Exercises recovery with an actual SQLite transaction and local files.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.service;

import com.chyvacheck.pocketfiles.PocketFiles;
import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.sqlite.SqliteMetadataStore;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class InterruptedSaveRecoveryTest {

	/**
	 * ? === === === Fields === === ===
	 */

	@TempDir
	Path directory;

	/**
	 * ? === === === Tests === === ===
	 */

	@Test
	void failureBeforePublicationLeavesNoPublishedBytesOrUsages() throws Exception {
		var config = config();
		var files = PocketFiles.createWithStore(config, new FaultStore(config, Failure.BEFORE_CALLBACK));

		assertThrows(MetadataException.class, () -> save(files, "new bytes"));
		PocketFiles.create(config);
		assertEquals(0, regularFiles("files"));
		assertEquals(0, regularFiles(".tmp"));
		assertEquals(0, regularFiles(".save-recovery"));
	}

	@Test
	void restartRemovesOnlyUncommittedBytesThatWereReallyPublished() throws Exception {
		var config = config();
		var good = PocketFiles.create(config);
		var existing = save(good, "existing bytes");
		var fault = new FaultStore(config, Failure.AFTER_PUBLISH_BEFORE_COMMIT);
		var files = PocketFiles.createWithStore(config, fault);

		assertThrows(SimulatedInterruption.class, () -> save(files, "uncommitted bytes"));
		assertEquals("uncommitted bytes", Files.readString(fault.result.storedFile().absolutePath()));
		assertEquals(1, regularFiles(".save-recovery"));

		var reopened = PocketFiles.create(config);
		PocketFiles.create(config);
		assertFalse(Files.exists(fault.result.storedFile().absolutePath()));
		assertThrows(IllegalArgumentException.class, () -> reopened.open(fault.result.fileUsageMetadata().uuid()));
		assertEquals(
				"existing bytes",
				Files.readString(reopened.open(existing.fileUsageMetadata().uuid()).absolutePath()));
		assertEquals(1, regularFiles("files"));
		assertEquals(0, regularFiles(".save-recovery"));
	}

	@Test
	void lostAcknowledgementReturnsCommittedUsageOnNewBlobAndDeduplicatedSave() throws Exception {
		var config = config();
		var fault = new FaultStore(config, Failure.AFTER_COMMIT);
		var files = PocketFiles.createWithStore(config, fault);

		var first = save(files, "committed bytes");
		var duplicate = save(files, "committed bytes");
		var reopened = PocketFiles.create(config);

		assertNotEquals(first.fileUsageMetadata().uuid(), duplicate.fileUsageMetadata().uuid());
		assertEquals(first.physicalFileMetadata().uuid(), duplicate.physicalFileMetadata().uuid());
		for (UUID id : new UUID[]{first.fileUsageMetadata().uuid(), duplicate.fileUsageMetadata().uuid()}) {
			assertEquals("committed bytes", Files.readString(reopened.open(id).absolutePath()));
		}
		assertEquals(1, regularFiles("files"));
		assertEquals(0, regularFiles(".save-recovery"));
		assertEquals(0, regularFiles(".tmp"));
	}

	@Test
	void unavailableCommitReadbackKeepsPublishedBytesAndRestartReconcilesThem() throws Exception {
		var config = config();
		var fault = new FaultStore(config, Failure.AFTER_COMMIT_NO_READBACK);
		var files = PocketFiles.createWithStore(config, fault);

		assertThrows(MetadataException.class, () -> save(files, "committed but unconfirmed"));
		assertEquals(1, regularFiles("files"));
		assertEquals(1, regularFiles(".save-recovery"));

		for (int run = 0; run < 2; run++) {
			var reopened = PocketFiles.create(config);
			assertEquals(
					"committed but unconfirmed",
					Files.readString(
							reopened.open(fault.result.fileUsageMetadata().uuid()).absolutePath()));
			assertEquals(1, regularFiles("files"));
			assertEquals(0, regularFiles(".save-recovery"));
		}
	}

	/**
	 * ? === === === Methods === === ===
	 */

	private long regularFiles(String child) throws IOException {
		var path = this.directory.resolve(child);
		if (!Files.exists(path))
			return 0;
		try (var files = Files.walk(path)) {
			return files.filter(Files::isRegularFile).count();
		}
	}

	private PocketFilesConfig config() {
		return PocketFilesConfig.builder().baseDirectory(this.directory).build();
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	private static SaveFileResult save(PocketFiles files, String bytes) throws IOException, MetadataException {
		return files.save(
				SaveFileCommand.at(new ByteArrayInputStream(bytes.getBytes(StandardCharsets.UTF_8)), "sample.txt"));
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	private enum Failure {
		BEFORE_CALLBACK, AFTER_PUBLISH_BEFORE_COMMIT, AFTER_COMMIT, AFTER_COMMIT_NO_READBACK
	}

	private static final class SimulatedInterruption extends Error {
	}

	private static final class FaultStore implements MetadataStore {

		/**
		 * ? === === === Fields === === ===
		 */

		private final SqliteMetadataStore sqlite;
		private final Failure fault;
		private SaveFileResult result;

		/**
		 * ? === === === Constructors === === ===
		 */

		FaultStore(PocketFilesConfig config, Failure fault) {
			this.sqlite = new SqliteMetadataStore(config);
			this.fault = fault;
		}

		/**
		 * ? === === === Methods === === ===
		 */

		@Override
		public void initialize() throws MetadataException {
			this.sqlite.initialize();
		}

		@Override
		public <T> T inTransaction(WriteWork<T> work) throws MetadataException {
			if (this.fault == Failure.BEFORE_CALLBACK)
				throw new MetadataException("Simulated failure before publication");
			this.sqlite.inTransaction(session -> {
				var value = work.execute(session);
				this.result = (SaveFileResult) value;
				if (this.fault == Failure.AFTER_PUBLISH_BEFORE_COMMIT) {
					assertTrue(Files.isRegularFile(this.result.storedFile().absolutePath()));
					throw new SimulatedInterruption();
				}
				return value;
			});
			throw new MetadataException("Simulated loss of commit acknowledgement");
		}

		@Override
		public <T> T read(ReadWork<T> work) throws IOException, MetadataException {
			return this.sqlite.read(work);
		}

		@Override
		public boolean wasSaveCommitted(UUID usageId) throws IOException, MetadataException {
			if (this.fault == Failure.AFTER_COMMIT_NO_READBACK)
				throw new MetadataException("Simulated readback outage");
			return this.sqlite.wasSaveCommitted(usageId);
		}
	}
}
