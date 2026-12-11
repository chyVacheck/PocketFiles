/**
 * @file SaveRecoveryJournal.java
 * @module pocket-files-filesystem
 * @description Reconciles interrupted file writes with committed usage metadata.
 * @author chyVacheck
 * @since 0.2.0
 */

package com.chyvacheck.pocketfiles.storage;

import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Durable local intent for a new physical file. Its UUID correlates the
 * publication with the logical usage written in the metadata transaction.
 *
 * @see ContentStorage.SaveIntent
 *
 * @since 0.2.0
 */
public final class SaveRecoveryJournal {

	/**
	 * ? === === === Static Fields === === ===
	 */

	private static final System.Logger LOGGER = System.getLogger(SaveRecoveryJournal.class.getName());
	private static final String DIRECTORY = ".save-recovery";
	private static final String SUFFIX = ".intent";
	private static final int MAX_ENTRY_BYTES = 8192;
	// Avoid opening a second channel to a locked inode in this JVM on POSIX.
	private static final Set<Path> LOCAL_LEASES = ConcurrentHashMap.newKeySet();

	/**
	 * ? === === === Fields === === ===
	 */

	private final StorageDirectories directories;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Uses the same storage root as the files described by recovery receipts.
	 */
	public SaveRecoveryJournal(StorageDirectories directories) {
		this.directories = directories;
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Records the exact candidate before the staged content can be published.
	 */
	public Lease record(UUID usageId, StagedFile staged, StoredFile candidate) throws IOException {
		Path root = this.directories.getBaseDirectory().resolve(DIRECTORY);
		Files.createDirectories(root);
		Path marker = root.toRealPath().resolve(usageId + SUFFIX);
		if (!LOCAL_LEASES.add(marker))
			throw new IOException("Save recovery receipt is already in use");
		FileChannel channel = null;
		try {
			channel = FileChannel.open(
					marker,
					StandardOpenOption.CREATE_NEW,
					StandardOpenOption.READ,
					StandardOpenOption.WRITE,
					LinkOption.NOFOLLOW_LINKS);
			// A recovery process that sees the just-created, empty marker leaves it alone.
			FileLock lock = channel.lock();
			var bytes = StandardCharsets.UTF_8.encode(
					"1\n" + candidate.relativePath() + "\n"
							+ staged.tempFilePath().getFileName() + "\n");
			if (bytes.remaining() > MAX_ENTRY_BYTES)
				throw new IOException("Save recovery record is too large");
			while (bytes.hasRemaining())
				channel.write(bytes);
			channel.force(true);
			return new Lease(marker, channel, lock);
		} catch (IOException | RuntimeException failure) {
			try {
				if (channel != null) {
					channel.close();
					Files.deleteIfExists(marker);
				}
			} catch (IOException cleanup) {
				failure.addSuppressed(cleanup);
			} finally {
				LOCAL_LEASES.remove(marker);
			}
			throw failure;
		}
	}

	/**
	 * Reconciles only recorded attempts whose live writer no longer holds the lock.
	 */
	public void recover(MetadataStore metadataStore) throws IOException {
		Path root = this.directories.getBaseDirectory().resolve(DIRECTORY);
		if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS))
			return;

