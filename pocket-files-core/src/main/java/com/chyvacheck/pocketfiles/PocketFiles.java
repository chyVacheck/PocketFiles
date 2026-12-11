/**
 * @file PocketFiles.java
 * @module pocket-files-core
 * @description Exposes the public API for storing and managing file usages.
 * @author chyVacheck
 * @since 0.1.0
 */

package com.chyvacheck.pocketfiles;

import com.chyvacheck.pocketfiles.config.PocketFilesConfig;
import com.chyvacheck.pocketfiles.metadata.MetadataException;
import com.chyvacheck.pocketfiles.metadata.MetadataStore;
import com.chyvacheck.pocketfiles.metadata.MetadataStoreProvider;
import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;
import com.chyvacheck.pocketfiles.service.FileDeleteService;
import com.chyvacheck.pocketfiles.service.FileOpenService;
import com.chyvacheck.pocketfiles.service.FilePurgeService;
import com.chyvacheck.pocketfiles.service.FileRestoreService;
import com.chyvacheck.pocketfiles.service.FileSaveService;
import com.chyvacheck.pocketfiles.service.OpenFileResult;
import com.chyvacheck.pocketfiles.service.SaveFileCommand;
import com.chyvacheck.pocketfiles.service.SaveFileResult;
import com.chyvacheck.pocketfiles.storage.ContentStorage;
import com.chyvacheck.pocketfiles.storage.ContentStorageProvider;

import java.io.IOException;
import java.time.Clock;
import java.util.Objects;
import java.util.ServiceLoader;
import java.util.UUID;

/**
 * Main public entry point for PocketFiles.
 *
 * <p>
 * This facade hides internal storage, metadata and repository wiring from the
 * library user.
 */
public final class PocketFiles {

	/**
	 * ? === === === Fields === === ===
	 */

	/**
	 * File save service instance.
	 */
	private final FileSaveService fileSaveService;

	/**
	 * File open service instance.
	 */
	private final FileOpenService fileOpenService;

	/**
	 * File delete service instance.
	 */
	private final FileDeleteService fileDeleteService;

	/**
	 * File restore service instance.
	 */
	private final FileRestoreService fileRestoreService;

	/**
	 * File purge service instance.
	 */
	private final FilePurgeService filePurgeService;

	/**
	 * ? === === === Constructors === === ===
	 */

	/**
	 * Creates a new PocketFiles instance.
	 *
	 * @param fileSaveService    file save service instance
	 * @param fileOpenService    file open service instance
	 * @param fileDeleteService  file delete service instance
	 * @param fileRestoreService file restore service instance
	 */
	private PocketFiles(
			FileSaveService fileSaveService,
			FileOpenService fileOpenService,
			FileDeleteService fileDeleteService,
			FileRestoreService fileRestoreService,
			FilePurgeService filePurgeService) {
		this.fileSaveService = Objects.requireNonNull(fileSaveService, "fileSaveService must not be null");
		this.fileOpenService = Objects.requireNonNull(fileOpenService, "fileOpenService must not be null");
		this.fileDeleteService = Objects.requireNonNull(fileDeleteService, "fileDeleteService must not be null");
		this.fileRestoreService = Objects.requireNonNull(fileRestoreService, "fileRestoreService must not be null");
		this.filePurgeService = Objects.requireNonNull(filePurgeService, "filePurgeService must not be null");
	}

	/**
	 * ? === === === Static Methods === === ===
	 */

	/**
	 * Creates and initializes a PocketFiles instance.
	 *
	 * <p>
	 * This method creates required storage directories and initializes the selected
	 * metadata schema.
	 *
	 * @param config {@link PocketFilesConfig} PocketFiles configuration
	 * @return {@link PocketFiles} initialized PocketFiles facade
	 * @throws IOException  if storage directories cannot be initialized
	 * @throws MetadataException if metadata schema cannot be initialized
	 */
	public static PocketFiles create(PocketFilesConfig config) throws IOException, MetadataException {
		return PocketFiles.create(config, Clock.systemUTC());
	}

	/**
	 * Creates and initializes a PocketFiles instance with a custom clock.
	 *
	 * <p>
	 * This overload is mainly useful for tests.
	 *
	 * @param config {@link PocketFilesConfig} PocketFiles configuration
	 * @param clock  {@link Clock} clock used for generated timestamps
	 * @return {@link PocketFiles} initialized PocketFiles facade
	 * @throws IOException  if storage directories cannot be initialized
	 * @throws MetadataException if metadata schema cannot be initialized
	 */
	static PocketFiles create(PocketFilesConfig config, Clock clock) throws IOException, MetadataException {
		Objects.requireNonNull(
				config,
				"config must not be null");
		Objects.requireNonNull(
				clock,
				"clock must not be null");

		var providers = ServiceLoader.load(MetadataStoreProvider.class).iterator();
		if (!providers.hasNext()) {
			throw new IllegalStateException(
					"No metadata backend found. Add pocket-files-sqlite or supply a MetadataStore.");
		}
		var provider = providers.next();
		if (providers.hasNext()) {
			throw new IllegalStateException("Multiple metadata backends found. Supply a MetadataStore explicitly.");
		}
		return createWithStore(config, provider.createStore(config), clock);
	}

