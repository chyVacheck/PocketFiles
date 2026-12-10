package com.chyvacheck.pocketfiles.metadata;

import com.chyvacheck.pocketfiles.metadata.model.FileUsageMetadata;
import com.chyvacheck.pocketfiles.metadata.model.PhysicalFileMetadata;

import java.util.Optional;
import java.util.UUID;

/**
 * Metadata operations bound to one managed read or transaction. A session must
 * never be retained beyond its callback.
 */
public interface MetadataSession {

	/** Finds reusable content or a pending purge that still reserves its identity. */
	Optional<PhysicalFileMetadata> findPhysicalByHashAndSize(String sha256, long sizeBytes) throws MetadataException;

	Optional<PhysicalFileMetadata> findPhysicalById(long id) throws MetadataException;

	PhysicalFileMetadata insertPhysical(PhysicalFileMetadata metadata) throws MetadataException;

	PhysicalFileMetadata markPhysicalActive(long id, long at) throws MetadataException;

	PhysicalFileMetadata markPhysicalOrphaned(long id, long at) throws MetadataException;

	/** Atomically moves an orphan without active usages to PURGING; rejects a stale claim. */
	PhysicalFileMetadata claimPhysicalPurge(long id, long at) throws MetadataException;

	/** Moves PURGING to DELETED after removing bytes, or returns the existing DELETED record. */
	PhysicalFileMetadata finishPhysicalPurge(long id, long at) throws MetadataException;

	Optional<FileUsageMetadata> findUsageByUuid(UUID uuid) throws MetadataException;

	FileUsageMetadata insertUsage(FileUsageMetadata metadata) throws MetadataException;

	FileUsageMetadata markUsageActive(long id) throws MetadataException;

	FileUsageMetadata markUsageDeleted(long id, long at) throws MetadataException;

	long countActiveUsages(long physicalFileId) throws MetadataException;
}
