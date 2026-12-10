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
import com.chyvacheck.pocketfiles.storage.FinalFileMover;
import com.chyvacheck.pocketfiles.storage.LocalFileDeleter;
import com.chyvacheck.pocketfiles.storage.LocalFileStorage;
import com.chyvacheck.pocketfiles.storage.StorageDirectories;
import com.chyvacheck.pocketfiles.storage.SaveRecoveryJournal;
import com.chyvacheck.pocketfiles.storage.StorageInitializer;
import com.chyvacheck.pocketfiles.storage.TempFileWriter;
import com.chyvacheck.pocketfiles.storage.path.FilePathStrategy;
import com.chyvacheck.pocketfiles.storage.path.FilePathStrategyFactory;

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
			throw new IllegalStateException("No metadata backend found. Add pocket-files-sqlite or supply a MetadataStore.");
		}
		var provider = providers.next();
		if (providers.hasNext()) {
			throw new IllegalStateException("Multiple metadata backends found. Supply a MetadataStore explicitly.");
		}
		return createWithStore(config, provider.createStore(config), clock);
	}

	/**
	 * Creates PocketFiles with an explicit metadata store, without service discovery.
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

	private static PocketFiles createWithStore(PocketFilesConfig config, MetadataStore store, Clock clock)
			throws IOException, MetadataException {
		Objects.requireNonNull(config, "config must not be null");
		Objects.requireNonNull(store, "store must not be null");
		StorageDirectories storageDirectories = new StorageDirectories(config);

		StorageInitializer storageInitializer = new StorageInitializer(storageDirectories);

		storageInitializer.initialize();

		store.initialize();
		new SaveRecoveryJournal(storageDirectories).recover(store);

		FilePathStrategy filePathStrategy = FilePathStrategyFactory.at(
				config.getFilePathLayout());

		LocalFileStorage localFileStorage = new LocalFileStorage(
				new TempFileWriter(storageDirectories, config.getMaxFileSizeBytes()),
				filePathStrategy,
				new FinalFileMover(storageDirectories));
		LocalFileDeleter localFileDeleter = new LocalFileDeleter();

		// File save service
		FileSaveService fileSaveService = new FileSaveService(
				localFileStorage,
				localFileDeleter,
				store,
				storageDirectories,
				clock);

		// File open service
		FileOpenService fileOpenService = new FileOpenService(
				store,
				storageDirectories);

		// File delete service
		FileDeleteService fileDeleteService = new FileDeleteService(
				store,
				clock);

		// File restore service
		FileRestoreService fileRestoreService = new FileRestoreService(
				store,
				clock);

		// File purge service
		FilePurgeService filePurgeService = new FilePurgeService(
				store,
				localFileDeleter,
				storageDirectories,
				clock);

		return new PocketFiles(
				fileSaveService,
				fileOpenService,
				fileDeleteService,
				fileRestoreService,
				filePurgeService);
	}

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