	/**
	 * Creates PocketFiles with an explicit metadata store and a discovered content adapter.
	 *
	 * @param config local file storage configuration
	 * @param store  metadata backend for this instance
	 * @return the initialized PocketFiles facade
	 * @throws IOException if a local storage directory cannot be initialized
	 * @throws MetadataException if the metadata backend cannot be initialized
	 */
	public static PocketFiles createWithStore(PocketFilesConfig config, MetadataStore store)
			throws IOException, MetadataException {
		return createWithStore(config, store, Clock.systemUTC());
	}

	/**
	 * Creates PocketFiles with explicitly supplied metadata and clock instead of the default provider.
	 */
	private static PocketFiles createWithStore(PocketFilesConfig config, MetadataStore store, Clock clock)
			throws IOException, MetadataException {
		Objects.requireNonNull(config, "config must not be null");
		Objects.requireNonNull(store, "store must not be null");
		var providers = ServiceLoader.load(ContentStorageProvider.class).iterator();
		if (!providers.hasNext()) {
			throw new IllegalStateException(
					"No content storage backend found. Add pocket-files-filesystem or supply a ContentStorage.");
		}
		var provider = providers.next();
		if (providers.hasNext()) {
			throw new IllegalStateException(
					"Multiple content storage backends found. Supply a ContentStorage explicitly.");
		}
		return initialize(store, provider.createStorage(config), clock);
	}

	/**
	 * Creates PocketFiles with explicit content and metadata adapters.
	 */
	public static PocketFiles createWithAdapters(MetadataStore store, ContentStorage storage)
			throws IOException, MetadataException {
		return initialize(store, storage, Clock.systemUTC());
	}

	/**
	 * Initializes both adapters and reconciles interrupted saves before making the API available.
	 */
	private static PocketFiles initialize(MetadataStore store, ContentStorage storage, Clock clock)
			throws IOException, MetadataException {
		Objects.requireNonNull(store, "store must not be null");
		Objects.requireNonNull(storage, "storage must not be null");
		storage.initialize();
		store.initialize();
		storage.recover(store);

		return new PocketFiles(
				new FileSaveService(storage, store, clock),
				new FileOpenService(store, storage),
				new FileDeleteService(store, clock),
				new FileRestoreService(store, clock),
				new FilePurgeService(store, storage, clock));
	}

	/**
	 * ? === === === Methods === === ===
	 */

	/**
	 * Saves a file and creates metadata records for it.
	 *
	 * @param command {@link SaveFileCommand} save file command
	 * @return {@link SaveFileResult} save file result
	 * @throws IOException  if file storage fails
	 * @throws MetadataException if metadata persistence fails
	 */
	public SaveFileResult save(SaveFileCommand command) throws IOException, MetadataException {
		return this.fileSaveService.save(command);
	}

	/**
	 * Opens an existing file by file usage UUID.
	 *
	 * @param fileUsageUuid {@link UUID} file usage UUID
	 * @return {@link OpenFileResult} open file result
	 * @throws IOException  if the physical file is missing on disk
	 * @throws MetadataException if metadata lookup fails
	 */
	public OpenFileResult open(UUID fileUsageUuid) throws IOException, MetadataException {
		return this.fileOpenService.open(fileUsageUuid);
	}

	/**
	 * Soft deletes a file usage by UUID.
	 *
	 * <p>
	 * This method does not delete the physical file from disk. It only marks the
	 * logical file usage as deleted.
	 *
	 * @param fileUsageUuid {@link UUID} file usage UUID
	 * @return {@link FileUsageMetadata} deleted file usage metadata
	 * @throws MetadataException if metadata lookup or update fails
	 */
	public FileUsageMetadata delete(UUID fileUsageUuid) throws MetadataException {
		return this.fileDeleteService.delete(fileUsageUuid);
	}

	/**
	 * Restores a soft deleted file usage by UUID.
	 *
	 * @param fileUsageUuid {@link UUID} file usage UUID
	 * @return {@link FileUsageMetadata} restored file usage metadata
	 * @throws MetadataException if metadata lookup or update fails
	 */
	public FileUsageMetadata restore(UUID fileUsageUuid) throws MetadataException {
		return this.fileRestoreService.restore(fileUsageUuid);
	}

	/**
	 * Purges the physical file associated with a deleted file usage.
	 * The physical file must have no active usages.
	 *
	 * @param fileUsageUuid {@link UUID} of a deleted file usage
	 * @return {@link PhysicalFileMetadata} purged physical file metadata
	 * @throws MetadataException if metadata lookup or update fails
	 * @throws IOException  if the physical file cannot be deleted
	 */
	public PhysicalFileMetadata purge(UUID fileUsageUuid) throws IOException, MetadataException {
		return this.filePurgeService.purge(fileUsageUuid);
	}
}