		try (var entries = Files.newDirectoryStream(root.toRealPath(), "*" + SUFFIX)) {
			for (Path marker : entries) {
				if (!LOCAL_LEASES.add(marker))
					continue;
				try {
					this.recoverOne(metadataStore, marker);
				} catch (NoSuchFileException | OverlappingFileLockException ignored) {
					// Another instance completed the same attempt, or it is still active.
				} catch (IOException | MetadataException | IllegalArgumentException failure) {
					LOGGER.log(
							System.Logger.Level.WARNING,
							"Could not reconcile save " + marker.getFileName(),
							failure);
				} finally {
					LOCAL_LEASES.remove(marker);
				}
			}
		}
	}

	/**
	 * Reconciles one journal receipt under its lock; keeps the receipt when the outcome is uncertain.
	 */
	private void recoverOne(MetadataStore metadataStore, Path marker) throws IOException, MetadataException {
		String name = marker.getFileName().toString();
		UUID usageId = UUID.fromString(name.substring(0, name.length() - SUFFIX.length()));
		if (Files.size(marker) == 0)
			return;
		try (var channel = FileChannel.open(
				marker,
				StandardOpenOption.READ,
				StandardOpenOption.WRITE,
				LinkOption.NOFOLLOW_LINKS);
				var lock = channel.tryLock()) {
			if (lock == null
					|| channel.size() == 0)
				return;
			if (channel.size() > MAX_ENTRY_BYTES)
				throw new IOException("Invalid save recovery entry size");
			var bytes = ByteBuffer.allocate((int) channel.size());
			while (bytes.hasRemaining()
					&& channel.read(bytes) >= 0) {
				/* read the complete locked entry */ }
			String[] entry = StandardCharsets.UTF_8.decode(bytes.flip()).toString().split("\n", -1);
			if (entry.length != 4
					|| !entry[0].equals("1")
					|| !entry[3].isEmpty()
					|| !entry[2].matches("pocket-files-[0-9]+\\.tmp")) {
				throw new IOException("Invalid save recovery entry");
			}
			Path relative = Path.of(entry[1]);
			if (relative.isAbsolute()
					|| !relative.normalize().equals(relative)
					|| relative.startsWith("..")
					|| !relative.getFileName().toString().matches("[0-9a-f-]{36}(\\.[^/]+)?")) {
				throw new IOException("Invalid save recovery destination");
			}

			// The adapter must report an authoritative outcome, or throw and leave the intent.
			boolean committed = metadataStore.wasSaveCommitted(usageId);
			if (!committed)
				this.removeCandidate(this.directories.resolveFilePath(entry[1]));
			Files.deleteIfExists(this.directories.getTempDirectory().resolve(entry[2]));
		}
		Files.deleteIfExists(marker);
	}

	/**
	 * Removes the unpublished or rolled-back candidate from its allowed storage location.
	 */
	private void removeCandidate(Path candidate) throws IOException {
		try {
			var parent = candidate.getParent().toRealPath();
			if (!parent.startsWith(this.directories.getFilesDirectory().toRealPath())) {
				throw new IOException("Save recovery destination escapes the storage directory");
			}
			if (Files.exists(candidate, LinkOption.NOFOLLOW_LINKS)
					&& !Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)) {
				throw new IOException("Save recovery destination is not a regular file");
			}
			Files.deleteIfExists(candidate);
		} catch (NoSuchFileException ignored) {
			// Publication never happened, or a previous recovery already removed it.
		}
	}

	/**
	 * ? === === === Nested Types === === ===
	 */

	/**
	 * Holds the writer lock until publication and metadata reconciliation finish.
	 */
	public static final class Lease implements ContentStorage.SaveIntent {

		/**
		 * ? === === === Fields === === ===
		 */

		private final Path marker;
		private final FileChannel channel;
		private final FileLock lock;
		private boolean closed;

		/**
		 * ? === === === Constructors === === ===
		 */

		/**
		 * Keeps ownership of the marker lock and the channel until reconciliation ends.
		 */
		private Lease(Path marker, FileChannel channel, FileLock lock) {
			this.marker = marker;
			this.channel = channel;
			this.lock = lock;
		}

		/**
		 * ? === === === Methods === === ===
		 */

		/**
		 * Removes a completed receipt after releasing the open file (also works on Windows).
		 */
		@Override
		public void finish() throws IOException {
			this.close();
			Files.deleteIfExists(this.marker);
		}

		/**
		 * Releases the journal lock and closes its channel without discarding the receipt.
		 */
		@Override
		public void close() throws IOException {
			if (this.closed)
				return;
			this.closed = true;
			try {
				try {
					if (this.lock.isValid())
						this.lock.release();
				} finally {
					this.channel.close();
				}
			} finally {
				LOCAL_LEASES.remove(this.marker);
			}
		}
	}
}
